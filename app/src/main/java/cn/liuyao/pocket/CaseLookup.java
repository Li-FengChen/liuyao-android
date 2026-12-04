package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CaseLookup {
    private static final int UNKNOWN_CHANGE = -1;
    private static final Map<String, Integer> NAMES = names();
    static final String NAME = String.join("|", NAMES.keySet().stream()
            .sorted(Comparator.comparingInt(String::length).reversed()).toArray(String[]::new));
    static final Pattern CAST = Pattern.compile(
            "得\\s*[“「『《\"']?\\s*(" + NAME + ")(?:卦)?(?:\\s*(?:之|变为|变作)\\s*("
                    + NAME + ")(?:卦)?)?(?=$|[\\s“”「」『』《》\"'（(：:，,。；;、])");
    static final Pattern COLUMN = Pattern.compile("[乾坎艮震巽离坤兑]宫[：:]\\s*(" + NAME
            + ")(?:卦)?(?=$|[\\s（(])");
    private static final Pattern DATE = Pattern.compile("月.{0,12}日");
    private static final Pattern STATIC = Pattern.compile("^[\\s”」』》\"'（(，,、]*(?:静卦|六爻(?:皆静|安静|俱静))");
    private final Map<Integer, List<Entry>> byHexagram = new HashMap<>();
    private final Map<Integer, List<Entry>> byChangedHexagram = new HashMap<>();

    record Entry(String noteId, int line, int diagramHeading, int original, int changed, String caption) {
        boolean exact(int targetChange) { return changed == targetChange; }

        String patternLabel() {
            String base = Liuyao.name(original);
            if (changed < 0) return base + " · 变卦未标";
            return changed == original ? base + " · 静卦" : base + " → " + Liuyao.name(changed);
        }
    }

    CaseLookup(Knowledge knowledge) {
        for (Knowledge.Note note : knowledge.all()) {
            if (note.id().startsWith("典籍/") || note.imported()) index(note);
        }
        Comparator<Entry> sourceOrder = Comparator.comparing(Entry::noteId).thenComparingInt(Entry::line);
        for (List<Entry> entries : byHexagram.values()) entries.sort(sourceOrder);
        for (List<Entry> entries : byChangedHexagram.values()) entries.sort(sourceOrder);
    }

    List<Entry> find(int original) {
        return byHexagram.getOrDefault(original, java.util.Collections.emptyList());
    }

    List<Entry> involving(int mask) {
        List<Entry> matches = new ArrayList<>(find(mask));
        matches.addAll(byChangedHexagram.getOrDefault(mask, List.of()));
        return matches;
    }

    static int maskForName(String name) { return NAMES.getOrDefault(name, UNKNOWN_CHANGE); }

    private void index(Knowledge.Note note) {
        String[] lines = note.body().split("\n");
        List<Entry> entries = new ArrayList<>();
        boolean inCode = false;
        boolean lastWasProse = false;
        for (int line = 0; line < lines.length; line++) {
            String raw = lines[line].trim();
            if (raw.startsWith("```") || raw.startsWith("~~~")) { inCode = !inCode; continue; }
            if (inCode || raw.isEmpty() || raw.startsWith("#")) continue;
            if (raw.contains("得") && isCaseSentence(raw)) {
                Matcher cast = CAST.matcher(raw);
                if (cast.find()) {
                    int original = NAMES.get(cast.group(1));
                    int changed = cast.group(2) == null
                            ? (STATIC.matcher(raw.substring(cast.end())).find() ? original : UNKNOWN_CHANGE) : NAMES.get(cast.group(2));
                    entries.add(new Entry(note.id(), line, line, original, changed, caption(raw)));
                    lastWasProse = true;
                    continue;
                }
            }
            if (raw.length() < 120 && COLUMN.matcher(raw).lookingAt() && followedByPicture(lines, line)) {
                Matcher column = COLUMN.matcher(raw);
                column.find();
                int original = NAMES.get(column.group(1));
                int changed = column.find() ? NAMES.get(column.group(1)) : UNKNOWN_CHANGE;
                Entry prior = entries.isEmpty() ? null : entries.get(entries.size() - 1);
                if (lastWasProse && prior != null && line - prior.line() <= 4 && original == prior.original()) {
                    int combined = prior.changed() < 0 ? changed : changed < 0 || changed == prior.changed()
                            ? prior.changed() : UNKNOWN_CHANGE;
                    entries.set(entries.size() - 1, new Entry(note.id(), prior.line(), line, original, combined, prior.caption()));
                } else {
                    entries.add(new Entry(note.id(), line, line, original, changed, caption(raw)));
                }
                lastWasProse = false;
            }
        }
        for (Entry entry : entries) {
            byHexagram.computeIfAbsent(entry.original(), key -> new ArrayList<>()).add(entry);
            if (entry.changed() >= 0 && entry.changed() != entry.original()) {
                byChangedHexagram.computeIfAbsent(entry.changed(), key -> new ArrayList<>()).add(entry);
            }
        }
    }

    private static boolean isCaseSentence(String line) {
        return DATE.matcher(line).find() || line.contains("占") || line.contains("卜")
                || line.startsWith("又得") || line.startsWith("再得");
    }

    private static boolean followedByPicture(String[] lines, int position) {
        for (int i = position + 1; i < lines.length && i <= position + 4; i++) {
            String next = lines[i].trim();
            if (!next.isEmpty()) return next.startsWith("![");
        }
        return false;
    }

    private static String caption(String source) {
        String text = source.replaceAll("\\s+", " ");
        return text.length() <= 100 ? text : text.substring(0, 99) + "…";
    }

    private static Map<String, Integer> names() {
        Map<String, Integer> result = new HashMap<>();
        for (int mask = 0; mask < 64; mask++) {
            String name = Liuyao.name(mask);
            result.put(name, mask);
            result.put(name.charAt(1) == '为' ? name.substring(0, 1) : name.substring(2), mask);
        }
        result.put("遯", result.get("遁"));
        result.put("天山遯", result.get("天山遁"));
        result.put("恆", result.get("恒"));
        result.put("雷风恆", result.get("雷风恒"));
        result.put("垢", result.get("姤"));
        return result;
    }
}
