package cn.liuyao.pocket;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class AppStorage {
    static final int MAX_MARKDOWN_BYTES = 1024 * 1024;
    static final int MAX_AI_READINGS = 3;
    static final long TRASH_RETENTION_MS = TimeUnit.DAYS.toMillis(7);
    private static final Object HISTORY_LOCK = new Object();
    private static final String KEY_ALIAS = "liuyao_api_token";
    private static final String API_KEYS = "api-keys";
    private static final String LEGACY_KEY = "api-key";
    private final Context context;
    private final File imported;
    private final AtomicFile history;
    final SharedPreferences settings;

    record AiReading(String id, String markdown, List<String> sources, String model, LocalDateTime generatedAt) {}

    record Saved(String id, String question, OfflineReading.Topic topic, OfflineReading.Gender gender, int target,
                 LocalDateTime time, boolean ziRollover, int[] lines, OfflineReading.Report report,
                 List<AiReading> aiReadings, String remark, boolean questionHidden, long trashedAt) {
        String visibleQuestion() { return questionHidden ? "" : question; }

        String visibleReadingText(String text) {
            return questionHidden && !question.isEmpty() ? text.replace(question, "〔占问已隐藏〕") : text;
        }

        Saved withReport(int target, OfflineReading.Report updated) {
            return new Saved(id, question, topic, gender, target, time, ziRollover, lines, updated, aiReadings, remark, questionHidden, trashedAt);
        }

        Saved withAiReading(AiReading reading) {
            if (aiReadings.size() >= MAX_AI_READINGS) throw new IllegalStateException("这条卦例已保存 3 份 AI 解读");
            List<AiReading> updated = new ArrayList<>(aiReadings);
            updated.add(reading);
            return withAiReadings(updated);
        }

        Saved withoutAiReading(String id) {
            List<AiReading> updated = new ArrayList<>(aiReadings);
            updated.removeIf(reading -> reading.id().equals(id));
            return withAiReadings(updated);
        }

        private Saved withAiReadings(List<AiReading> updated) {
            return new Saved(id, question, topic, gender, target, time, ziRollover, lines, report,
                    java.util.Collections.unmodifiableList(updated), remark, questionHidden, trashedAt);
        }

        Saved withRemark(String text) {
            return new Saved(id, question, topic, gender, target, time, ziRollover, lines, report, aiReadings, text, questionHidden, trashedAt);
        }

        boolean sameCast(String question, OfflineReading.Topic topic, OfflineReading.Gender gender,
                         LocalDateTime time, int[] lines) {
            return this.question.equals(question) && this.topic == topic && this.gender == gender
                    && this.time.equals(time) && Arrays.equals(this.lines, lines);
        }
    }

    AppStorage(Context context) {
        this.context = context;
        this.imported = new File(context.getFilesDir(), "notes");
        this.history = new AtomicFile(new File(context.getFilesDir(), "history.json"));
        this.settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    Knowledge loadKnowledge() throws IOException {
        Knowledge result = new Knowledge();
        loadAssets(context.getAssets(), result);
        File[] files = imported.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) return result;
        Arrays.sort(files);
        for (File file : files) {
            try {
                JSONObject saved = new JSONObject(new String(new AtomicFile(file).readFully(), StandardCharsets.UTF_8));
                result.put(Knowledge.parse("import/" + file.getName(), saved.getString("name"), saved.getString("markdown"), true,
                        saved.optString("path"), saved.optString("origin")));
            } catch (IOException | JSONException | IllegalArgumentException badNote) {
                android.util.Log.w("Liuyao", "Unable to open imported note " + file.getName());
            }
        }
        return result;
    }

    private static void loadAssets(AssetManager assets, Knowledge result) throws IOException {
        try (ZipInputStream archive = new ZipInputStream(assets.open("knowledge.zip"), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = archive.getNextEntry()) != null) {
                String path = entry.getName();
                if (!entry.isDirectory() && path.endsWith(".md")) {
                    String name = path.substring(path.lastIndexOf('/') + 1);
                    result.put(Knowledge.parse(path, name, utf8(archive, MAX_MARKDOWN_BYTES), false));
                }
                archive.closeEntry();
            }
        }
    }

    Knowledge.Note importFile(String name, InputStream input) throws Exception {
        return importFile(name, input, "", "");
    }

    static boolean isMarkdown(String name) {
        return name != null && name.matches("(?is).+\\.(md|markdown)$");
    }

    Knowledge.Note importFile(String name, InputStream input, String path, String origin) throws Exception {
        if (!isMarkdown(name)) throw new IOException("请选择 .md 或 .markdown 文件");
        if (input == null) throw new IOException("无法读取文件");
        String markdown = utf8(input, MAX_MARKDOWN_BYTES);
        String identity = path.isEmpty() ? name + "\n" + markdown : "folder\n" + origin + "\n" + path;
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
        String fileName = Base64.encodeToString(digest, Base64.NO_PADDING | Base64.NO_WRAP | Base64.URL_SAFE) + ".json";
        Knowledge.Note note = Knowledge.parse("import/" + fileName, name, markdown, true, path, origin);
        if (!imported.isDirectory() && !imported.mkdirs() && !imported.isDirectory()) throw new IOException("无法创建笔记目录");
        JSONObject document = new JSONObject().put("name", name).put("markdown", markdown);
        if (!path.isEmpty()) document.put("path", path).put("origin", origin);
        write(new AtomicFile(new File(imported, fileName)), document.toString());
        return note;
    }

    boolean deleteNote(Knowledge.Note note) {
        if (!note.imported()) return false;
        File file = new File(imported, note.id().substring("import/".length()));
        new AtomicFile(file).delete();
        return !file.exists();
    }

    List<Saved> loadHistory() throws IOException, JSONException {
        return loadReadings(false);
    }

    List<Saved> loadTrash() throws IOException, JSONException {
        List<Saved> trashed = loadReadings(true);
        trashed.sort(Comparator.comparingLong(Saved::trashedAt).reversed());
        return trashed;
    }

    private List<Saved> loadReadings(boolean trash) throws IOException, JSONException {
        JSONArray rows;
        synchronized (HISTORY_LOCK) { rows = activeStorage(System.currentTimeMillis()); }
        List<Saved> result = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            if (trash == isTrashed(row)) result.add(readSaved(row));
        }
        return result;
    }

    static Saved readSaved(JSONObject row) throws JSONException {
        JSONArray values = row.getJSONArray("lines");
        int[] lines = new int[6];
        for (int i = 0; i < lines.length; i++) lines[i] = values.getInt(i);
        JSONArray findings = row.getJSONArray("findings");
        List<OfflineReading.Finding> parsed = new ArrayList<>();
        for (int i = 0; i < findings.length(); i++) {
            JSONObject finding = findings.getJSONObject(i);
            List<OfflineReading.Evidence> evidence = new ArrayList<>();
            JSONArray quotes = finding.optJSONArray("evidence");
            if (quotes != null) for (int j = 0; j < quotes.length(); j++) {
                JSONObject quote = quotes.getJSONObject(j);
                evidence.add(new OfflineReading.Evidence(quote.getString("noteId"), quote.getString("quote")));
            }
            parsed.add(new OfflineReading.Finding(finding.getString("label"), finding.getString("text"),
                    ids(finding.getJSONArray("sources")), evidence));
        }
        return new Saved(row.getString("id"), row.getString("question"), OfflineReading.Topic.valueOf(row.getString("topic")),
                OfflineReading.Gender.valueOf(row.optString("gender", "UNSPECIFIED")), row.getInt("target"),
                LocalDateTime.parse(row.getString("time")), row.getBoolean("ziRollover"), lines,
                new OfflineReading.Report(row.getString("summary"), parsed), readAiHistory(row, parsed), row.optString("remark"),
                row.optBoolean("questionHidden"), row.optLong("trashedAt"));
    }

    static List<AiReading> readAiHistory(JSONObject row, List<OfflineReading.Finding> findings) throws JSONException {
        JSONArray records = row.optJSONArray("aiReadings");
        List<AiReading> results = new ArrayList<>();
        if (records != null) {
            for (int i = 0; i < records.length(); i++) {
                JSONObject item = records.getJSONObject(i);
                String date = item.optString("generatedAt");
                results.add(new AiReading(item.getString("id"), item.getString("text"), ids(item.optJSONArray("sources")),
                        item.optString("model"), date.isEmpty() ? null : LocalDateTime.parse(date)));
            }
        } else if (!row.optString("supplement").isEmpty()) {
            JSONArray refs = row.optJSONArray("supplementSources");
            List<String> sources = ids(refs);
            if (refs == null) {
                LinkedHashSet<String> recovered = new LinkedHashSet<>();
                for (OfflineReading.Finding finding : findings) recovered.addAll(finding.sources());
                sources.addAll(recovered);
            }
            results.add(new AiReading("legacy", row.optString("supplement"), sources, "", null));
        }
        return java.util.Collections.unmodifiableList(results);
    }

    private static List<String> ids(JSONArray values) throws JSONException {
        List<String> result = new ArrayList<>();
        if (values != null) for (int i = 0; i < values.length(); i++) result.add(values.getString(i));
        return result;
    }

    Saved findReading(String id) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            JSONObject row = findRow(activeStorage(System.currentTimeMillis()), id);
            return row == null || isTrashed(row) ? null : readSaved(row);
        }
    }

    void save(Saved reading) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            JSONArray stored = activeStorage(System.currentTimeMillis());
            JSONObject row = writeSaved(reading);
            for (int i = 0; i < stored.length(); i++) {
                JSONObject previous = stored.getJSONObject(i);
                if (!reading.id().equals(previous.getString("id"))) continue;
                if (isTrashed(previous)) throw new IOException("这条卦例已移入回收站");
                stored.put(i, row);
                write(history, stored.toString());
                return;
            }
            JSONArray updated = new JSONArray().put(row);
            for (int i = 0; i < stored.length(); i++) updated.put(stored.getJSONObject(i));
            write(history, updated.toString());
        }
    }

    static JSONObject writeSaved(Saved reading) throws JSONException {
        JSONArray values = new JSONArray();
        for (int value : reading.lines()) values.put(value);
        JSONArray findings = new JSONArray();
        for (OfflineReading.Finding finding : reading.report().findings()) {
            JSONArray evidence = new JSONArray();
            for (OfflineReading.Evidence passage : finding.evidence()) {
                evidence.put(new JSONObject().put("noteId", passage.noteId()).put("quote", passage.quote()));
            }
            findings.put(new JSONObject().put("label", finding.label()).put("text", finding.text())
                    .put("sources", new JSONArray(finding.sources())).put("evidence", evidence));
        }
        return new JSONObject().put("id", reading.id()).put("question", reading.question())
                .put("topic", reading.topic().name()).put("gender", reading.gender().name()).put("target", reading.target()).put("time", reading.time().toString())
                .put("ziRollover", reading.ziRollover()).put("lines", values).put("summary", reading.report().summary())
                .put("findings", findings).put("aiReadings", writeAiHistory(reading.aiReadings()))
                .put("remark", reading.remark()).put("questionHidden", reading.questionHidden()).put("trashedAt", reading.trashedAt());
    }

    static JSONArray writeAiHistory(List<AiReading> readings) throws JSONException {
        JSONArray records = new JSONArray();
        for (AiReading entry : readings) {
            records.put(new JSONObject().put("id", entry.id()).put("text", entry.markdown())
                    .put("sources", new JSONArray(entry.sources())).put("model", entry.model())
                    .put("generatedAt", entry.generatedAt() == null ? "" : entry.generatedAt().toString()));
        }
        return records;
    }

    Saved toggleQuestion(String id) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            JSONArray rows = activeStorage(System.currentTimeMillis());
            JSONObject row = findRow(rows, id);
            if (row == null) return null;
            row.put("questionHidden", !row.optBoolean("questionHidden"));
            write(history, rows.toString());
            return readSaved(row);
        }
    }

    boolean moveToTrash(String id) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            long now = System.currentTimeMillis();
            JSONArray rows = activeStorage(now);
            JSONObject row = findRow(rows, id);
            if (row == null || isTrashed(row)) return false;
            row.put("trashedAt", now);
            write(history, rows.toString());
            TrashCleanupJob.schedule(context, earliestExpiry(rows));
            return true;
        }
    }

    boolean restoreFromTrash(String id) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            JSONArray rows = activeStorage(System.currentTimeMillis());
            JSONObject row = findRow(rows, id);
            if (row == null || !isTrashed(row)) return false;
            row.remove("trashedAt");
            write(history, rows.toString());
            return true;
        }
    }

    boolean deleteFromTrash(String id) throws IOException, JSONException {
        synchronized (HISTORY_LOCK) {
            JSONArray rows = activeStorage(System.currentTimeMillis());
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                if (!row.getString("id").equals(id) || !isTrashed(row)) continue;
                rows.remove(i);
                write(history, rows.toString());
                return true;
            }
            return false;
        }
    }

    long purgeExpired() throws IOException, JSONException {
        synchronized (HISTORY_LOCK) { return earliestExpiry(activeStorage(System.currentTimeMillis())); }
    }

    private JSONArray activeStorage(long now) throws IOException, JSONException {
        JSONArray stored = storedHistory();
        JSONArray keep = removeExpired(stored, now);
        if (keep.length() != stored.length()) write(history, keep.toString());
        return keep;
    }

    static JSONArray removeExpired(JSONArray stored, long now) throws JSONException {
        JSONArray keep = new JSONArray();
        for (int i = 0; i < stored.length(); i++) {
            JSONObject row = stored.getJSONObject(i);
            if (!isTrashed(row) || expiry(row.optLong("trashedAt")) > now) keep.put(row);
        }
        return keep;
    }

    static long expiry(long trashedAt) { return trashedAt + TRASH_RETENTION_MS; }

    static long earliestExpiry(JSONArray rows) throws JSONException {
        long earliest = 0;
        for (int i = 0; i < rows.length(); i++) {
            long trashedAt = rows.getJSONObject(i).optLong("trashedAt");
            if (trashedAt <= 0) continue;
            long expiresAt = expiry(trashedAt);
            if (earliest == 0 || expiresAt < earliest) earliest = expiresAt;
        }
        return earliest;
    }

    private static boolean isTrashed(JSONObject row) { return row.optLong("trashedAt") > 0; }

    private static JSONObject findRow(JSONArray rows, String id) throws JSONException {
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            if (id.equals(row.getString("id"))) return row;
        }
        return null;
    }

    private JSONArray storedHistory() throws IOException, JSONException {
        if (!history.getBaseFile().exists() && !new File(history.getBaseFile() + ".bak").exists()) return new JSONArray();
        return new JSONArray(new String(history.readFully(), StandardCharsets.UTF_8));
    }

    private static void write(AtomicFile file, String value) throws IOException {
        FileOutputStream stream = file.startWrite();
        try {
            stream.write(value.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
        } catch (IOException failure) {
            file.failWrite(stream);
            throw failure;
        }
    }

    static String utf8(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (bytes.size() + read > limit) throw new IOException("文件或响应超过允许大小");
            bytes.write(buffer, 0, read);
        }
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
    }

    ApiKeyRing apiKeys() throws Exception {
        JSONArray stored = new JSONArray(settings.getString(API_KEYS, "[]"));
        List<ApiKeyRing.Entry> keys = new ArrayList<>();
        for (int i = 0; i < stored.length(); i++) {
            JSONObject row = stored.getJSONObject(i);
            keys.add(new ApiKeyRing.Entry(row.getString("id"), row.getString("endpoint"), row.getString("name"),
                    row.getString("encrypted"), row.getBoolean("active")));
        }
        ApiKeyRing ring = new ApiKeyRing(keys);
        String legacy = settings.getString(LEGACY_KEY, "");
        if (!legacy.isEmpty()) {
            String endpoint = ApiClient.endpoint(settings.getString("endpoint", "")).toString();
            ring.add(endpoint, "原有密钥", legacy);
            storeApiKeys(ring, settings.edit());
        }
        return ring;
    }

    void saveApiSettings(String endpoint, String model) throws Exception {
        apiKeys();
        commit(settings.edit().putString("endpoint", endpoint).putString("model", model));
    }

    void addApiKey(String endpoint, String name, String cleartext) throws Exception {
        ApiKeyRing ring = apiKeys();
        ring.add(endpoint, name, encryptApiKey(cleartext));
        storeApiKeys(ring, settings.edit());
    }

    void selectApiKey(String id) throws Exception {
        ApiKeyRing ring = apiKeys();
        if (!ring.activate(id)) throw new IOException("这条密钥已不存在");
        storeApiKeys(ring, settings.edit());
    }

    void deleteApiKey(String id) throws Exception {
        ApiKeyRing ring = apiKeys();
        if (ring.remove(id)) storeApiKeys(ring, settings.edit());
    }

    String revealApiKey(String id) throws Exception {
        ApiKeyRing.Entry entry = apiKeys().find(id);
        if (entry == null) throw new IOException("这条密钥已不存在");
        return decryptApiKey(entry.encrypted());
    }

    String apiKeyFor(String endpoint) throws Exception {
        ApiKeyRing ring = apiKeys();
        ApiKeyRing.Entry key = ring.active(endpoint);
        if (key != null) return decryptApiKey(key.encrypted());
        if (ring.containsAddress(endpoint)) throw new IOException("请在「管理 API 密钥」中选择这家服务使用的密钥。");
        return "";
    }

    private void storeApiKeys(ApiKeyRing ring, SharedPreferences.Editor edit) throws IOException, JSONException {
        JSONArray rows = new JSONArray();
        for (ApiKeyRing.Entry key : ring.entries()) {
            rows.put(new JSONObject().put("id", key.id()).put("endpoint", key.endpoint()).put("name", key.name())
                    .put("encrypted", key.encrypted()).put("active", key.active()));
        }
        commit(edit.putString(API_KEYS, rows.toString()).remove(LEGACY_KEY));
    }

    private static void commit(SharedPreferences.Editor edit) throws IOException {
        if (!edit.commit()) throw new IOException("手机未能保存 API 设置");
    }

    private static String encryptApiKey(String key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey());
        byte[] encrypted = cipher.doFinal(key.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP);
    }

    private static String decryptApiKey(String encoded) throws Exception {
        String[] parts = encoded.split(":", -1);
        if (parts.length != 2) throw new IOException("密钥存储格式有误");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    private static SecretKey encryptionKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator keys = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        keys.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return keys.generateKey();
    }
}
