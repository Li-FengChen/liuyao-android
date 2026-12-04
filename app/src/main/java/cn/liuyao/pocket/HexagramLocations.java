package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class HexagramLocations {
    private static final Pattern LINK_TARGET = Pattern.compile("(?<=\\])\\([^)]+\\)");
    private HexagramLocations() {}

    record Entry(Knowledge.Note note, int line, int priority, String context) {}

    static List<Entry> find(Knowledge knowledge, DiagramCatalog catalog, int mask) {
        List<Entry> results = new ArrayList<>();
        char symbol = HexagramSymbols.hexagram(mask);
        String name = Liuyao.name(mask);
        String shortName = name.charAt(1) == '为' ? name.substring(0, 1) : name.substring(2);
        for (Knowledge.Note note : knowledge.all()) {
            Set<Integer> seen = new HashSet<>();
            for (DiagramCatalog.Panel panel : catalog.panels(note).values()) {
                String role = figureRole(panel.diagram(), mask);
                if (role.isEmpty()) continue;
                seen.add(panel.line());
                if (panel.captionLine() >= 0) seen.add(panel.captionLine());
                String text = panel.caption().isEmpty() ? role : role + " · " + panel.caption();
                results.add(new Entry(note, panel.line(), 1, preview(text)));
            }
            boolean inFence = false;
            boolean jingEntry = note.id().endsWith("/" + name + "/" + name + ".md") && note.book().equals("京氏易传");
            if (note.imported() && (note.title().equals(shortName) || note.title().equals(shortName + "卦")
                    || note.title().equals(name) || note.title().equals("《" + shortName + "卦》"))) {
                results.add(new Entry(note, 0, 3, note.title()));
            }
            String[] lines = note.body().split("\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.startsWith("```") || line.startsWith("~~~")) { inFence = !inFence; continue; }
                if (inFence || seen.contains(i) || line.isEmpty() || line.startsWith("![") || line.startsWith("<")) continue;
                String text = line.indexOf('[') < 0 ? line : LINK_TARGET.matcher(line).replaceAll("");
                boolean heading = text.startsWith("#");
                if (heading) text = text.substring(text.indexOf(' ') + 1).replaceFirst("\\s+#+$", "");
                boolean shortNotation = text.contains(shortName + "卦") || (heading && shortName.equals(text));
                boolean literal = text.indexOf(symbol) >= 0;
                if (literal && jingEntry) {
                    results.add(new Entry(note, i, 0, "《京氏易传》原文小节"));
                } else if (literal || (!jingEntry && (text.contains(name) || shortNotation || (text.contains("得") && namedCase(text, mask))))) {
                    results.add(new Entry(note, i, literal ? 2 : 3, preview(text)));
                }
            }
        }
        results.sort(Comparator.comparingInt(Entry::priority).thenComparing(entry -> entry.note().id())
                .thenComparingInt(Entry::line));
        return results;
    }

    static String figureRole(DiagramCatalog.Diagram diagram, int mask) {
        if (diagram == null || diagram.fragment()) return "";
        for (DiagramCatalog.Glyph glyph : diagram.glyphs()) {
            if (glyph.strokes().size() != 6 || HexagramSymbols.strokeMask(glyph.strokes()) != mask) continue;
            if (glyph.name().startsWith("本卦 ·")) return "卦图本卦";
            if (glyph.name().startsWith("变卦 ·")) return "卦图变卦";
            return "卦图";
        }
        return "";
    }

    private static boolean namedCase(String text, int mask) {
        Matcher cast = CaseLookup.CAST.matcher(text);
        while (cast.find()) {
            if (CaseLookup.maskForName(cast.group(1)) == mask
                    || (cast.group(2) != null && CaseLookup.maskForName(cast.group(2)) == mask)) return true;
        }
        return false;
    }

    private static String preview(String value) {
        return value.length() <= 105 ? value : value.substring(0, 104) + "…";
    }
}
