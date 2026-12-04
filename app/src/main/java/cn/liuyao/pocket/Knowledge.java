package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Knowledge {
    private static final Pattern WORD = Pattern.compile("\\p{sc=Han}+|[a-z0-9]+|[䷀-䷿☰-☷⚊⚋]", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEADING = Pattern.compile("(?m)^#\\s+(.+)$");
    private static final Pattern LINK = Pattern.compile("\\[\\[([^|\\]]+)(?:\\|([^\\]]+))?]]");
    private final Map<String, Note> notes = new HashMap<>();
    private DiagramCatalog diagramCatalog;

    record Note(String id, String fileName, String title, String book, String volume, String body,
                Map<String, String> metadata, boolean imported) {
        String importPath() { return metadata.getOrDefault("import-path", ""); }
        String importOrigin() { return metadata.getOrDefault("import-origin", ""); }
        String importFolder() {
            int slash = importPath().lastIndexOf('/');
            return slash < 0 ? "" : importPath().substring(0, slash);
        }

        String label() {
            if (book.isEmpty()) return title;
            return "《" + book + "》" + (volume.isEmpty() ? "" : " · " + volume) + " · " + title;
        }

        String plain() {
            Matcher links = LINK.matcher(body);
            StringBuffer text = new StringBuffer();
            while (links.find()) {
                links.appendReplacement(text, Matcher.quoteReplacement(links.group(2) == null ? links.group(1) : links.group(2)));
            }
            return links.appendTail(text).toString();
        }

        String excerpt(String query, int limit) {
            Set<String> terms = terms(query);
            String bestLine = "";
            int bestScore = -1;
            boolean inCode = false;
            for (String line : plain().split("\n")) {
                String clean = line.trim();
                if (clean.startsWith("```") || clean.startsWith("~~~")) { inCode = !inCode; continue; }
                if (inCode || clean.isEmpty() || clean.startsWith("#") || clean.startsWith("---")) continue;
                clean = clean.replaceFirst("^(?:>\\s*|[-*]\\s*)+", "").replace("**", "");
                int score = termScore(clean, terms);
                if (score > bestScore) { bestLine = clean; bestScore = score; }
            }
            if (bestLine.isEmpty()) bestLine = title;
            return bestLine.length() <= limit ? bestLine : bestLine.substring(0, limit) + "…";
        }
    }

    static Note parse(String id, String fileName, String markdown, boolean imported) {
        return parse(id, fileName, markdown, imported, "", "");
    }

    static Note parse(String id, String fileName, String markdown, boolean imported, String importPath, String origin) {
        String body = markdown.replace("\r\n", "\n").replace('\r', '\n');
        if (body.startsWith("\uFEFF")) body = body.substring(1);
        Map<String, String> fields = new HashMap<>();
        if (body.startsWith("---\n")) {
            Matcher close = Pattern.compile("(?m)^---[ \\t]*$").matcher(body);
            if (close.find(4) && body.substring(4, close.start()).trim().matches("(?s)^[\\w-]+[ \\t]*:.*")) {
                for (String field : body.substring(4, close.start()).split("\n")) {
                    int separator = field.indexOf(':');
                    if (separator < 1) continue;
                    String name = field.substring(0, separator).trim();
                    if (!name.matches("[\\w-]+")) continue;
                    String value = field.substring(separator + 1).trim();
                    if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                            || (value.startsWith("'") && value.endsWith("'")))) {
                        value = value.substring(1, value.length() - 1);
                    }
                    fields.put(name, value);
                }
                body = body.substring(close.end()).replaceFirst("^\n+", "");
            }
        }
        if (body.trim().isEmpty()) throw new IllegalArgumentException("Markdown 内容为空");
        fields.remove("import-path");
        fields.remove("import-origin");
        if (imported && !importPath.isEmpty()) {
            fields.put("import-path", importPath);
            fields.put("import-origin", origin);
        }
        Matcher heading = HEADING.matcher(body);
        String title = fields.getOrDefault("title", "");
        if (title.isEmpty()) title = heading.find() ? heading.group(1) : fileName.replaceFirst("(?i)\\.(?:md|markdown)$", "");
        String book = fields.getOrDefault("book", "");
        String volume = fields.getOrDefault("volume", "");
        if (!imported && id.startsWith("典籍/")) {
            String[] path = id.split("/");
            if (path.length >= 3 && book.isEmpty()) book = path[1];
            if (path.length >= 4 && volume.isEmpty()) volume = LibraryTree.displayName(path[2]);
        }
        return new Note(id, fileName, title, book, volume,
                body, Collections.unmodifiableMap(fields), imported);
    }

    void put(Note note) { notes.put(note.id(), note); }
    void remove(String id) { notes.remove(id); }
    Note get(String id) { return notes.get(id); }
    Collection<Note> all() { return notes.values(); }

    void diagramSearch(DiagramCatalog catalog) { diagramCatalog = catalog; }

    Knowledge snapshot() {
        Knowledge copy = new Knowledge();
        copy.notes.putAll(notes);
        copy.diagramCatalog = diagramCatalog;
        return copy;
    }

    Note findLink(Note source, String target) {
        String path = target.trim().replace('\\', '/');
        if (path.isEmpty()) return source;
        if (!source.importPath().isEmpty()) {
            String relative = cleanPath(path.startsWith("/") ? source.importPath().split("/", 2)[0] + path
                    : (source.importFolder().isEmpty() ? "" : source.importFolder() + "/") + path);
            if (relative != null) {
                for (Note candidate : notes.values()) {
                    if (candidate.importPath().isEmpty() || !source.importOrigin().equals(candidate.importOrigin())) continue;
                    String location = candidate.importPath();
                    if (location.equals(relative) || location.equals(relative + ".md") || location.equals(relative + ".markdown")) {
                        return candidate;
                    }
                }
            }
        }
        String normalized = relativePath(source, path);
        Note explicit = noteAt(normalized);
        if (explicit == null) explicit = noteAt(cleanPath(path));
        if (explicit != null || path.contains("/")) return explicit;

        String name = withoutExtension(path);
        Note best = null;
        int score = -1;
        boolean tie = false;
        for (Note candidate : notes.values()) {
            String stem = withoutExtension(candidate.fileName());
            boolean exact = stem.equalsIgnoreCase(name);
            if (!exact && !candidate.title().equalsIgnoreCase(name)
                    && !stem.replaceFirst("^\\d+-", "").equalsIgnoreCase(name)) continue;
            int rank = exact ? 1 : 0;
            if (candidate.imported() == source.imported()) rank += 2;
            if (!source.importPath().isEmpty() && !candidate.importPath().isEmpty()
                    && source.importOrigin().equals(candidate.importOrigin())) rank += 16;
            if (!source.book().isEmpty() && source.book().equals(candidate.book())) rank += 4;
            if (!source.imported() && !candidate.imported() && folder(source.id()).equals(folder(candidate.id()))) rank += 8;
            if (rank == score) tie = true;
            if (rank > score) { best = candidate; score = rank; tie = false; }
        }
        return tie ? null : best;
    }

    private Note noteAt(String path) {
        if (path == null) return null;
        Note exact = notes.get(path);
        return exact != null ? exact : notes.get(path + ".md");
    }

    private static String cleanPath(String path) {
        ArrayDeque<String> parts = new ArrayDeque<>();
        for (String part : path.split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) {
                if (parts.isEmpty()) return null;
                parts.removeLast();
            } else parts.addLast(part);
        }
        return String.join("/", parts);
    }

    private static String folder(String id) { return id.substring(0, id.lastIndexOf('/') + 1); }
    static String relativePath(Note note, String path) {
        return path.startsWith("/") ? null : cleanPath(folder(note.id()) + path);
    }
    private static String withoutExtension(String name) { return name.replaceFirst("(?i)\\.(md|markdown)$", ""); }

    List<Note> search(String query, boolean importedOnly, int limit) {
        return search(query, note -> !importedOnly || note.imported(), limit);
    }

    List<Note> search(String query, Predicate<Note> scope, int limit) {
        Set<String> terms = terms(query);
        Set<Integer> hexagrams = new LinkedHashSet<>();
        for (int i = 0; i < query.length(); i++) {
            int mask = HexagramSymbols.mask(query.charAt(i));
            if (mask >= 0) hexagrams.add(mask);
        }
        String alias = query.trim();
        int named = CaseLookup.maskForName(alias);
        if (named < 0 && alias.endsWith("卦")) named = CaseLookup.maskForName(alias.substring(0, alias.length() - 1));
        if (named >= 0) hexagrams.add(named);
        record Match(Note note, int score) {}
        List<Match> matches = new ArrayList<>();
        for (Note note : notes.values()) {
            if (!scope.test(note)) continue;
            int score = 5 * termScore(note.title(), terms) + 2 * termScore(note.book(), terms)
                    + termScore(note.metadata().getOrDefault("tags", "") + " " + note.body(), terms);
            for (int mask : hexagrams) {
                if (note.body().indexOf(HexagramSymbols.hexagram(mask)) >= 0) score += 10;
                if (diagramCatalog != null && diagramCatalog.panels(note).values().stream()
                        .anyMatch(panel -> !HexagramLocations.figureRole(panel.diagram(), mask).isEmpty())) score += 8;
            }
            if (terms.isEmpty() || score > 0) matches.add(new Match(note, score));
        }
        matches.sort(Comparator.comparingInt(Match::score).reversed()
                .thenComparing(match -> match.note().label()).thenComparing(match -> match.note().id()));
        List<Note> result = new ArrayList<>();
        for (Match match : matches) {
            if (result.size() == limit) break;
            result.add(match.note());
        }
        return result;
    }

    List<Note> useGodRules(String category, String question) {
        List<Note> result = new ArrayList<>();
        String normalizedQuestion = question.toLowerCase(Locale.ROOT);
        for (Note note : notes.values()) {
            Map<String, String> fields = note.metadata();
            if (!note.imported() || !"use-god".equals(fields.get("liuyao-mode"))
                    || !category.equals(fields.get("category")) || OfflineReading.target(fields.get("use-god")) < 0) continue;
            String keywords = fields.getOrDefault("keywords", "").replaceAll("[\\[\\]\"']", "");
            for (String keyword : keywords.split("[,，、]")) {
                String needle = keyword.trim().toLowerCase(Locale.ROOT);
                if (!needle.isEmpty() && normalizedQuestion.contains(needle)) {
                    result.add(note);
                    break;
                }
            }
        }
        result.sort(Comparator.comparing(Note::id));
        return result;
    }

    private static Set<String> terms(String query) {
        Set<String> result = new LinkedHashSet<>();
        Matcher matcher = WORD.matcher(query.toLowerCase(Locale.ROOT));
        while (matcher.find() && result.size() < 100) {
            String token = matcher.group();
            if (Character.UnicodeScript.of(token.charAt(0)) == Character.UnicodeScript.HAN && token.length() > 2) {
                for (int i = 0; i < token.length() - 1 && result.size() < 100; i++) result.add(token.substring(i, i + 2));
            } else result.add(token);
        }
        return result;
    }

    private static int termScore(String text, Set<String> terms) {
        String normalized = text.toLowerCase(Locale.ROOT);
        int score = 0;
        for (String term : terms) if (normalized.contains(term)) score++;
        return score;
    }
}
