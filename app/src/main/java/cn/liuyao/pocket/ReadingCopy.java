package cn.liuyao.pocket;

import java.util.LinkedHashSet;
import java.util.Set;

final class ReadingCopy {
    private ReadingCopy() {}

    static String chart(AppStorage.Saved record, Liuyao.Chart chart) {
        StringBuilder text = new StringBuilder("占问类别 ").append(record.topic().label);
        String question = record.visibleQuestion();
        if (!question.isEmpty()) text.append("\n占问 ").append(question);
        if (record.gender() != OfflineReading.Gender.UNSPECIFIED) {
            text.append("\n占问者性别 ").append(record.gender().label);
        }
        return text.append("\n\n").append(chart.summary()).append("\n\n").append(chart.description()).toString();
    }

    static String offline(AppStorage.Saved record, Knowledge knowledge) {
        StringBuilder text = new StringBuilder(record.visibleReadingText(record.report().summary()));
        for (OfflineReading.Finding finding : record.report().findings()) {
            text.append("\n\n").append(finding(record, finding, knowledge));
        }
        return text.toString();
    }

    static String finding(AppStorage.Saved record, OfflineReading.Finding finding, Knowledge knowledge) {
        StringBuilder text = new StringBuilder(finding.label());
        if (!finding.text().isEmpty()) text.append('\n').append(record.visibleReadingText(finding.text()));
        Set<String> quoted = new LinkedHashSet<>();
        for (OfflineReading.Evidence evidence : finding.evidence()) {
            Knowledge.Note note = knowledge.get(evidence.noteId());
            if (note == null) continue;
            quoted.add(note.id());
            text.append("\n原文「").append(record.visibleReadingText(evidence.quote())).append("」")
                    .append(" — ").append(record.visibleReadingText(note.label()));
        }
        for (String id : new LinkedHashSet<>(finding.sources())) {
            Knowledge.Note note = knowledge.get(id);
            if (note != null && !quoted.contains(id)) text.append("\n出处 ").append(record.visibleReadingText(note.label()));
        }
        return text.toString();
    }

    static String ai(AppStorage.Saved record, String markdown, AppStorage.AiReading reading, Knowledge knowledge, boolean full) {
        StringBuilder references = new StringBuilder();
        for (int i = 0; i < reading.sources().size(); i++) {
            Knowledge.Note note = knowledge.get(reading.sources().get(i));
            String link = "[S" + (i + 1) + "]";
            if (note == null || (!full && !markdown.contains(link))) continue;
            references.append("\n- ").append(link).append(' ').append(record.visibleReadingText(note.label()));
        }
        return references.length() == 0 ? markdown : markdown + "\n\n引用资料" + references;
    }
}
