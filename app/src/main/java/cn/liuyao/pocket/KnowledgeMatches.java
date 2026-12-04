package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class KnowledgeMatches {
    private KnowledgeMatches() {}

    record Match(Knowledge.Note note, int line, int priority, String context, String marker) {}

    private record Position(String noteId, int line) {}

    static List<Match> find(Knowledge knowledge, DiagramCatalog diagrams, CaseLookup cases, Liuyao.Chart chart, int mask) {
        List<Match> matches = new ArrayList<>();
        Set<Position> shownCases = new HashSet<>();
        for (CaseLookup.Entry entry : cases.involving(mask)) {
            Knowledge.Note note = knowledge.get(entry.noteId());
            if (note == null || !shownCases.add(new Position(entry.noteId(), entry.line()))) continue;
            shownCases.add(new Position(entry.noteId(), entry.diagramHeading()));
            boolean sameCast = entry.original() == chart.original && entry.exact(chart.changed);
            String detail = (sameCast ? "完整同卦" : "古籍卦例") + " · " + entry.patternLabel() + "\n" + entry.caption();
            matches.add(new Match(note, entry.line(), sameCast ? 1 : 2, detail, MarkdownPage.CASE_HEADING));
        }
        for (HexagramLocations.Entry entry : HexagramLocations.find(knowledge, diagrams, mask)) {
            String id = entry.note().id();
            if (shownCases.contains(new Position(id, entry.line()))) continue;
            DiagramCatalog.Panel panel = diagrams.panels(entry.note()).get(entry.line());
            if (panel != null && shownCases.contains(new Position(id, panel.captionLine()))) continue;
            int priority = entry.priority() == 0 ? 0 : entry.priority() + 2;
            matches.add(new Match(entry.note(), entry.line(), priority, entry.context(), MarkdownPage.HEXAGRAM_HEADING));
        }
        matches.sort(Comparator.comparingInt(Match::priority).thenComparing(item -> item.note().id()).thenComparingInt(Match::line));
        return matches;
    }
}
