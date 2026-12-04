package cn.liuyao.pocket;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public final class CoreTests {
    private CoreTests() {}

    public static void main(String[] args) throws Exception {
        CalendarEngine calendar = new CalendarEngine(Files.newBufferedReader(Path.of(args[0])), Files.newBufferedReader(Path.of(args[1])));
        Knowledge knowledge = new Knowledge();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(Path.of(args[2])), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String path = entry.getName();
                knowledge.put(Knowledge.parse(path, path.substring(path.lastIndexOf('/') + 1),
                        new String(zip.readAllBytes(), StandardCharsets.UTF_8), false));
            }
        }
        check(knowledge.all().size() >= 1400 && knowledge.all().stream().allMatch(note -> note.id().equals("README.md")
                || note.id().startsWith("典籍/") || note.id().startsWith("专题/")), "only the AI library documents are packaged");
        for (String source : new String[]{OfflineReading.COINS, OfflineReading.PALACES, OfflineReading.NAJIA,
                OfflineReading.BRANCHES, OfflineReading.SPIRITS}) check(knowledge.get(source) != null, source);
        testCalendar(calendar);
        testCasts(calendar, knowledge);
        testExpandedTopics(calendar, knowledge);
        testImportedNotes(calendar, knowledge);
        testFolderImportPaths();
        testLibraryTree(knowledge);
        testJingEntries(calendar, knowledge);
        testMarkdownReader(knowledge);
        testCaseLookup(knowledge);
        try (var figures = Files.newBufferedReader(Path.of(args[3]))) {
            DiagramCatalog catalog = DiagramCatalog.load(figures);
            testDiagrams(knowledge, catalog);
            testPageContinuations(knowledge, catalog);
            testHexagramSymbolsAndLocations(calendar, knowledge, catalog);
            testAiMatchedPassages(calendar, knowledge, catalog);
        }
        testShake();
        testApiContext(calendar, knowledge);
        testApiKeys();
        testInterpretation(calendar, knowledge);
        testOfflineEvidence(calendar, knowledge);
        testAiLookup(calendar, knowledge);
        testAiGuard(calendar, knowledge);
        testAiHistory();
        testSavedPrivacyAndRetention();
        testReadingCopy(calendar, knowledge);
        System.out.println("Core tests passed: 4,096 chart combinations, reference cases, calendar, shake, Markdown and API context.");
    }

    private static void testCalendar(CalendarEngine calendar) {
        check(Liuyao.STEMS.length == 10 && "甲".equals(Liuyao.STEMS[0]), "full stem names with no empty first label");
        check(Liuyao.BRANCHES.length == 12 && "子".equals(Liuyao.BRANCHES[0]), "full branch names with no empty first label");
        CalendarEngine.CastTime springFestival = calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false);
        CalendarEngine.Pillars newYear = springFestival.pillars();
        check(newYear.year() == 40 && newYear.day() == 40 && newYear.monthBranch() == 2, "2024-02-10 甲辰年 丙寅月 甲辰日");
        check(newYear.isVoid(2) && newYear.isVoid(3) && !newYear.isVoid(1), "甲辰旬寅卯空");
        check(springFestival.lunar().label().equals("甲辰年正月初一"), "2024 Lunar New Year");
        LocalDateTime late = LocalDateTime.parse("2024-02-10T23:15");
        check(calendar.resolve(late, false).pillars().day() == 40, "midnight day boundary");
        CalendarEngine.CastTime zi = calendar.resolve(late, true);
        check(zi.pillars().day() == 41, "23:00 day boundary");
        check(zi.pillars().hourBranch() == 0, "child hour begins at 23:00");
        check(zi.lunar().equals(springFestival.lunar()), "civil lunar date does not shift with the day pillar");

        LocalDateTime hko = LocalDateTime.parse("2026-02-04T04:02");
        LocalDateTime probe = hko.minusMinutes(8);
        check(calendar.resolve(probe, false).pillars().monthBranch() == 1, "before 2026 立春: 丑月");
        while (calendar.resolve(probe, false).pillars().monthBranch() == 1 && probe.isBefore(hko.plusMinutes(8))) probe = probe.plusSeconds(1);
        CalendarEngine.CastTime atSpring = calendar.resolve(probe, false);
        check(atSpring.pillars().monthBranch() == 2 && atSpring.term().name().equals("立春"), "after 2026 立春: 寅月");
        check(Math.abs(ChronoUnit.SECONDS.between(hko, probe)) <= 120, "2026 立春 within two minutes of HKO almanac: " + probe);
        check(calendar.resolve(probe.minusSeconds(1), false).pillars().year() != atSpring.pillars().year(), "year changes exactly at 立春");
        check(atSpring.lunar().year() == 2025, "立春 may precede the Lunar New Year");

        CalendarEngine.CastTime autumn = calendar.resolve(LocalDateTime.parse("2026-11-29T16:13:28"), false);
        check(autumn.term().name().equals("小雪") && autumn.monthStart().name().equals("立冬")
                && autumn.pillars().monthBranch() == 11, "the current solar term and month boundary are distinct");
        check(autumn.lunar().label().equals("丙午年十月廿一"), "November 2026 lunar date");
        check(autumn.pillars().calendarMarks().contains("月破 巳  ·  日冲 丑"), "month and day clash branches");
        check(calendar.resolve(LocalDateTime.parse("2025-07-25T00:00"), false).lunar().label().equals("乙巳年闰六月初一"), "2025 leap month");
        check(calendar.resolve(LocalDateTime.parse("2033-12-22T12:00"), false).lunar().label().equals("癸丑年闰十一月初一"), "2033 leap month");

        CalendarEngine.CastTime first = calendar.resolve(LocalDateTime.parse("1901-01-01T00:00"), false);
        check(first.pillars().monthBranch() == 0 && first.term().name().equals("冬至"), "first supported year uses last December");
        check(calendar.resolve(LocalDateTime.parse("2100-12-31T23:59"), false).pillars().monthBranch() == 0, "last supported year");
    }

    private static void testCasts(CalendarEngine calendar, Knowledge knowledge) {
        CalendarEngine.CastTime time = calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false);
        OfflineReading.Topic[] baselineTopics = {OfflineReading.Topic.WEALTH, OfflineReading.Topic.RELATIONSHIP,
                OfflineReading.Topic.CAREER, OfflineReading.Topic.TRAVEL, OfflineReading.Topic.OTHER, OfflineReading.Topic.BIRTH_SEX};
        Set<String> names = new HashSet<>();
        Set<String> pairings = new HashSet<>();
        int[] values = new int[6];
        for (int key = 0; key < 4096; key++) {
            for (int i = 0; i < 6; i++) values[i] = 6 + ((key >> (i * 2)) & 3);
            Liuyao.Chart chart = new Liuyao.Chart(values, time);
            names.add(Liuyao.name(chart.original));
            pairings.add(chart.original + ":" + chart.changed);
            check(Math.abs(chart.placement.host() - chart.placement.guest()) == 3, "世应相隔三位");
            for (int i = 0; i < 6; i++) {
                check(Liuyao.yang(values[i]) == ((chart.original & (1 << i)) != 0), "read from bottom");
                check(Liuyao.moving(values[i]) == (((chart.original ^ chart.changed) & (1 << i)) != 0), "only moving line flips");
            }
            for (OfflineReading.Topic topic : baselineTopics) {
                OfflineReading.Report report = OfflineReading.read(chart, topic, "", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
                check(!report.findings().isEmpty(), "every chart can produce an offline report");
                for (OfflineReading.Finding finding : report.findings()) for (String source : finding.sources()) {
                    check(knowledge.get(source) != null, "missing source " + source);
                }
            }
        }
        check(names.size() == 64 && pairings.size() == 4096, "complete hexagram coverage");
        int[] qianValues = {7, 7, 7, 7, 7, 7};
        Liuyao.Chart qian = new Liuyao.Chart(qianValues, time);
        check(Liuyao.name(qian.original).equals("乾为天") && qian.placement.host() == 5 && qian.placement.guest() == 2, "乾宫本卦");
        check(qian.lines[0].description().equals("子孙 甲子水") && qian.lines[3].description().equals("官鬼 壬午火"), "乾宫纳甲六亲");
        check(qian.spirit(0).equals("青龙") && qian.spirit(5).equals("玄武"), "甲日初爻青龙");
        int[] gouValues = {6, 7, 7, 7, 7, 7};
        Liuyao.Chart gou = new Liuyao.Chart(gouValues, time);
        check(Liuyao.name(gou.original).equals("天风姤") && Liuyao.name(gou.changed).equals("乾为天")
                && gou.placement.host() == 0, "天风姤初爻变乾，乾宫一世");
        check(gou.summary().lines().filter(row -> row.contains("变卦同位")).count() == 6, "display all six lines of the changed hexagram");
        check(qian.summary().lines().noneMatch(row -> row.contains("变卦同位")), "display the original only for a static hexagram");
        Liuyao.Chart zhen = new Liuyao.Chart(new int[]{7, 8, 8, 7, 8, 8}, time);
        check(zhen.lines[0].stem() == 6 && zhen.lines[3].stem() == 6 && zhen.lines[3].branch() == 6, "震纳庚，外起午");
        check(Liuyao.valueForBacks(0) == 6 && Liuyao.valueForBacks(3) == 9, "coin convention from source");
        for (int i = 0; i < 100; i++) {
            Liuyao.Toss toss = Liuyao.toss();
            check(toss.value() == 6 + Integer.bitCount(toss.faceMask()), "displayed coins match recorded line");
        }
    }

    private static void testExpandedTopics(CalendarEngine calendar, Knowledge knowledge) {
        OfflineReading.Topic[] topics = OfflineReading.Topic.values();
        check(topics.length >= 50 && OfflineReading.Group.values().length == 11, "grouped topic catalog contains everyday and classical situations");
        check(OfflineReading.Topic.CAREER.matches("面试") && OfflineReading.Topic.REFUND.matches("退款")
                && OfflineReading.Topic.LOST_PET.matches("宠物 走失") && OfflineReading.Topic.ADMISSION.matches("考研"),
                "topic aliases support everyday wording and combined keywords");
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{9, 8, 7, 6, 7, 8},
                calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false));
        Set<String> keys = new HashSet<>();
        for (OfflineReading.Topic topic : topics) {
            check(keys.add(topic.key) && knowledge.get(topic.source) != null, "valid stable category and source for " + topic.label);
            OfflineReading.Report report = OfflineReading.read(chart, topic, "测试", OfflineReading.AUTO,
                    OfflineReading.Gender.UNSPECIFIED, knowledge);
            check(report.findings().get(0).sources().contains(topic.source), "topic uses its source during offline reading: " + topic.label);
        }
    }

    private static void testFolderImportPaths() {
        String origin = "fixture-provider/root";
        Knowledge knowledge = new Knowledge();
        Knowledge.Note front = Knowledge.parse("import/root.json", "索引.md", "# 目录\n\n[子卷](001_卷一/细目.markdown)", true,
                "个人书库/索引.md", origin);
        Knowledge.Note detail = Knowledge.parse("import/child.json", "细目.markdown", "---\nbook: 无关元数据\n---\n# 细目\n\n[目录](../索引.md)",
                true, "个人书库/001_卷一/细目.markdown", origin);
        Knowledge.Note outside = Knowledge.parse("import/outside.json", "细目.markdown", "# 另一处同名文件", true,
                "个人书库/001_卷一/细目.markdown", "another-provider/root");
        knowledge.put(front);
        knowledge.put(outside);
        knowledge.put(detail);
        check(knowledge.findLink(front, "001_卷一/细目.markdown").equals(detail)
                && knowledge.findLink(detail, "../索引.md").equals(front), "relative imports navigate within the source directory tree");
        LibraryTree tree = new LibraryTree(knowledge.all(), true);
        check(tree.folder("个人书库/001_卷一").name.equals("001_卷一")
                && tree.folder("个人书库/001_卷一").notes.contains(detail), "actual imported paths take precedence over metadata");
        Knowledge.Note old = Knowledge.parse("import/old.json", "旧笔记.md", "---\nbook: 旧分类\nimport-path: 假路径\n---\n# 旧笔记", true);
        check(old.importPath().isEmpty() && new LibraryTree(List.of(old), true).folder("旧分类").notes.contains(old),
                "existing file imports use their previous group and Markdown cannot spoof directory import metadata");
    }

    private static void testImportedNotes(CalendarEngine calendar, Knowledge knowledge) {
        LocalDateTime date = LocalDateTime.parse("2024-02-10T09:00");
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{7, 7, 7, 7, 7, 7}, calendar.resolve(date, false));
        Knowledge.Note reference = Knowledge.parse("import/reference", "文件.md", "# 项目回款笔记\n\n关注回款，详见 [[应收|账期]]。", true);
        Knowledge.Note rule = Knowledge.parse("import/rule", "规则.md", "\uFEFF---\r\ntitle: 回款取用\r\nliuyao-mode: use-god\r\n"
                + "category: wealth\r\nkeywords: [回款，尾款]\r\nuse-god: 父母\r\n---\r\n以合同文书为本次占问重点。", true);
        knowledge.put(reference);
        knowledge.put(rule);
        check(reference.plain().contains("账期") && !reference.plain().contains("[["), "Obsidian aliases");
        check(knowledge.search("项目回款", true, 3).get(0).equals(reference), "Markdown search");
        OfflineReading.Report report = OfflineReading.read(chart, OfflineReading.Topic.WEALTH, "项目回款", -1, OfflineReading.Gender.UNSPECIFIED, knowledge);
        check(report.findings().get(0).text().contains("父母") && report.findings().get(0).sources().contains(rule.id()), "offline imported rule");
        check(report.findings().stream().anyMatch(finding -> finding.sources().contains(reference.id())), "offline imported context");
        check(OfflineReading.read(chart, OfflineReading.Topic.WEALTH, "项目回款", 2, OfflineReading.Gender.UNSPECIFIED, knowledge).findings().get(0).text().contains("妻财"), "manual selection has precedence");
        check(OfflineReading.read(chart, OfflineReading.Topic.OTHER, "回款", -1, OfflineReading.Gender.UNSPECIFIED, knowledge).findings().get(0).label().equals("用神待定"), "unmatched category asks for target");
        knowledge.put(Knowledge.parse("import/conflict", "另一规则.md", "---\nliuyao-mode: use-god\ncategory: wealth\nkeywords: 回款\nuse-god: 兄弟\n---\n回款。", true));
        check(OfflineReading.read(chart, OfflineReading.Topic.WEALTH, "回款", -1, OfflineReading.Gender.UNSPECIFIED, knowledge).findings().get(0).label().equals("取用规则分歧"), "conflicting imports require review");
    }

    private static void testShake() {
        ShakeDetector detector = new ShakeDetector();
        int tosses = 0;
        for (int ms = 0; ms < 1500; ms += 20) {
            float force = (ms >= 100 && ms <= 440) || (ms >= 1020 && ms <= 1280) ? 14f : 0;
            if (detector.sample(ms * 1_000_000L, new float[]{force, 0, 0}, false)) tosses++;
        }
        check(tosses == 2, "count each shake burst once, with a rest between tosses");
        detector = new ShakeDetector();
        check(!detector.sample(0, new float[]{0, 0, 9.81f}, true), "no toss at normal gravity");
        check(!detector.sample(20_000_000L, new float[]{0, 0, 28}, true), "one spike does not trigger");
        check(detector.sample(40_000_000L, new float[]{0, 0, -9}, true), "strong alternate accelerometer event counts one toss");

        detector = new ShakeDetector();
        float[] shaking = {14, 0, 0};
        float[] still = {0, 0, 0};
        check(!detector.sample(100_000_000L, shaking, false), "first peak before an extended vibration");
        check(detector.sample(120_000_000L, shaking, false), "second peak triggers the cast");
        detector.suppressUntil(980_000_000L);
        for (int ms = 140; ms <= 1200; ms += 20) {
            boolean motorNoise = (ms >= 580 && ms < 680) || (ms >= 940 && ms < 980);
            float[] force = motorNoise ? shaking : still;
            check(!detector.sample(ms * 1_000_000L, force, false), "motor and settling samples do not create a cast");
        }
        check(!detector.sample(1220_000_000L, shaking, false), "early new motion interrupts the required quiet period");
        for (int ms = 1240; ms <= 1500; ms += 20) detector.sample(ms * 1_000_000L, still, false);
        check(!detector.sample(1520_000_000L, shaking, false)
                && detector.sample(1540_000_000L, shaking, false), "the next shake works after the motor stops and the phone rests");
    }

    private static void testMarkdownReader(Knowledge knowledge) {
        Knowledge.Note note = Knowledge.parse("import/reader-test", "样式.md", """
                ---

                # 渲染测试

                **加粗**与*斜体*，~~删除线~~。&copy;

                > 一段引用

                1. 有序条目

                - [x] 已完成
                - [ ] 待完成

                | 爻 | 五行 |
                | --- | --- |
                | 初爻 | 水 |

                ```text
                [[代码中的双链]] <tag>
                ```

                ## 校对

                [[典籍/增删卜易/README.md|进入增删卜易]] · [跳到校对](#校对)

                [外链](https://example.com) · [不安全地址](javascript:alert%281%29)

                ![外部插图](https://example.com/chart.png)

                <script>document.write('unsafe')</script>
                """, true);
        String html = MarkdownPage.render(note, knowledge);
        check(html.contains("<hr />") && html.contains("<h1 id=\"渲染测试\">渲染测试</h1>"), "opening horizontal rule keeps its Markdown body");
        check(html.contains("<strong>加粗</strong>") && html.contains("<em>斜体</em>") && html.contains("<del>删除线</del>"), "inline formatting");
        check(html.contains("©"), "named entities use the packaged lookup table");
        check(html.contains("<blockquote>") && html.contains("<ol>") && html.contains("type=\"checkbox\""), "quote and lists");
        check(html.contains("<div class=\"table-scroll\"><table>") && html.contains("<th>五行</th>") && html.contains("<td>水</td>"), "render tables with horizontal scrolling");
        check(html.contains("<pre><code") && html.contains("[[代码中的双链]] &lt;tag&gt;"), "code content is preserved");
        check(html.contains("liuyao.invalid/note?id=") && html.contains(">进入增删卜易</a>") && html.contains("id=\"校对\""), "Obsidian links and heading anchors");
        check(html.contains("href=\"https://example.com\"") && html.contains(">图片 · 外部插图</a>") && !html.contains("<img"), "external references open on demand");
        check(!html.contains("<script>") && !html.contains("href=\"javascript:"), "active content is not rendered");

        Knowledge.Note toc = knowledge.get("典籍/增删卜易/README.md");
        check(knowledge.findLink(toc, "003_卷之一/README.md").id().equals("典籍/增删卜易/003_卷之一/README.md"), "resolve a built-in volume index");
        Knowledge.Note imported = Knowledge.parse("import/linked", "附录.md", "# 可链接的附录", true);
        knowledge.put(imported);
        check(knowledge.findLink(note, "附录.md").equals(imported), "link imported notes by their filenames");
        check(knowledge.findLink(toc, "003_卷之一/007_八宫章.md").id().equals(OfflineReading.PALACES), "resolve a relative Markdown path");
        String catalog = MarkdownPage.render(toc, knowledge);
        check(catalog.contains("liuyao.invalid/note?id=") && catalog.contains(">卷之一</a>"),
                "percent-encoded source links open the matching volume");
        String illustrated = MarkdownPage.render(knowledge.get(OfflineReading.BREAK), knowledge);
        check(illustrated.contains("<img src=\"" + MarkdownPage.PICTURE_URL) && illustrated.contains("0073_01.png")
                && illustrated.contains("卦例文字（供检索，排版以原图为准）") && !illustrated.contains("&lt;details&gt;"),
                "original diagrams and readable case transcriptions");
    }

    private static void testLibraryTree(Knowledge knowledge) {
        LibraryTree tree = new LibraryTree(knowledge.all(), false);
        LibraryTree.Folder root = tree.folder("");
        LibraryTree.Folder book = tree.folder("增删卜易");
        LibraryTree.Folder volume = tree.directories(book).get(0);
        check(root.notes.isEmpty() && tree.folder("总览与索引").total > 0, "the shelf does not flatten root and chapter notes");
        check(tree.folder("京氏易传").total == 67 && tree.directories(tree.folder("京氏易传")).size() == 8
                && tree.folder("专题").total > 0
                && tree.directories(book).size() == 4, "new library preserves the original book, volume and topic folders");
        check(volume.path.equals("增删卜易/003_卷之一") && volume.name.equals("卷之一")
                && volume.notes.get(0).id().equals("典籍/增删卜易/003_卷之一/README.md")
                && volume.notes.get(1).fileName().startsWith("004_"), "the volume index leads its ordered chapters");
        check(!knowledge.search("八宫", note -> tree.contains(volume, note), 10).isEmpty()
                && knowledge.search("八宫", note -> tree.contains(volume, note), 10).stream()
                        .allMatch(note -> note.id().startsWith("典籍/" + volume.path + "/")),
                "directory search limits results to descendants and their moved index");
        Knowledge.Note imported = Knowledge.parse("import/appendix", "附录.md",
                "---\nbook: 私人笔记\nvolume: 卷一\n---\n# 附录", true);
        LibraryTree personal = new LibraryTree(List.of(imported), true);
        check(personal.folder("私人笔记/卷一").notes.equals(List.of(imported)) && !tree.contains(root, imported),
                "imported notes with metadata have a separate hierarchy");
        for (Knowledge.Note note : knowledge.all()) {
            if (!note.imported()) check(!MarkdownPage.render(note, knowledge).isBlank(), "render note " + note.id());
        }
    }

    private static void testJingEntries(CalendarEngine calendar, Knowledge knowledge) {
        LibraryTree tree = new LibraryTree(knowledge.all(), false);
        String book = "典籍/京氏易传/";
        Knowledge.Note index = knowledge.get(book + "京氏易传（四库全书本）.md");
        Knowledge.Note lower = knowledge.get(book + "卷下.md");
        check(index != null && lower != null && knowledge.get(book + "提要.md") != null, "book overview and ancillary chapters");
        CalendarEngine.CastTime time = calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false);
        String opening = MarkdownPage.render(index, knowledge);
        int links = opening.split(java.util.regex.Pattern.quote(MarkdownPage.HOST + "/note"), -1).length - 1;
        check(links == 66, "render 64 hexagram and two ancillary index links, found " + links);
        check(MarkdownPage.render(lower, knowledge).contains(MarkdownPage.HOST), "lower volume table links to relocated hexagrams");
        for (int mask = 0; mask < 64; mask++) {
            int[] lines = new int[6];
            for (int i = 0; i < lines.length; i++) lines[i] = (mask & (1 << i)) != 0 ? 7 : 8;
            Liuyao.Chart chart = new Liuyao.Chart(lines, time);
            String name = Liuyao.name(mask);
            String path = chart.jingPath();
            String directory = path.substring("典籍/".length(), path.lastIndexOf('/'));
            Knowledge.Note entry = knowledge.get(path);
            check(entry != null && tree.folder(directory).notes.equals(List.of(entry)), "one matching book note for " + name);
            check(entry.body().startsWith("# " + name + "\n") && entry.body().matches("(?s).*\\n[\\u4DC0-\\u4DFF]\\n.*")
                    && !entry.body().contains("\n#### "), "dedicated section with a complete hexagram symbol for " + name);
            check(index.body().contains(path.substring(book.length())), "book index links to " + name);
        }
    }

    private static void testDiagrams(Knowledge knowledge, DiagramCatalog catalog) throws Exception {
        check(catalog.size() == 804, "source catalog covers all bound original diagrams");
        String chart = "典籍/增删卜易/卦象原图/";
        DiagramCatalog.Diagram pair = catalog.diagram(chart + "0073_01.png", knowledge.get(OfflineReading.BREAK), 0);
        check(pair.glyphs().size() == 2 && pair.glyphs().get(0).name().equals("本卦 · 兑为泽")
                && pair.glyphs().get(1).name().equals("变卦 · 天水讼"), "named hexagrams produce two six-line symbols");
        List<DiagramCatalog.Stroke> lines = pair.glyphs().get(0).strokes();
        check(lines.size() == 6 && !lines.get(0).yang() && lines.get(0).moving() && lines.get(5).yang()
                && lines.get(5).moving() && lines.stream().filter(DiagramCatalog.Stroke::moving).count() == 2,
                "moving lines for 兑之讼 stay in the correct top and bottom positions");
        DiagramCatalog.Diagram trigrams = catalog.diagram(chart + "0012_01.png", null, 0);
        check(trigrams.glyphs().size() == 4 && trigrams.glyphs().get(2).name().equals("震卦")
                && trigrams.glyphs().get(2).strokes().get(2).yang(), "three-line graphics preserve teaching examples");
        DiagramCatalog.Diagram top = catalog.diagram(chart + "0013_02.png", knowledge.get(OfflineReading.COINS), 0);
        DiagramCatalog.Diagram next = catalog.diagram(chart + "0013_02.png", knowledge.get(OfflineReading.COINS), 1);
        check(top.fragment() && next.fragment() && !top.glyphs().get(0).strokes().get(0).yang()
                && next.glyphs().get(0).strokes().get(0).moving(), "repeated image paths use their matching transcription");
        java.util.Set<String> checked = new java.util.HashSet<>();
        int complete = 0;
        int fragments = 0;
        var image = java.util.regex.Pattern.compile("!\\[卦象原图\\]\\(([^)]+)\\)");
        for (Knowledge.Note note : knowledge.all()) {
            var link = image.matcher(note.body());
            while (link.find()) {
                String path = Knowledge.relativePath(note, java.net.URLDecoder.decode(link.group(1), StandardCharsets.UTF_8));
                if (!checked.add(path)) continue;
                DiagramCatalog.Diagram result = catalog.diagram(path, note, 0);
                if (!result.fragment()) complete++;
                else if (!result.glyphs().isEmpty()) fragments++;
            }
        }
        check(checked.size() == catalog.size() && complete > 650, "diagram links and verified symbols cover the source library");
        System.out.println("Diagrams: " + complete + " complete symbol panels, " + fragments + " legible fragments, "
                + (checked.size() - complete - fragments) + " requiring source reference.");
    }

    private static void testPageContinuations(Knowledge knowledge, DiagramCatalog catalog) {
        Knowledge.Note yao = knowledge.get("典籍/卜筮正宗/058_卦爻呈象并飞伏神卦身定例.md");
        String upperPage = "典籍/卜筮正宗/卦象原图/0310_03.png";
        DiagramCatalog.Continuation lowerPage = catalog.continuations(yao).get(upperPage);
        check(lowerPage != null && lowerPage.path().endsWith("/0311_01.png"), "recognize both parts of 天山遁");
        DiagramCatalog.Diagram mountain = catalog.diagram(upperPage, yao, 0, lowerPage);
        check(!mountain.fragment() && mountain.glyphs().size() == 1 && mountain.glyphs().get(0).strokes().size() == 6,
                "the restored chart is one six-line symbol");
        check(!catalog.continuations(yao).containsKey("典籍/卜筮正宗/卦象原图/0312_03.png"),
                "a complete chart and the next chapter example are separate");
        Knowledge.Note travel = knowledge.get("典籍/卜筮正宗/132_十八问答附占验/142_第十问 进神喜忌.md");
        String mixedUpper = "典籍/卜筮正宗/卦象原图/0504_02.png";
        DiagramCatalog.Continuation mixedLower = catalog.continuations(travel).get(mixedUpper);
        check(mixedLower != null && mixedLower.path().endsWith("/0505_01.png"), "identify a confirmed continuation with different row captions");
        DiagramCatalog.Diagram full = catalog.diagram(mixedUpper, travel, 0, mixedLower);
        check(!full.fragment() && full.glyphs().size() == 2
                && full.glyphs().get(0).name().contains("火雷噬嗑") && full.glyphs().get(1).name().contains("水地比"),
                "the case heading supplies both hexagrams when the page images only carry partial rows");

        Knowledge.Note separate = new Knowledge.Note(yao.id(), yao.fileName(), yao.title(), yao.book(), yao.volume(),
                yao.body().replace(
                        "![卦象原图](%E5%8D%A6%E8%B1%A1%E5%8E%9F%E5%9B%BE/0311_01.png)",
                        "另占一事，仍得天山遁。\n\n![卦象原图](%E5%8D%A6%E8%B1%A1%E5%8E%9F%E5%9B%BE/0311_01.png)"),
                yao.metadata(), false);
        check(!separate.body().equals(yao.body()) && !catalog.continuations(separate).containsKey(upperPage),
                "matching hexagram names are not merged across a new case paragraph");

        int pairs = 0;
        int partial = 0;
        for (Knowledge.Note chapter : knowledge.all()) {
            for (var pair : catalog.continuations(chapter).entrySet()) {
                pairs++;
                if (catalog.diagram(pair.getKey(), chapter, 0, pair.getValue()).fragment()) partial++;
            }
        }
        check(pairs >= 110, "cross-page recovery covers the identified source material");
        System.out.println("Cross-page diagrams: " + pairs + " pairs combined, " + partial + " still partial after combining.");
    }

    private static void testHexagramSymbolsAndLocations(CalendarEngine calendar, Knowledge knowledge, DiagramCatalog catalog) {
        String kingWen = "䷀䷁䷂䷃䷄䷅䷆䷇䷈䷉䷊䷋䷌䷍䷎䷏䷐䷑䷒䷓䷔䷕䷖䷗䷘䷙䷚䷛䷜䷝䷞䷟"
                + "䷠䷡䷢䷣䷤䷥䷦䷧䷨䷩䷪䷫䷬䷭䷮䷯䷰䷱䷲䷳䷴䷵䷶䷷䷸䷹䷺䷻䷼䷽䷾䷿";
        for (int mask = 0; mask < 64; mask++) {
            char symbol = HexagramSymbols.hexagram(mask);
            check(symbol == kingWen.charAt(Liuyao.hexagramNumber(mask) - 1)
                    && HexagramSymbols.mask(symbol) == mask, "Unicode King Wen order and inverse");
        }
        int references = 0;
        int explainedFragments = 0;
        int remarksOnly = 0;
        for (Knowledge.Note note : knowledge.all()) {
            Map<Integer, DiagramCatalog.Panel> panels = catalog.panels(note);
            references += panels.size();
            for (DiagramCatalog.Panel panel : panels.values()) {
                if (panel.diagram() == null) { if (!panel.sources().isEmpty()) remarksOnly++; continue; }
                check(!panel.diagram().glyphs().isEmpty(), "no unexplained picture placeholder " + panel.sources());
                if (panel.diagram().fragment()) {
                    check(panel.sources().stream().allMatch(path -> path.endsWith("/0013_02.png") || path.endsWith("/0026_01.png")),
                            "remaining partial stroke displays are deliberate teaching examples");
                    explainedFragments++;
                }
                for (DiagramCatalog.Glyph glyph : panel.diagram().glyphs()) {
                    String rendered = HexagramSymbols.text(glyph, panel.diagram().fragment());
                    check(!rendered.isEmpty() && HexagramSymbols.isSymbol(rendered.charAt(0)), "all display panels contain actual Unicode text");
                }
            }
        }
        check(references == 809 && explainedFragments == 7 && remarksOnly == 1,
                "cover every original reference including deliberate monosymbols and a prose-only crop");
        int dui = hexagram("兑为泽");
        int song = hexagram("天水讼");
        Knowledge.Note chapter = knowledge.get(OfflineReading.BREAK);
        DiagramCatalog.Panel pair = catalog.panels(chapter).values().stream().filter(p -> !HexagramLocations.figureRole(p.diagram(), dui).isEmpty())
                .findFirst().orElseThrow();
        check(HexagramSymbols.text(pair.diagram().glyphs().get(0), false).equals("䷹")
                && HexagramSymbols.text(pair.diagram().glyphs().get(1), false).equals("䷅")
                && HexagramSymbols.moving(pair.diagram().glyphs().get(0)).equals("动爻 初爻、上爻"), "Unicode symbols and moving lines for 兑之讼");
        String anchor = MarkdownPage.render(chapter, knowledge, pair.line(), MarkdownPage.HEXAGRAM_HEADING);
        check(anchor.contains("<h3 id=\"对应卦象位置\">对应卦象位置</h3>") && anchor.contains("amp;line=" + pair.line()),
                "diagram occurrence links to its rendered position");
        Knowledge visible = knowledge.snapshot();
        visible.diagramSearch(catalog);
        check(visible.search("䷅", note -> note.id().equals(chapter.id()), 1).equals(List.of(chapter)),
                "literal glyph searches find converted pictures");
        check(visible.search("讼", note -> note.id().equals(chapter.id()), 1).equals(List.of(chapter)),
                "short hexagram name searches find converted pictures");
        List<HexagramLocations.Entry> original = HexagramLocations.find(visible, catalog, dui);
        List<HexagramLocations.Entry> changed = HexagramLocations.find(visible, catalog, song);
        check(original.get(0).note().book().equals("京氏易传") && changed.get(0).note().id().endsWith("天水讼/天水讼.md"),
                "both cast hexagrams start with their dedicated chapters");
        check(original.stream().anyMatch(entry -> entry.note().equals(chapter) && entry.line() == pair.line()
                && entry.context().startsWith("卦图本卦"))
                && changed.stream().anyMatch(entry -> entry.note().equals(chapter) && entry.line() == pair.line()
                && entry.context().startsWith("卦图变卦")), "a precise location is indexed for each role in the same illustrated example");
        Liuyao.Chart cast = new Liuyao.Chart(new int[]{9, 7, 8, 7, 7, 6},
                calendar.resolve(LocalDateTime.parse("2026-12-02T16:09:11"), false));
        CaseLookup cases = new CaseLookup(visible);
        CaseLookup.Entry excerpt = cases.find(dui).stream().filter(item -> item.noteId().equals(chapter.id()) && item.exact(song))
                .findFirst().orElseThrow();
        for (int mask : new int[]{dui, song}) {
            List<KnowledgeMatches.Match> matches = KnowledgeMatches.find(visible, catalog, cases, cast, mask);
            check(matches.get(0).note().book().equals("京氏易传"), "unified lookup keeps the matching Jing section first");
            KnowledgeMatches.Match same = matches.stream().filter(item -> item.note().equals(chapter)
                    && item.line() == excerpt.line()).findFirst().orElseThrow();
            check(same.priority() == 1 && same.context().startsWith("完整同卦")
                    && same.marker().equals(MarkdownPage.CASE_HEADING), "same base and change are identified from either tab");
            check(matches.stream().noneMatch(item -> item.note().equals(chapter) && item.line() == pair.line()),
                    "the same published case and its diagram appear as one result");
            check(MarkdownPage.render(same.note(), visible, same.line(), same.marker()).contains("id=\"所查卦例\""), "merged case still opens its original passage");
        }
        Knowledge.Note imported = Knowledge.parse("import/glyph-test", "私摘.md", "# 记事\n\n## ䷅ 此处有讼\n\n查验。", true);
        visible.put(imported);
        HexagramLocations.Entry userEntry = HexagramLocations.find(visible, catalog, song).stream()
                .filter(entry -> entry.note().equals(imported)).findFirst().orElseThrow();
        check(userEntry.line() == 2 && MarkdownPage.render(imported, visible, 2, MarkdownPage.HEXAGRAM_HEADING).contains("id=\"对应卦象位置\""),
                "imported literal glyphs link directly to their Markdown headings");
    }

    private static void testCaseLookup(Knowledge knowledge) {
        CaseLookup index = new CaseLookup(knowledge);
        int starting = hexagram("兑为泽");
        int changed = hexagram("天水讼");
        List<CaseLookup.Entry> matches = index.find(starting);
        CaseLookup.Entry source = matches.stream().filter(entry -> entry.exact(changed)
                && entry.noteId().equals(OfflineReading.BREAK)).findFirst().orElseThrow();
        check(matches.stream().filter(entry -> entry.line() == source.line() && entry.noteId().equals(source.noteId())).count() == 1,
                "case prose and caption produce one result");
        String excerpt = MarkdownPage.render(knowledge.get(source.noteId()), knowledge, source.line());
        int marker = excerpt.indexOf("id=\"" + MarkdownPage.CASE_HEADING + "\"");
        check(marker >= 0 && excerpt.substring(marker).startsWith("id=\"所查卦例\">所查卦例</h3>\n<p>如：亥月"),
                "the reader marker is placed at the source case, before its chart, rather than the chapter start");
        check(matches.stream().anyMatch(entry -> !entry.exact(changed)), "different developments remain separate from exact matches");
        check(index.find(hexagram("水天需")).stream().anyMatch(entry -> entry.noteId().contains("134_第二问")
                && entry.exact(hexagram("乾为天"))), "traditional short names work in case prose without chart headers");

        Knowledge sample = new Knowledge();
        sample.put(Knowledge.parse("典籍/测试书/卦例.md", "卦例.md", """
                # 卦例

                卯月庚辰日占事，得乾（静卦）。

                寅月庚申日占事，得乾。静卦的规则另见下文。

                ```text
                卯月庚辰日占事，得乾之坤。
                ```
                """, false));
        int qian = hexagram("乾为天");
        List<CaseLookup.Entry> still = new CaseLookup(sample).find(qian);
        check(still.size() == 2 && still.get(0).exact(qian) && !still.get(1).exact(qian),
                "only an explicitly static case is exact and transcribed code does not add duplicates");
    }

    private static int hexagram(String name) {
        for (int mask = 0; mask < 64; mask++) if (Liuyao.name(mask).equals(name)) return mask;
        throw new AssertionError("Unknown hexagram " + name);
    }

    private static void testApiContext(CalendarEngine calendar, Knowledge knowledge) {
        check(ApiClient.endpoint("https://example.com").toString().equals("https://example.com/v1/chat/completions"), "API root");
        check(ApiClient.endpoint("https://example.com/models/v1/").toString().equals("https://example.com/models/v1/chat/completions"), "API base path");
        check(ApiClient.endpoint("https://example.com/v1/chat/completions").toString().equals("https://example.com/v1/chat/completions"), "API full path");
        String[] presetEndpoints = {
                "https://api.deepseek.com/chat/completions",
                "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
                "https://api.moonshot.cn/v1/chat/completions",
                "https://open.bigmodel.cn/api/paas/v4/chat/completions",
                "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
                "https://api.siliconflow.cn/v1/chat/completions",
                "https://api.openai.com/v1/chat/completions"
        };
        for (int i = 0; i < presetEndpoints.length; i++) {
            ApiProvider provider = ApiProvider.values()[i];
            check(ApiClient.endpoint(provider.address).toString().equals(presetEndpoints[i]), "provider Chat Completions URL");
            check(ApiProvider.fromAddress(presetEndpoints[i]) == provider, "recognize saved provider on upgrade");
            check(ApiProvider.sameAddress(provider.address, presetEndpoints[i]), "keep saved key when only URL notation differs");
        }
        check(ApiProvider.fromAddress("https://api.deepseek.com/v1/chat/completions") == ApiProvider.DEEPSEEK, "recognize legacy DeepSeek address");
        check(ApiProvider.fromAddress("https://workspace.cn-beijing.maas.aliyuncs.com/compatible-mode/v1") == ApiProvider.CUSTOM, "workspace endpoint stays custom");
        check(!ApiProvider.sameAddress(ApiProvider.ALIBABA.address, ApiProvider.MOONSHOT.address), "different provider requires a separate key");
        String badModel = ApiClient.errorDetails(400, "unknown-model", "invalid_model", "Model is unavailable. synthetic-demo", "synthetic-demo");
        check(badModel.contains("HTTP 400") && badModel.contains("unknown-model") && badModel.contains("invalid_model")
                && badModel.contains("Model is unavailable") && !badModel.contains("synthetic-demo"), "show useful provider detail with key redaction");
        check(ApiClient.errorDetails(400, "model", "", "", "").contains("模型 ID"), "fallback for a bare HTTP 400");
        try {
            ApiClient.endpoint("http://example.com");
            throw new AssertionError("reject cleartext API URL");
        } catch (IllegalArgumentException expected) {
            // No credentials are sent over HTTP.
        }
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{6, 7, 7, 7, 7, 7},
                calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false));
        String question = "本次求职如何？";
        String payload = ApiClient.userContext(question, OfflineReading.Topic.CAREER, chart, -1, OfflineReading.Gender.MALE);
        check(payload.contains(question) && payload.contains("天风姤") && payload.contains("乾为天"), "API uses computed chart");
        check(payload.contains(chart.description()) && payload.contains(chart.verificationLine()), "send automatic narrative and verification line");
        check(payload.contains("占问者性别：男"), "API receives the selected gender");
        check(payload.contains("2024-02-10 09:00:00（北京时间 UTC+8）") && payload.contains("甲辰年正月初一")
                && payload.contains("月建交节 寅月起于立春") && payload.contains("日界 00:00"), "API uses complete cast time");
        check(!payload.contains("离线报告") && !payload.contains("离线解读"), "AI receives the chart without an offline interpretation");
    }

    private static void testApiKeys() {
        ApiKeyRing ring = new ApiKeyRing(java.util.Collections.emptyList());
        String endpoint = ApiClient.endpoint(ApiProvider.DEEPSEEK.address).toString();
        String otherEndpoint = ApiClient.endpoint(ApiProvider.ALIBABA.address).toString();
        ApiKeyRing.Entry first = ring.add(endpoint, "日常", "ciphertext-fixture-one");
        ApiKeyRing.Entry second = ring.add(endpoint, "日常", "ciphertext-fixture-two");
        ApiKeyRing.Entry other = ring.add(otherEndpoint, "", "ciphertext-fixture-three");
        check(!first.id().equals(second.id()) && !first.name().equals(second.name()), "distinguish keys with duplicate names");
        check(ring.active(endpoint).id().equals(second.id()), "new key is selected for its endpoint");
        check(ring.activate(first.id()), "older key can be selected");
        check(ring.active(endpoint).id().equals(first.id()), "select the intended key only");
        check(ring.active(otherEndpoint).id().equals(other.id()), "selecting does not change another service");
        check(ring.remove(second.id()) && ring.find(second.id()) == null && ring.active(endpoint).id().equals(first.id()),
                "delete only the chosen inactive key");
        ApiKeyRing.Entry spare = ring.add(endpoint, "备用", "ciphertext-fixture-four");
        check(ring.remove(spare.id()) && ring.find(first.id()) != null && ring.active(endpoint) == null,
                "deleting the active key leaves remaining choices and does not switch automatically");
        check(ring.active(otherEndpoint).id().equals(other.id()) && ring.entries().size() == 2, "other addresses remain intact");
    }

    private static void testInterpretation(CalendarEngine calendar, Knowledge knowledge) {
        CalendarEngine.CastTime date = calendar.resolve(LocalDateTime.parse("2026-11-29T16:13:28"), false);
        Liuyao.Chart clear = new Liuyao.Chart(new int[]{7, 7, 7, 7, 7, 7}, date);
        OfflineReading.Report woman = OfflineReading.read(clear, OfflineReading.Topic.RELATIONSHIP, "这段感情", -1, OfflineReading.Gender.FEMALE, knowledge);
        OfflineReading.Report man = OfflineReading.read(clear, OfflineReading.Topic.RELATIONSHIP, "这段感情", -1, OfflineReading.Gender.MALE, knowledge);
        check(woman.findings().get(0).text().contains("官鬼") && man.findings().get(0).text().contains("妻财"), "gender informs default relationship use god");
        check(OfflineReading.read(clear, OfflineReading.Topic.RELATIONSHIP, "这段感情", OfflineReading.OTHER_PERSON,
                OfflineReading.Gender.MALE, knowledge).findings().get(0).text().contains("应爻"), "manual relationship selection still wins");
        OfflineReading.Report career = OfflineReading.read(clear, OfflineReading.Topic.CAREER, "面试是否顺利", -1,
                OfflineReading.Gender.UNSPECIFIED, knowledge);
        check(career.summary().contains("四爻官鬼") && career.summary().contains("岗位"), "locate the career matter on the chart");
        OfflineReading.Report birth = OfflineReading.read(clear, OfflineReading.Topic.BIRTH_SEX, "占男女", -1,
                OfflineReading.Gender.UNSPECIFIED, knowledge);
        check(birth.summary().contains("盘面偏男象") && birth.summary().contains("无法据此确定实际胎儿性别"), "matching traditional signs and explicit limit");
        Liuyao.Chart single = new Liuyao.Chart(new int[]{9, 7, 7, 7, 7, 7}, date);
        check(OfflineReading.read(single, OfflineReading.Topic.BIRTH_SEX, "占男女", -1, OfflineReading.Gender.UNSPECIFIED,
                knowledge).summary().contains("一爻发动，取该爻。初爻为阳动变阴"), "the new source gives a single moving line precedence");
        Liuyao.Chart pair = new Liuyao.Chart(new int[]{9, 7, 6, 7, 7, 7}, date);
        check(OfflineReading.read(pair, OfflineReading.Topic.BIRTH_SEX, "占男女", -1, OfflineReading.Gender.UNSPECIFIED,
                knowledge).summary().contains("取较高的动爻。三爻为阴动变阳"), "two moving lines use the upper one");
        Liuyao.Chart many = new Liuyao.Chart(new int[]{9, 9, 9, 9, 7, 7}, date);
        check(OfflineReading.read(many, OfflineReading.Topic.BIRTH_SEX, "占男女", -1, OfflineReading.Gender.UNSPECIFIED,
                knowledge).summary().contains("盘面象意未定"), "many moving lines leave the symbol undecided");
    }

    private static void testOfflineEvidence(CalendarEngine calendar, Knowledge original) {
        Knowledge knowledge = original.snapshot();
        int[] still = {7, 7, 7, 7, 7, 7};
        CalendarEngine.CastTime winter = calendar.resolve(LocalDateTime.parse("2026-12-02T16:09:11"), false);
        CalendarEngine.CastTime spring = calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false);
        CalendarEngine.CastTime autumn = calendar.resolve(LocalDateTime.parse("2024-08-12T09:00"), false);
        OfflineReading.Report stronger = OfflineReading.read(new Liuyao.Chart(still, spring), OfflineReading.Topic.WEALTH,
                "本次进账", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Report broken = OfflineReading.read(new Liuyao.Chart(still, autumn), OfflineReading.Topic.WEALTH,
                "本次进账", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
        check(!stronger.summary().equals(broken.summary()) && stronger.summary().contains("二爻妻财")
                && !stronger.summary().contains("月破") && broken.summary().contains("眼下受月破"), "same hexagram and use god change with the month");
        OfflineReading.Finding seasonal = findings(broken, "日月怎样作用于用神");
        check(seasonal.evidence().stream().anyMatch(e -> e.noteId().equals(OfflineReading.SHENG_WANG)
                && e.quote().contains("金旺生水")), "the cited season matches the actual month");
        CalendarEngine.CastTime springClash = withDayBranch(calendar, "2024-02-10T09:00", 8);
        CalendarEngine.CastTime summerClash = withDayBranch(calendar, "2024-05-07T09:00", 8);
        OfflineReading.Report dark = OfflineReading.read(new Liuyao.Chart(still, springClash), OfflineReading.Topic.WEALTH,
                "本次进账", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Report weak = OfflineReading.read(new Liuyao.Chart(still, summerClash), OfflineReading.Topic.WEALTH,
                "本次进账", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
        check(findings(dark, "日冲引动").evidence().stream().anyMatch(e -> e.noteId().equals(OfflineReading.DAY))
                && findings(dark, "本卦怎样展开").text().contains("本卦仍是静卦")
                && findings(weak, "日冲加重弱势").text().contains("日破"), "same static wealth line and day clash differ with seasonal strength");
        OfflineReading.Finding breakReading = findings(broken, "月破能否缓解");
        check(breakReading.text().contains("被申月冲破") && breakReading.evidence().stream().anyMatch(e -> e.noteId().equals(OfflineReading.BREAK)),
                "applies monthly break to an identified branch with evidence");
        for (OfflineReading.Evidence evidence : breakReading.evidence()) {
            Knowledge.Note note = knowledge.get(evidence.noteId());
            int line = evidence.line(note);
            String html = MarkdownPage.render(note, knowledge, line, MarkdownPage.EVIDENCE_HEADING);
            check(line >= 0 && html.contains("<h3 id=\"本次所引规则\">本次所引规则</h3>") && html.contains(evidence.quote()),
                    "citation opens the exact quoted paragraph");
        }
        Liuyao.Chart moving = new Liuyao.Chart(new int[]{9, 7, 8, 7, 7, 6}, winter);
        Liuyao.Chart quiet = new Liuyao.Chart(new int[]{7, 7, 8, 7, 7, 8}, winter);
        OfflineReading.Report career = OfflineReading.read(moving, OfflineReading.Topic.CAREER, "这次面试", OfflineReading.AUTO,
                OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Finding turn = findings(career, "发动以后怎样变化");
        check(turn.text().contains("初爻官鬼 丁巳火") && turn.text().contains("戊寅木") && turn.text().contains("回头生")
                && turn.evidence().stream().anyMatch(e -> e.noteId().equals(OfflineReading.MOTION)), "actual transformation feeds its own original line");
        check(career.summary().contains("月破") && career.summary().contains("回头生") && career.summary().contains("填实"),
                "recognize simultaneous transformation support and a monthly obstacle");
        OfflineReading.Report house = OfflineReading.read(new Liuyao.Chart(new int[]{8, 7, 7, 7, 7, 7}, winter),
                OfflineReading.Topic.WEALTH, "", OfflineReading.AUTO, OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Finding concealed = findings(house, "所问藏在哪里");
        check(concealed.text().contains("二爻妻财 甲寅木") && concealed.text().contains("飞神生扶")
                && concealed.evidence().stream().anyMatch(e -> e.quote().contains("伏神得飞神生")), "apply flying-to-hidden relationship to the real pair");

        Knowledge.Note imported = Knowledge.parse("import/offline-evidence", "面试补充.md", """
                ---
                title: 面试后续
                liuyao-mode: chart-rule
                category: career
                keywords: [面试]
                use-god: 官鬼
                rule-when: [用神发动, 回头生]
                rule-effect: 提示
                rule-reading: 面试已经有后续反馈的象，具体等对方确认。
                rule-quote: 回头生需要结合月令和本位的旺衰。
                ---

                # 面试后续

                回头生需要结合月令和本位的旺衰。
                """, true);
        knowledge.put(imported);
        OfflineReading.Report matched = OfflineReading.read(moving, OfflineReading.Topic.CAREER, "这次面试", OfflineReading.AUTO,
                OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Report notMatched = OfflineReading.read(quiet, OfflineReading.Topic.CAREER, "这次面试", OfflineReading.AUTO,
                OfflineReading.Gender.UNSPECIFIED, knowledge);
        OfflineReading.Finding application = findings(matched, "导入规则命中 · 提示");
        check(application.text().contains("初爻官鬼") && application.text().contains("后续反馈")
                && application.evidence().size() == 1 && application.evidence().get(0).noteId().equals(imported.id()),
                "imported condition changes the reported reasoning, with a source passage");
        check(notMatched.findings().stream().noneMatch(f -> f.label().startsWith("导入规则命中"))
                && notMatched.findings().stream().noneMatch(f -> f.label().equals("发动以后怎样变化")),
                "keyword matching alone does not execute the rule");
    }

    private static OfflineReading.Finding findings(OfflineReading.Report report, String title) {
        return report.findings().stream().filter(it -> it.label().equals(title)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing finding " + title + " in " + report.summary()));
    }

    private static CalendarEngine.CastTime withDayBranch(CalendarEngine calendar, String start, int branch) {
        LocalDateTime first = LocalDateTime.parse(start);
        for (int i = 0; i < 12; i++) {
            CalendarEngine.CastTime day = calendar.resolve(first.plusDays(i), false);
            if (day.pillars().dayBranch() == branch) return day;
        }
        throw new AssertionError("Missing calendar test day");
    }

    private static void testAiMatchedPassages(CalendarEngine calendar, Knowledge knowledge, DiagramCatalog diagrams) throws Exception {
        Knowledge shelf = knowledge.snapshot();
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{9, 7, 8, 7, 7, 6},
                calendar.resolve(LocalDateTime.parse("2026-12-02T16:09:11"), false));
        Knowledge.Note notes = Knowledge.parse("import/source-test", "实测文献.md",
                "# 实测文献\n\n## 兑卦\n\n本卦试验正文。\n\n### 条件\n\n子节试验条件。\n\n"
                        + "## 独立笔记\n\n独立章节不应外发。\n\n## 断法\n\n䷅ 改卦首句。\n\n"
                        + "古传原文。".repeat(3000) + "\n\n改卦试验尾句。", true);
        shelf.put(notes);
        AiKnowledge material = new AiKnowledge(shelf, diagrams, chart);
        List<AiKnowledge.Passage> passages = material.passages();
        check(passages.stream().anyMatch(p -> p.source().contains("京氏易传") && p.text().contains("䷹"))
                        && passages.stream().anyMatch(p -> p.source().contains("京氏易传") && p.text().contains("䷅")),
                "both Jing hexagram chapters are fetched in full");
        check(passages.stream().filter(p -> p.source().contains("月破章") && p.text().contains("如：亥月 己丑日"))
                        .count() == 1 && passages.stream().anyMatch(p -> p.source().contains("月破章")
                        && p.text().contains("䷹ 本卦") && p.text().contains("䷅ 变卦")),
                "same cast passages are combined and include the original diagrams as symbols");
        check(passages.stream().anyMatch(p -> p.text().contains("本卦试验正文") && p.text().contains("子节试验条件"))
                        && passages.stream().anyMatch(p -> p.text().contains("改卦首句") && p.text().contains("改卦试验尾句"))
                        && passages.stream().noneMatch(p -> p.text().contains("独立章节不应外发")),
                "keep all matched imported content including nested sections and the ends of long passages");
        int[] totals = {0, 0};
        StringBuilder sent = new StringBuilder();
        String context = ApiClient.userContext("示例占问", OfflineReading.Topic.OTHER, chart, -1, OfflineReading.Gender.UNSPECIFIED);
        ApiClient.Result result = ApiClient.complete("fixture-model", "", context, material, chart, request -> {
            String payload = request.getJSONArray("messages").getJSONObject(1).getString("content");
            if (totals[0]++ == 0) {
                check(payload.contains("改卦试验尾句") && payload.contains("本卦试验正文") && !payload.contains("独立章节不应外发"),
                        "the first request carries all original relevant sections automatically");
                throw new ApiClient.HttpFailure(413, "request too large");
            }
            if (!request.has("tools")) {
                totals[1]++;
                sent.append(payload);
                return new JSONObject().put("content", "分批阅读结果 [S1]");
            }
            check(payload.contains("分批阅读记录") && payload.contains("分批阅读结果 [S1]"), "synthesize the readings of all batches");
            return new JSONObject().put("content", chart.verificationLine() + "\n## 结论\n值得核对。");
        });
        check(totals[1] > 1 && sent.toString().contains("改卦试验尾句") && sent.toString().contains("本卦试验正文")
                        && !sent.toString().contains("独立章节不应外发") && result.sources().contains(notes.id()),
                "context rejection sends every passage in batches and preserves citations");
    }

    private static void testAiLookup(CalendarEngine calendar, Knowledge knowledge) throws Exception {
        Knowledge.Note note = Knowledge.parse("import/mock-ai-test", "木镜验收.md", "# 木镜验收\n\n木镜验收专用笔记。这里是章段原文。", true);
        knowledge.put(note);
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{6, 7, 7, 7, 7, 7},
                calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false));
        AiKnowledge supplied = new AiKnowledge(knowledge, new DiagramCatalog(), chart);
        int[] exchangeCount = {0};
        ApiClient.Result result = ApiClient.complete("fixture-model", "使用这条自定义提示词", "原始占问和盘面", supplied, chart, request -> {
            JSONArray messages = request.getJSONArray("messages");
            String system = messages.getJSONObject(0).getString("content");
            check(system.contains("使用这条自定义提示词") && system.contains(chart.verificationLine()), "custom prompt retains mandatory chart instructions");
            check(request.getJSONArray("tools").length() == 2, "model receives search and read tools");
            int turn = exchangeCount[0]++;
            if (turn == 0) return toolCall("one", "search_knowledge", new JSONObject().put("query", "木镜验收"));
            if (turn == 1) {
                JSONObject output = messages.getJSONObject(messages.length() - 1);
                check(output.getString("tool_call_id").equals("one") && output.getString("content").matches("(?s).*\\[S\\d+] 木镜验收.*"), "tool result retrieves imported Markdown with reference");
                String sources = output.getString("content");
                int label = sources.indexOf("] 木镜验收");
                String reference = sources.substring(sources.lastIndexOf('[', label) + 1, label);
                return toolCall("two", "read_knowledge", new JSONObject().put("reference", reference).put("query", "木镜验收"));
            }
            check(messages.getJSONObject(messages.length() - 1).getString("content").contains("这里是章段原文"), "model receives the selected chapter fragment");
            return new JSONObject().put("content", "```markdown\n" + chart.verificationLine() + "\n## 结论\n\n**有条件** [S1]\n```");
        });
        check(exchangeCount[0] == 3 && result.sources().contains(note.id()), "searched sources are retained with the result");
        String html = MarkdownPage.renderReport(result.markdown(), knowledge);
        check(html.contains("<h2 id=\"结论\">结论</h2>") && html.contains("<strong>有条件</strong>"), "fenced AI Markdown renders as a report");
        int[] fallbackCount = {0};
        ApiClient.complete("fixture-model", "", "备选上下文", new AiKnowledge(knowledge, new DiagramCatalog(), chart), chart, request -> {
            if (fallbackCount[0]++ == 0) throw new ApiClient.HttpFailure(400, "This model does not support tools");
            check(!request.has("tools"), "structured tool incompatibility falls back without tools");
            return new JSONObject().put("content", chart.verificationLine() + "\n## 备选解读");
        });
        check(fallbackCount[0] == 2, "tool fallback is bounded");
    }

    private static void testAiGuard(CalendarEngine calendar, Knowledge knowledge) throws Exception {
        CalendarEngine.CastTime time = calendar.resolve(LocalDateTime.parse("2024-02-10T09:00"), false);
        Liuyao.Chart chart = new Liuyao.Chart(new int[]{9, 7, 8, 7, 7, 6}, time);
        String correct = chart.verificationLine() + "\n## 盘面\n" + chart.description();
        check(ChartGuard.verify(correct, chart).contains("动爻为初爻、上爻"), "faithful text is accepted");
        check(chart.description().contains("本卦为兑为泽") && chart.description().contains("变卦为天水讼"), "description uses the actual pair");
        for (String wrong : List.of("本卦为坤为地。", "本卦为讼卦。", "变卦为兑为泽。", "动爻为初爻、三爻。",
                "动爻为初爻。", "六爻均静。", "初爻为少阳。", "初爻爻值：8。", "初爻持世。")) {
            try {
                ChartGuard.verify(chart.verificationLine() + "\n" + wrong, chart);
                throw new AssertionError("accepted an inconsistent chart: " + wrong);
            } catch (java.io.IOException expected) {
                check(expected.getMessage().contains("卦象核对"), "report the verification failure");
            }
        }
        Liuyao.Chart still = new Liuyao.Chart(new int[]{7, 7, 7, 7, 7, 7}, time);
        check(ChartGuard.verify(still.verificationLine() + "\n本卦为静卦。动爻为无。\n" + still.description(), still)
                .contains("无变卦"), "valid static chart");
        int[] exchanges = {0};
        ApiClient.Result corrected = ApiClient.complete("fixture-model", "", "原盘描述", new AiKnowledge(knowledge, new DiagramCatalog(), chart), chart, request -> {
            if (exchanges[0]++ == 0) return new JSONObject().put("content", "本卦为坤为地。");
            JSONArray messages = request.getJSONArray("messages");
            check(!request.has("tools") && messages.getJSONObject(1).getString("content").contains("原盘描述"), "retry carries existing chart context");
            return new JSONObject().put("content", correct);
        });
        check(exchanges[0] == 2 && corrected.markdown().startsWith("## 盘面"), "invalid reply gets one correction, with only Markdown persisted");
        exchanges[0] = 0;
        try {
            ApiClient.complete("fixture-model", "", "原盘描述", new AiKnowledge(knowledge, new DiagramCatalog(), chart), chart, request -> {
                exchanges[0]++;
                return new JSONObject().put("content", chart.verificationLine() + "\n本卦为坤为地。");
            });
            throw new AssertionError("accepted a second wrong hexagram");
        } catch (java.io.IOException expected) {
            check(exchanges[0] == 2 && expected.getMessage().contains("卦象核对"), "contradictory reply is never returned for saving");
        }
    }

    private static void testAiHistory() throws Exception {
        LocalDateTime time = LocalDateTime.parse("2024-02-10T09:00");
        OfflineReading.Report report = new OfflineReading.Report("初读", List.of());
        List<AppStorage.AiReading> legacy = AppStorage.readAiHistory(new JSONObject().put("supplement", "旧报告")
                .put("supplementSources", new JSONArray(List.of("典籍/旧引用.md"))), List.of());
        check(legacy.size() == 1 && legacy.get(0).markdown().equals("旧报告")
                && legacy.get(0).sources().equals(List.of("典籍/旧引用.md")), "read previously saved AI report");
        AppStorage.Saved cast = new AppStorage.Saved("cast", "", OfflineReading.Topic.OTHER, OfflineReading.Gender.MALE,
                OfflineReading.AUTO, time, false, new int[]{7, 7, 7, 7, 7, 7}, report, legacy, "", false, 0);
        AppStorage.AiReading second = new AppStorage.AiReading("two", "## 解读二", List.of(), "fixture", time);
        AppStorage.AiReading third = new AppStorage.AiReading("three", "## 解读三", List.of(), "fixture", time);
        cast = cast.withAiReading(second).withAiReading(third);
        try {
            cast.withAiReading(third);
            throw new AssertionError("allowed a fourth reading");
        } catch (IllegalStateException expected) {
            check(cast.aiReadings().size() == 3, "keep all three saved readings");
        }
        JSONObject disk = new JSONObject().put("aiReadings", AppStorage.writeAiHistory(cast.aiReadings()));
        check(AppStorage.readAiHistory(disk, List.of()).equals(cast.aiReadings()), "persist and reload all reports");
        check(cast.withoutAiReading("two").aiReadings().equals(List.of(legacy.get(0), third))
                && cast.withRemark("笔记").aiReadings().size() == 3, "delete only one reading and preserve history when editing notes");
    }

    private static void testSavedPrivacyAndRetention() throws Exception {
        LocalDateTime castTime = LocalDateTime.parse("2026-12-02T15:00");
        OfflineReading.Report report = new OfflineReading.Report("初读", List.of());
        AppStorage.Saved active = new AppStorage.Saved("private", "待确认的私下占问", OfflineReading.Topic.OTHER,
                OfflineReading.Gender.UNSPECIFIED, OfflineReading.AUTO, castTime, false, new int[]{7, 7, 7, 7, 7, 7},
                report, List.of(new AppStorage.AiReading("one", "解读", List.of(), "fixture", castTime)), "原备注", false, 0);
        JSONObject legacy = AppStorage.writeSaved(active);
        legacy.remove("questionHidden");
        legacy.remove("trashedAt");
        AppStorage.Saved decoded = AppStorage.readSaved(legacy);
        check(!decoded.questionHidden() && decoded.trashedAt() == 0 && decoded.visibleQuestion().equals(active.question()),
                "older casts are visible and active by default");
        long moved = 1_800_000_000_000L;
        JSONObject hidden = new JSONObject(legacy.toString()).put("questionHidden", true).put("trashedAt", moved);
        AppStorage.Saved held = AppStorage.readSaved(hidden);
        check(held.visibleQuestion().isEmpty() && held.question().equals(active.question())
                && held.visibleReadingText("「" + active.question() + "」").contains("占问已隐藏"), "hide the displayed question and preserve original data");
        AppStorage.Saved updated = held.withRemark("新备注").withReport(3, report);
        check(updated.questionHidden() && updated.trashedAt() == moved && updated.aiReadings().equals(active.aiReadings())
                && Arrays.equals(updated.lines(), active.lines()), "record edits retain privacy and trash state");
        JSONObject another = new JSONObject(legacy.toString()).put("id", "later").put("trashedAt", moved + 1000);
        JSONArray all = new JSONArray().put(legacy).put(hidden).put(another);
        long deadline = moved + 7 * 24 * 60 * 60 * 1000L;
        check(AppStorage.earliestExpiry(all) == deadline, "schedule the oldest trash entry");
        check(AppStorage.removeExpired(all, deadline - 1).length() == 3, "seven full days of retention");
        JSONArray left = AppStorage.removeExpired(all, deadline);
        check(left.length() == 2 && left.getJSONObject(0).optLong("trashedAt") == 0
                && AppStorage.earliestExpiry(left) == deadline + 1000, "expired row removed with other records preserved");
        hidden.remove("trashedAt");
        AppStorage.Saved restored = AppStorage.readSaved(hidden);
        check(restored.trashedAt() == 0 && restored.questionHidden() && restored.question().equals(active.question())
                && restored.remark().equals(active.remark()) && restored.aiReadings().equals(active.aiReadings()),
                "restoring a cast preserves privacy, the question, notes and AI results");
    }

    private static void testReadingCopy(CalendarEngine calendar, Knowledge knowledge) {
        LocalDateTime time = LocalDateTime.parse("2026-12-02T16:09:11");
        int[] lines = {9, 7, 8, 7, 7, 6};
        Liuyao.Chart chart = new Liuyao.Chart(lines, calendar.resolve(time, false));
        String question = "私下想问这一份申请进展";
        OfflineReading.Evidence passage = new OfflineReading.Evidence(OfflineReading.DAY, "冲旺相之静爻，即为暗动");
        OfflineReading.Finding finding = new OfflineReading.Finding("本盘日辰", "回应「" + question + "」。",
                List.of(OfflineReading.DAY), List.of(passage));
        OfflineReading.Report report = new OfflineReading.Report("结论按当前盘面。", List.of(finding));
        String response = "```markdown\r\n## AI 结论\r\n\r\n**说明** " + question
                + " [S1]\r\n\r\n```text\r\n## 只是代码\r\n```\r\n\r\n待复核\r\n------\r\n\r\n复核条件。\r\n```";
        AppStorage.AiReading ai = new AppStorage.AiReading("ai", response, List.of(OfflineReading.DAY), "fixture", time);
        AppStorage.Saved visible = new AppStorage.Saved("cast", question, OfflineReading.Topic.CAREER, OfflineReading.Gender.MALE,
                OfflineReading.AUTO, time, false, lines, report, List.of(ai), "", false, 0);
        AppStorage.Saved hidden = new AppStorage.Saved("cast", question, OfflineReading.Topic.CAREER, OfflineReading.Gender.MALE,
                OfflineReading.AUTO, time, false, lines, report, List.of(ai), "", true, 0);

        String full = ReadingCopy.chart(visible, chart);
        String privateChart = ReadingCopy.chart(hidden, chart);
        check(full.contains(question) && !privateChart.contains(question) && privateChart.contains("动爻为初爻、上爻")
                && privateChart.contains("天水讼") && privateChart.contains(chart.castTime.summary()), "full chart respects the saved hiding state");
        check(!chart.linesSummary().contains("北京时间") && chart.linesSummary().contains("变卦同位"), "six-line copy and calendar copy remain separate");
        String onlyFinding = ReadingCopy.finding(hidden, finding, knowledge);
        check(onlyFinding.startsWith("本盘日辰") && !onlyFinding.contains(question) && onlyFinding.contains(passage.quote())
                && onlyFinding.contains("日辰章"), "copy a finding with its source and current question visibility");
        check(ReadingCopy.offline(hidden, knowledge).equals(report.summary() + "\n\n" + onlyFinding), "copy the whole offline reading");

        String markdown = MarkdownPage.reportMarkdown(hidden.visibleReadingText(response));
        List<String> sections = MarkdownPage.reportSections(markdown);
        check(sections.size() == 2 && sections.get(0).startsWith("## AI 结论")
                && sections.get(0).contains("## 只是代码") && sections.get(1).endsWith("复核条件。"), "split by real Markdown headings without treating fenced code as a heading");
        check(ReadingCopy.ai(hidden, markdown, ai, knowledge, true).contains("日辰章"), "whole AI result includes its source list");
        String copied = ReadingCopy.ai(hidden, sections.get(0), ai, knowledge, false);
        check(!copied.contains(question) && copied.contains("**说明**") && copied.contains("[S1]") && copied.contains("日辰章")
                && !copied.contains("复核条件。") && !ReadingCopy.ai(hidden, sections.get(1), ai, knowledge, false).contains("日辰章"),
                "AI subsection preserves Markdown and only includes its references");
    }

    private static JSONObject toolCall(String id, String name, JSONObject args) throws Exception {
        JSONObject function = new JSONObject().put("name", name).put("arguments", args.toString());
        JSONObject call = new JSONObject().put("id", id).put("type", "function").put("function", function);
        return new JSONObject().put("content", JSONObject.NULL).put("tool_calls", new JSONArray().put(call));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
