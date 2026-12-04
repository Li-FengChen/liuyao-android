package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.TreeMap;
import java.util.TreeSet;

final class AiKnowledge {
    private final Knowledge knowledge;
    private final Map<String, Integer> references = new LinkedHashMap<>();

    private final List<Passage> passages = new ArrayList<>();

    record Passage(String source, String text) {}

    AiKnowledge(Knowledge knowledge, DiagramCatalog diagrams, Liuyao.Chart chart) {
        this.knowledge = knowledge;
        CaseLookup cases = new CaseLookup(knowledge);
        Map<Knowledge.Note, NavigableSet<Integer>> locations = new LinkedHashMap<>();
        collect(locations, KnowledgeMatches.find(knowledge, diagrams, cases, chart, chart.original));
        if (chart.hasChanges()) collect(locations, KnowledgeMatches.find(knowledge, diagrams, cases, chart, chart.changed));
        locations.forEach((note, lines) -> addPassages(note, lines, diagrams));
    }

    List<String> sources() { return new ArrayList<>(references.keySet()); }

    List<Passage> passages() { return List.copyOf(passages); }

    private static void collect(Map<Knowledge.Note, NavigableSet<Integer>> locations, List<KnowledgeMatches.Match> matches) {
        for (KnowledgeMatches.Match match : matches) {
            locations.computeIfAbsent(match.note(), ignored -> new TreeSet<>()).add(match.line());
        }
    }

    private void addPassages(Knowledge.Note note, NavigableSet<Integer> locations, DiagramCatalog diagrams) {
        register(note.id());
        String[] lines = note.body().split("\n", -1);
        NavigableMap<Integer, Integer> headings = new TreeMap<>();
        headings.put(0, 0);
        for (MarkdownPage.HeadingLine heading : MarkdownPage.headingLines(note.body())) {
            headings.put(heading.line(), heading.level());
        }
        headings.put(lines.length, 0);
        NavigableSet<Integer> sections = new TreeSet<>();
        for (int line : locations) sections.add(headings.floorKey(line));
        Map<Integer, DiagramCatalog.Panel> panels = diagrams.panels(note);
        int coveredUntil = 0;
        for (int start : sections) {
            if (start < coveredUntil) continue;
            int end = headings.higherKey(start);
            if (locations.contains(start) && headings.get(start) > 0) {
                int level = headings.get(start);
                while (headings.get(end) > level) end = headings.higherKey(end);
            }
            coveredUntil = end;
            StringBuilder passage = new StringBuilder();
            for (int line = start; line < end; line++) {
                DiagramCatalog.Panel panel = panels.get(line);
                if (panel == null) {
                    passage.append(lines[line]);
                } else if (panel.diagram() != null) {
                    for (DiagramCatalog.Glyph glyph : panel.diagram().glyphs()) {
                        boolean fragment = panel.diagram().fragment();
                        passage.append("> ").append(HexagramSymbols.text(glyph, fragment)).append(' ')
                                .append(HexagramSymbols.caption(glyph, fragment)).append(' ')
                                .append(HexagramSymbols.moving(glyph)).append('\n');
                    }
                }
                passage.append('\n');
            }
            passages.add(new Passage(reference(note.id()) + " " + note.label(), passage.toString()));
        }
    }

    private String reference(String id) {
        return "[S" + references.get(id) + "]";
    }

    String search(String rawQuery) {
        String query = bounded(rawQuery, 180);
        if (query.isEmpty()) return "请提供书名、章名或六爻术语。";
        List<Knowledge.Note> matches = knowledge.search(query, false, 5);
        if (matches.isEmpty()) return "没有命中的知识库笔记。可以换一组关键词。";
        StringBuilder found = new StringBuilder();
        for (Knowledge.Note note : matches) {
            register(note.id());
            found.append(reference(note.id())).append(' ').append(note.label()).append('\n')
                    .append(note.excerpt(query, 210)).append('\n');
        }
        return found.toString();
    }

    String read(String requested, String rawQuery) {
        String reference = bounded(requested, 10).toUpperCase(Locale.ROOT).replace("[", "").replace("]", "");
        for (String id : references.keySet()) {
            if (!("S" + references.get(id)).equals(reference)) continue;
            Knowledge.Note note = knowledge.get(id);
            return "[" + reference + "] " + note.label() + "\n" + excerpt(note, bounded(rawQuery, 180), 2200);
        }
        return "该编号不在本次提供的资料中。请先搜索，再按结果编号读取。";
    }

    private void register(String id) {
        if (!references.containsKey(id)) references.put(id, references.size() + 1);
    }

    private static String excerpt(Knowledge.Note note, String query, int limit) {
        String plain = note.plain().replace("**", "");
        if (plain.length() <= limit) return plain;
        if (!query.trim().isEmpty()) {
            String hit = note.excerpt(query, Math.min(120, limit)).replaceFirst("…$", "");
            int index = plain.indexOf(hit);
            if (index >= 0) {
                int start = Math.max(0, index - limit / 5);
                return (start > 0 ? "…" : "") + bounded(plain.substring(start), limit) + "…";
            }
        }
        return bounded(plain, limit) + "…";
    }

    private static String bounded(String value, int limit) {
        String trimmed = value.trim();
        if (trimmed.length() <= limit) return trimmed;
        int end = Character.isHighSurrogate(trimmed.charAt(limit - 1)) ? limit - 1 : limit;
        return trimmed.substring(0, end);
    }
}
