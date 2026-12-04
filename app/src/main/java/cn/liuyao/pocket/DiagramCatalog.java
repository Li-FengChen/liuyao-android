package cn.liuyao.pocket;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

final class DiagramCatalog {
    private static final String TRIGRAMS = "坤震坎兑艮离巽乾";
    private static final Pattern NAMED = Pattern.compile("^(" + CaseLookup.NAME + ")(?:卦)?(?:\\s*[（(][^）)]*[）)])?$");
    private static final Pattern TITLE = Pattern.compile("宫[：:]《(" + CaseLookup.NAME + ")》");
    private static final Pattern PAIR = Pattern.compile("(?:本|正)卦[：:]?\\s*(" + CaseLookup.NAME
            + ")\\s+变卦[：:]?\\s*(" + CaseLookup.NAME + ")");
    private static final Pattern TRIGRAM = Pattern.compile("(?:^|\\s)([乾坤震巽坎离艮兑])(?:三连|六断|仰盂|覆碗|中虚|中满|上缺|下断|为[父母]|[长中少][男女])");
    private static final Pattern BAR = Pattern.compile("(━[ \\t　]{1,2}━|▄▄[ \\t　]{1,3}▄▄|─[ \\t　]{1,2}─|━{2,}|▄{3,}|─{2,})([ \\t]*(?:应|世)?[ \\t]*[○〇Ｏ×ＸX])?");
    private static final String KIN = "(?:父母|兄弟|子孙|妻财|官鬼)";
    private static final String SIGN = "(○|〇|Ｏ|×|Ｘ|X|/|／|∥|丶丶|丶)";
    private static final Pattern NOTATION = Pattern.compile("^(?:" + SIGN + "\\s*" + KIN + "|" + KIN + "\\s*" + SIGN
            + "(?=\\s*[子丑寅卯辰巳午未申酉戌亥]))");
    private static final Pattern IMAGE = Pattern.compile("(?m)^!\\[卦象原图\\]\\(([^)\\n]+)\\)[ \\t]*$");
    private static final Pattern DETAILS = Pattern.compile("(?s)<details>.*?</details>");

    record Stroke(boolean yang, boolean moving) {}
    record Glyph(String name, List<Stroke> strokes) {}
    record Diagram(List<Glyph> glyphs, boolean fragment) {}
    record Continuation(String path, String caption, String interveningRows) {}
    record Panel(int line, int captionLine, String caption, Diagram diagram, List<String> sources) {}
    private record CaseHint(int line, String text, int original, int changed) {}
    private record Figure(String section, String caption, String transcription) {}
    private record Reference(String path, int start, int end) {}

    private final Map<String, List<Figure>> figures = new HashMap<>();
    private final Map<String, Integer> lastFigureOnPage = new HashMap<>();
    private final Map<Knowledge.Note, Map<Integer, Panel>> layouts = new ConcurrentHashMap<>();

    static DiagramCatalog load(Reader source) throws IOException {
        DiagramCatalog result = new DiagramCatalog();
        BufferedReader lines = new BufferedReader(source);
        for (String line; (line = lines.readLine()) != null;) {
            if (line.trim().isEmpty()) continue;
            try {
                JSONObject json = new JSONObject(line);
                String path = json.getString("image_path");
                if (!MarkdownPage.isPicture(path)) throw new IOException("无法识别卦图位置 " + path);
                result.figures.computeIfAbsent(path, key -> new ArrayList<>())
                        .add(new Figure(json.getString("section_id"), json.getString("caption"), json.getString("transcription")));
                result.lastFigureOnPage.merge(pageKey(path), partNumber(path), Math::max);
            } catch (JSONException invalid) {
                throw new IOException("卦图资料格式有误", invalid);
            }
        }
        return result;
    }

    int size() { return figures.size(); }

    Map<Integer, Panel> panels(Knowledge.Note note) {
        if (note == null || note.imported() || !note.body().contains("![卦象原图]")) return Collections.emptyMap();
        return layouts.computeIfAbsent(note, this::buildPanels);
    }

    private Map<Integer, Panel> buildPanels(Knowledge.Note note) {
        Map<Integer, Panel> output = new LinkedHashMap<>();
        Map<String, Continuation> continuations = continuations(note);
        Map<String, Integer> uses = new HashMap<>();
        Map<String, Panel> preceding = new HashMap<>();
        Panel last = null;
        CaseHint hint = null;
        boolean inDetails = false;
        String[] lines = note.body().split("\n");
        for (int i = 0; i < lines.length; i++) {
            String text = lines[i].trim();
            if (text.equals("<details>")) inDetails = true;
            if (inDetails) {
                if (text.equals("</details>")) inDetails = false;
                continue;
            }
            if (text.isEmpty() || isRow(text)) continue;
            Matcher image = IMAGE.matcher(text);
            if (!image.matches()) {
                hint = caseHint(text, i);
                continue;
            }
            String path = Knowledge.relativePath(note, MarkdownPage.decode(image.group(1)));
            if (!MarkdownPage.isPicture(path)) continue;
            Panel parent = preceding.remove(path);
            if (parent != null) {
                parent.sources().add(path);
                output.put(i, new Panel(i, -1, "", null, List.of()));
                continue;
            }
            int occurrence = uses.merge(path, 1, Integer::sum) - 1;
            Continuation expansion = continuations.get(path);
            Diagram diagram = diagram(path, note, occurrence, expansion);
            boolean rowCut = diagram.fragment() || diagram.glyphs().stream()
                    .allMatch(glyph -> glyph.name().isEmpty() && glyph.strokes().size() < 6);
            if (hint != null && rowCut && expansion == null) {
                if (last != null && last.captionLine() == hint.line() && matchesCase(last.diagram(), hint)) {
                    last.sources().add(path);
                    output.put(i, new Panel(i, -1, "", null, List.of()));
                    continue;
                }
                diagram = namedDiagram(hint.original(), hint.changed());
            }
            if (path.endsWith("/0020_02.png") && path.contains("/增删卜易/")) {
                diagram = namedDiagram(CaseLookup.maskForName("泽天夬"), CaseLookup.maskForName("天风姤"));
            }
            if (path.endsWith("/0026_01.png") && path.contains("/增删卜易/")) {
                diagram = new Diagram(List.of(new Glyph("阳动化阴", List.of(new Stroke(false, false))),
                        new Glyph("阴动化阳", List.of(new Stroke(true, false)))), true);
            }
            if (path.endsWith("/1456_01.png") && path.contains("/火珠林/")) diagram = null;
            last = new Panel(i, hint == null ? -1 : hint.line(), hint == null ? "" : hint.text(), diagram,
                    new ArrayList<>(List.of(path)));
            output.put(i, last);
            if (expansion != null) preceding.put(expansion.path(), last);
        }
        output.replaceAll((line, panel) -> new Panel(panel.line(), panel.captionLine(), panel.caption(), panel.diagram(),
                List.copyOf(panel.sources())));
        return Collections.unmodifiableMap(output);
    }

    private static boolean matchesCase(Diagram diagram, CaseHint hint) {
        if (diagram == null || diagram.fragment() || diagram.glyphs().isEmpty()) return false;
        List<Glyph> glyphs = diagram.glyphs();
        return glyphs.get(0).strokes().size() == 6 && HexagramSymbols.strokeMask(glyphs.get(0).strokes()) == hint.original()
                && (hint.changed() < 0 || (glyphs.size() == 2 && HexagramSymbols.strokeMask(glyphs.get(1).strokes()) == hint.changed()));
    }

    private static CaseHint caseHint(String caption, int line) {
        Matcher columns = CaseLookup.COLUMN.matcher(caption);
        if (columns.lookingAt()) {
            int original = CaseLookup.maskForName(columns.group(1));
            return new CaseHint(line, caption, original, columns.find() ? CaseLookup.maskForName(columns.group(1)) : -1);
        }
        if (caption.startsWith("断曰") || caption.length() > 180) return null;
        Matcher cast = CaseLookup.CAST.matcher(caption);
        if (!cast.find()) return null;
        return new CaseHint(line, caption, CaseLookup.maskForName(cast.group(1)),
                cast.group(2) == null ? -1 : CaseLookup.maskForName(cast.group(2)));
    }

    private static Diagram namedDiagram(int original, int changed) {
        if (changed < 0) return new Diagram(List.of(glyph(Liuyao.name(original), 6, original, 0)), false);
        return new Diagram(List.of(glyph("本卦 · " + Liuyao.name(original), 6, original, original ^ changed),
                glyph("变卦 · " + Liuyao.name(changed), 6, changed, 0)), false);
    }

    Map<String, Continuation> continuations(Knowledge.Note note) {
        if (note == null || note.imported()) return Collections.emptyMap();
        Map<String, Continuation> pairs = new HashMap<>();
        String source = note.body();
        Matcher images = IMAGE.matcher(source);
        Reference prior = null;
        while (images.find()) {
            String path = Knowledge.relativePath(note, MarkdownPage.decode(images.group(1)));
            if (!MarkdownPage.isPicture(path)) {
                prior = null;
                continue;
            }
            if (prior != null) {
                Continuation next = continuation(note, source, prior, path, images.start());
                if (next != null) pairs.put(prior.path(), next);
            }
            prior = new Reference(path, images.start(), images.end());
        }
        return pairs;
    }

    private Continuation continuation(Knowledge.Note note, String source, Reference first, String secondPath, int start) {
        String firstPath = first.path();
        List<Figure> upper = figures.get(firstPath);
        List<Figure> lower = figures.get(secondPath);
        if (upper == null || lower == null || upper.size() != 1 || lower.size() != 1
                || partNumber(secondPath) != 1 || partNumber(firstPath) != lastFigureOnPage.get(pageKey(firstPath))
                || !firstPath.substring(0, firstPath.length() - 11).equals(secondPath.substring(0, secondPath.length() - 11))
                || pageNumber(secondPath) != pageNumber(firstPath) + 1) return null;
        Figure a = upper.get(0);
        Figure b = lower.get(0);
        if (!a.section().equals(b.section()) || !a.section().equals(note.metadata().get("id"))) return null;

        String between = DETAILS.matcher(source.substring(first.end(), start)).replaceAll("").trim();
        if (!between.isEmpty() && Arrays.stream(between.split("\\n")).map(String::trim)
                .anyMatch(line -> !line.isEmpty() && !isRow(line))) return null;

        String caption = a.caption().trim();
        String nextCaption = b.caption().trim();
        if (caption.isEmpty() || nextCaption.isEmpty()) return null;
        if (!caption.equals(nextCaption) && !(isRow(nextCaption) && (isRow(caption) || CaseLookup.CAST.matcher(caption).find()))) {
            return null;
        }
        if (isRow(caption)) {
            String prefix = DETAILS.matcher(source.substring(0, first.start())).replaceAll("").trim();
            String[] earlier = prefix.split("\\n");
            for (int i = earlier.length - 1; i >= 0; i--) {
                String line = earlier[i].trim();
                if (line.isEmpty() || isRow(line) || IMAGE.matcher(line).matches()) continue;
                if (CaseLookup.CAST.matcher(line).find()) caption = line;
                break;
            }
        }
        return new Continuation(secondPath, caption, between);
    }

    private static boolean isRow(String line) {
        return line.length() <= 48 && !line.contains("曰") && !line.contains("得") && NOTATION.matcher(line).find();
    }
    private static String pageKey(String path) { return path.substring(0, path.length() - 7); }
    private static int pageNumber(String path) { return Integer.parseInt(path.substring(path.length() - 11, path.length() - 7)); }
    private static int partNumber(String path) { return Integer.parseInt(path.substring(path.length() - 6, path.length() - 4)); }

    Diagram diagram(String path, Knowledge.Note note, int occurrence) {
        return diagram(path, note, occurrence, null);
    }

    Diagram diagram(String path, Knowledge.Note note, int occurrence, Continuation continuation) {
        List<Figure> parts = figures.get(path);
        if (parts == null) return new Diagram(Collections.emptyList(), true);
        Figure part = parts.get(Math.min(occurrence, parts.size() - 1));
        String caption = continuation == null ? part.caption().trim() : continuation.caption();
        String transcription = part.transcription();
        if (continuation != null) {
            transcription += "\n" + continuation.interveningRows() + "\n"
                    + figures.get(continuation.path()).get(0).transcription();
        }
        List<Glyph> trigrams = new ArrayList<>();
        Matcher trigram = TRIGRAM.matcher(caption);
        while (trigram.find()) {
            String name = trigram.group(1);
            trigrams.add(glyph(name + "卦", 3, TRIGRAMS.indexOf(name), 0));
        }
        if (trigrams.size() > 1) return new Diagram(trigrams, false);

        int original = -1;
        int changed = -1;
        Matcher columns = CaseLookup.COLUMN.matcher(caption);
        if (columns.find()) {
            original = CaseLookup.maskForName(columns.group(1));
            if (columns.find()) changed = CaseLookup.maskForName(columns.group(1));
        } else {
            Matcher pair = PAIR.matcher(caption);
            Matcher cast = CaseLookup.CAST.matcher(caption);
            Matcher named = NAMED.matcher(caption);
            if (pair.find()) {
                original = CaseLookup.maskForName(pair.group(1));
                changed = CaseLookup.maskForName(pair.group(2));
            } else if (cast.find()) {
                original = CaseLookup.maskForName(cast.group(1));
                if (cast.group(2) != null) changed = CaseLookup.maskForName(cast.group(2));
            } else if (named.matches()) {
                original = CaseLookup.maskForName(named.group(1));
            } else if (note != null && caption.replace(" ", "").contains("本卦")) {
                Matcher title = TITLE.matcher(note.title());
                if (title.find()) original = CaseLookup.maskForName(title.group(1));
            }
        }

        List<List<Stroke>> rows = new ArrayList<>();
        for (String line : transcription.split("\\R")) {
            List<Stroke> row = readRow(line.trim());
            if (!row.isEmpty()) rows.add(row);
        }
        if (original >= 0 && changed >= 0) {
            return new Diagram(Arrays.asList(glyph("本卦 · " + Liuyao.name(original), 6, original, original ^ changed),
                    glyph("变卦 · " + Liuyao.name(changed), 6, changed, 0)), false);
        }
        if (original >= 0) {
            int moving = 0;
            if (rows.size() == 6 && rows.stream().allMatch(row -> row.size() == 1)) {
                int recorded = 0;
                for (int i = 0; i < 6; i++) {
                    Stroke stroke = rows.get(i).get(0);
                    if (stroke.yang()) recorded |= 1 << (5 - i);
                    if (stroke.moving()) moving |= 1 << (5 - i);
                }
                if (recorded != original) moving = 0;
            }
            return new Diagram(Collections.singletonList(glyph(Liuyao.name(original), 6, original, moving)), false);
        }
        if ((rows.size() == 3 || rows.size() == 6) && rows.stream().allMatch(row -> row.size() == rows.get(0).size())) {
            List<Glyph> glyphs = new ArrayList<>();
            for (int i = 0; i < rows.get(0).size(); i++) {
                List<Stroke> strokes = new ArrayList<>();
                for (List<Stroke> row : rows) strokes.add(row.get(i));
                glyphs.add(new Glyph("", strokes));
            }
            return new Diagram(glyphs, false);
        }
        return new Diagram(rows.isEmpty() ? Collections.emptyList()
                : Collections.singletonList(new Glyph("", rows.stream().flatMap(List::stream)
                        .collect(java.util.stream.Collectors.toList()))), true);
    }

    private static Glyph glyph(String name, int count, int mask, int moving) {
        List<Stroke> strokes = new ArrayList<>();
        for (int i = count - 1; i >= 0; i--) strokes.add(new Stroke((mask & (1 << i)) != 0, (moving & (1 << i)) != 0));
        return new Glyph(name, strokes);
    }

    private static List<Stroke> readRow(String line) {
        List<Stroke> strokes = new ArrayList<>();
        Matcher bars = BAR.matcher(line);
        while (bars.find()) {
            String bar = bars.group(1);
            strokes.add(new Stroke(bar.codePoints().noneMatch(Character::isSpaceChar) && !bar.contains("\t"), bars.group(2) != null));
        }
        if (!strokes.isEmpty()) return strokes;
        Matcher notation = NOTATION.matcher(line);
        if (notation.find()) {
            String symbol = notation.group(1) != null ? notation.group(1) : notation.group(2);
            boolean moving = "○〇Ｏ×ＸX".contains(symbol);
            strokes.add(new Stroke("○〇Ｏ/／丶".contains(symbol), moving));
        }
        return strokes;
    }
}
