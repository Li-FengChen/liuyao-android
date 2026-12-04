package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class OfflineEvidence {
    private static final String WEALTH = "典籍/增删卜易/048_卷之三/084_求财章.md";
    private static final String MARRIAGE = "典籍/增删卜易/085_卷之四/100_婚姻章.md";
    private static final String TRAVEL = "典籍/增删卜易/085_卷之四/110_出行章.md";
    private static final String MERIT = "典籍/卜筮正宗/094_黄金策/103_九、求名.md";
    private static final String STRENGTH = "典籍/增删卜易/003_卷之一/015_元神、忌神、衰旺章.md";
    private static final String STATIC = "典籍/增删卜易/003_卷之一/019_动静生克章.md";

    private static final OfflineReading.Evidence SELECT = new OfflineReading.Evidence(OfflineReading.MULTIPLE,
            "舍其闲爻而用持世，舍其无权而用月日，舍其安静而用动摇，舍其不破用月破，舍其不空用旬空。");
    private static final OfflineReading.Evidence MONTH = new OfflineReading.Evidence(OfflineReading.MONTH,
            "月建乃当权之主帅，万卜以之为纲领。");
    private static final OfflineReading.Evidence DARK = new OfflineReading.Evidence(OfflineReading.DAY,
            "冲旺相之静爻，即为暗动，冲衰弱之静爻，则为日破。");
    private static final OfflineReading.Evidence DAY_SUPPORT = new OfflineReading.Evidence(OfflineReading.DAY,
            "生多克少，锦上添花；生少克多，寡难敌众。");
    private static final OfflineReading.Evidence DAY_FILL = new OfflineReading.Evidence(OfflineReading.DAY,
            "爻临日建，月冲不破，月克无伤");
    private static final OfflineReading.Evidence VOID = new OfflineReading.Evidence(OfflineReading.VOID,
            "旺不为空，动不为空，动而化空，伏而旺相，皆不为空，有日建动爻生扶者，亦不为空");
    private static final OfflineReading.Evidence VOID_CLASH = new OfflineReading.Evidence(OfflineReading.DAY,
            "爻遇旬空，日辰冲起而为用，谓之冲空则实");
    private static final OfflineReading.Evidence BREAK = new OfflineReading.Evidence(OfflineReading.BREAK,
            "目下虽破，出月则不破。今日虽破，实破之日则不破，逢合之日则不破");
    private static final OfflineReading.Evidence HIDDEN_LOOKUP = new OfflineReading.Evidence(OfflineReading.HIDDEN,
            "凡卦，用神不现者，即以日月为用神。倘日月非用神，须于本宫首卦寻之。");
    private static final OfflineReading.Evidence HIDDEN_SUPPORT = new OfflineReading.Evidence(OfflineReading.HIDDEN,
            "伏神得飞神生者，三也。");
    private static final OfflineReading.Evidence HIDDEN_COVER = new OfflineReading.Evidence(OfflineReading.HIDDEN,
            "伏神被旺相之飞神克害者，三也。");
    private static final OfflineReading.Evidence HIDDEN_RELEASE = new OfflineReading.Evidence(OfflineReading.HIDDEN,
            "伏神得遇飞神空破休囚墓绝者，六也。");
    private static final OfflineReading.Evidence TURN = new OfflineReading.Evidence(OfflineReading.MOTION,
            "变出之爻，能生克冲合本位之动爻，不能生克他爻");
    private static final OfflineReading.Evidence PROGRESS = new OfflineReading.Evidence(OfflineReading.PROGRESS,
            "所喜者，宜化进神；所忌者，宜化退神。");
    private static final OfflineReading.Evidence ACTIVE_STRENGTH = new OfflineReading.Evidence(STRENGTH,
            "元神虽生用神，须要旺相，方能生得用神。");
    private static final OfflineReading.Evidence STATIC_FORCE = new OfflineReading.Evidence(STATIC,
            "六爻安静，旺相之爻，可以生得休囚之爻，亦可以克得休囚之爻。");
    private static final OfflineReading.Evidence CHAIN = new OfflineReading.Evidence(WEALTH, "兄动生子、子动生财");
    private static final OfflineReading.Evidence MONEY_LINK = new OfflineReading.Evidence(WEALTH,
            "子孙者，乃生助财爻之元神也，俱宜旺而化吉，又宜生合世爻");
    private static final OfflineReading.Evidence MONEY_CONTACT = new OfflineReading.Evidence(WEALTH,
            "旧注，凡遇财爻生世、合世、克世、持世，皆谓之财来就我。");
    private static final OfflineReading.Evidence WORK_LINK = new OfflineReading.Evidence(MERIT,
            "世乃求名之人，若持官鬼或得官鬼生合，功名有望");
    private static final OfflineReading.Evidence EXAM_LINK = new OfflineReading.Evidence(MERIT,
            "以父爻为文章，鬼为官职，二者一卦之主，伤一则不成。");
    private static final OfflineReading.Evidence COUPLE_LINK = new OfflineReading.Evidence(MARRIAGE,
            "财与应爻，皆以生世、持世、合世为吉，最忌破墓绝空");
    private static final OfflineReading.Evidence MALE_TARGET = new OfflineReading.Evidence(MARRIAGE, "男家占女，以财为用");
    private static final OfflineReading.Evidence FEMALE_TARGET = new OfflineReading.Evidence(MARRIAGE, "女家占男，以官为用");
    private static final OfflineReading.Evidence TRAVEL_LINK = new OfflineReading.Evidence(TRAVEL,
            "世为出行之人，生旺有气则吉");
    private static final OfflineReading.Evidence TRAVEL_DESTINATION = new OfflineReading.Evidence(TRAVEL,
            "应为地头，又为傍倚之人");
    private static final Pattern LIST_SEPARATOR = Pattern.compile("[,，、]");
    private static final Set<OfflineReading.Topic> MONEY_TOPICS = EnumSet.of(OfflineReading.Topic.WEALTH,
            OfflineReading.Topic.DEBT, OfflineReading.Topic.REFUND, OfflineReading.Topic.INCOME,
            OfflineReading.Topic.BUSINESS, OfflineReading.Topic.SALE, OfflineReading.Topic.BORROW);
    private static final Set<OfflineReading.Topic> WORK_TOPICS = EnumSet.of(OfflineReading.Topic.CAREER,
            OfflineReading.Topic.PROMOTION, OfflineReading.Topic.TRANSFER, OfflineReading.Topic.LEADERSHIP,
            OfflineReading.Topic.ON_JOB);
    private static final int[] FORWARD = { -1, 4, 3, -1, 7, 6, -1, 10, 9, -1, 1, 0 };

    private OfflineEvidence() {}

    record Selection(int position, boolean concealed, boolean tied) {}

    private record Condition(Liuyao.Line line, int strength, boolean moves, boolean hidden,
                             boolean dayAlly, boolean dayClash, boolean empty, boolean broken, boolean filled) {
        boolean strong() { return strength >= 3; }
        boolean dark() { return !hidden && !moves && strong() && !blockedByMonth() && dayClash; }
        boolean dailyBreak() { return !hidden && !moves && !strong() && dayClash; }
        boolean blockedByMonth() { return broken && !filled; }
        boolean dormantVoid() { return empty && !(moves || strong() || dayAlly || dayClash); }
        String season() { return "死囚休相旺".substring(strength, strength + 1); }
    }

    private record Influence(int position, boolean helpful, boolean active, String reason,
                             OfflineReading.Evidence evidence) {}

    static Selection select(Liuyao.Chart chart, List<Integer> candidates, boolean hidden,
                            List<OfflineReading.Finding> findings, Knowledge knowledge) {
        Liuyao.Line[] lines = hidden ? chart.hidden : chart.lines;
        Comparator<Integer> preference = Comparator
                .comparing((Integer i) -> hidden || i != chart.placement.host())
                .thenComparing(i -> lines[i].branch() != chart.time.monthBranch() && lines[i].branch() != chart.time.dayBranch())
                .thenComparing(i -> hidden || !Liuyao.moving(chart.values[i]))
                .thenComparing(Comparator.<Integer>comparingInt(i -> state(chart, lines[i], i, hidden).strength()).reversed());
        List<Integer> ranked = new ArrayList<>(candidates);
        ranked.sort(preference);
        int position = ranked.get(0);
        boolean tied = ranked.size() > 1 && preference.compare(position, ranked.get(1)) == 0;
        if (ranked.size() > 1) {
            List<String> options = new ArrayList<>();
            for (int i : ranked) {
                Condition condition = state(chart, lines[i], i, hidden);
                List<String> distinguishing = new ArrayList<>();
                if (!hidden && i == chart.placement.host()) distinguishing.add("持世");
                if (lines[i].branch() == chart.time.monthBranch()) distinguishing.add("临月");
                if (lines[i].branch() == chart.time.dayBranch()) distinguishing.add("临日");
                if (condition.moves()) distinguishing.add("发动");
                distinguishing.add("月令" + condition.season());
                if (condition.empty()) distinguishing.add("旬空");
                if (condition.broken()) distinguishing.add("月破");
                options.add(lineName(i, lines[i]) + "〔" + String.join("、", distinguishing) + "〕");
            }
            add(findings, knowledge, "用神多现", String.join("；", options) + "。"
                    + (tied ? "首选条件并列，以下以" + Liuyao.POSITIONS[position] + "试读，两条爻需按所问对象复核。"
                    : "暂取" + Liuyao.POSITIONS[position] + "为主，其余爻上的空破仍用于核对事情卡在哪里。"), SELECT);
        }
        return new Selection(position, hidden, tied);
    }

    static void describe(Liuyao.Chart chart, List<OfflineReading.Finding> findings, Knowledge knowledge) {
        int host = chart.placement.host();
        int guest = chart.placement.guest();
        StringBuilder text = new StringBuilder(Liuyao.name(chart.original)).append("属").append(chart.placement.label())
                .append("，").append(lineName(host, chart.lines[host])).append("持世，")
                .append(lineName(guest, chart.lines[guest])).append("为应。");
        if (!chart.hasChanges()) {
            text.append("六爻原始爻值皆静。");
            List<String> stirred = new ArrayList<>();
            for (int i = 0; i < 6; i++) if (state(chart, chart.lines[i], i, false).dark()) stirred.add(lineName(i, chart.lines[i]));
            if (!stirred.isEmpty()) text.append(String.join("、", stirred)).append("静旺受日冲，可按暗动观察，本卦仍是静卦。");
            add(findings, knowledge, "本卦怎样展开", text.toString(), stirred.isEmpty() ? null : DARK);
            return;
        }
        text.append("本卦变为").append(Liuyao.name(chart.changed)).append("，发动的是");
        List<String> transitions = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            if (Liuyao.moving(chart.values[i])) transitions.add(lineName(i, chart.lines[i]) + "化" + chart.changes[i].description());
        }
        text.append(String.join("；", transitions)).append("。");
        add(findings, knowledge, "本卦怎样展开", text.toString(), TURN);
    }

    static String explain(Liuyao.Chart chart, OfflineReading.Topic topic, String question, OfflineReading.Gender gender, int target,
                          Selection selection, List<OfflineReading.Finding> findings, Knowledge knowledge) {
        int position = selection.position();
        Liuyao.Line line = selection.concealed() ? chart.hidden[position] : chart.lines[position];
        Condition use = state(chart, line, position, selection.concealed());
        Condition changed = use.moves() ? state(chart, chart.changes[position], position, true) : null;
        String location = lineName(position, line) + (use.hidden() ? "（伏）" : "");
        List<Influence> influences = influences(chart, position, use);
        List<String> aids = new ArrayList<>();
        List<String> limits = new ArrayList<>();
        Set<String> signals = new LinkedHashSet<>();
        int month = chart.time.monthBranch(), day = chart.time.dayBranch();

        String monthRelation = calendarRelation(month, line);
        String dayRelation = calendarRelation(day, line);
        if (use.strong() && !use.blockedByMonth()) aids.add("月令" + use.season());
        if (use.dayAlly()) { aids.add("日辰" + dayRelation); signals.add("日扶"); }
        if (Liuyao.controls(Liuyao.BRANCH_ELEMENTS[day], line.element())) {
            limits.add("日辰" + dayRelation); signals.add("日克");
        }
        add(findings, knowledge, "日月怎样作用于用神", location + "在" + Liuyao.BRANCHES[month] + "月为" + use.season()
                + "，月建" + monthRelation + "；日辰" + dayRelation + "。"
                + strengthInterpretation(use, month, day), seasonalPassage(month), MONTH, DAY_SUPPORT);

        if (use.dark() || use.dailyBreak()) {
            signals.add(use.dark() ? "暗动" : "日破");
            (use.dark() ? aids : limits).add(use.dark() ? "旺静受日冲而暗动" : "弱静受日冲");
            add(findings, knowledge, use.dark() ? "日冲引动" : "日冲加重弱势", location + "原为静爻，遇"
                    + Liuyao.BRANCHES[day] + "日冲。月令" + use.season()
                    + (use.dark() ? "，按暗动评估它当下是否有作用。" : "，按日破看当前难以发力。"), DARK);
        }

        boolean dynamicSupport = influences.stream().anyMatch(i -> i.active() && i.helpful());
        if (use.empty()) {
            signals.add("旬空");
            boolean supported = !use.dormantVoid() || dynamicSupport;
            if (!supported) limits.add("旬空，盘内扶力不足");
            String reason = use.dayClash() ? "同见日冲，可按冲空观察。"
                    : supported ? "本盘见" + (use.moves() ? "用神发动" : use.strong() ? "月令旺相" : use.dayAlly() ? "日辰扶用" : "原神有力")
                        + "，旬空主要提示等填实或出空再看落实。"
                    : "本盘缺旺相、明动与有效扶力，空象是当前的实际阻碍。";
            add(findings, knowledge, "旬空怎样影响落实", location + "逢旬空。" + reason, VOID,
                    use.dayClash() ? VOID_CLASH : null);
        }
        if (use.broken()) {
            signals.add("月破");
            if (!use.filled()) limits.add("月冲用神，当前月破");
            add(findings, knowledge, "月破能否缓解", location + "被" + Liuyao.BRANCHES[month] + "月冲破。"
                    + (use.filled() ? "用神同支临日，已有填实一项；还要合看动爻是否同时克它。"
                    : (use.moves() || use.dayAlly() || dynamicSupport
                        ? "盘里仍有" + (use.moves() ? "用神发动" : use.dayAlly() ? "日扶" : "原神扶助") + "，可观察填实、逢合或出月后能否转实。"
                        : "用神缺少发动与有效的日辰、动爻扶助，短期难靠此爻落实。")),
                    BREAK, use.filled() ? DAY_FILL : null);
        }

        if (use.hidden()) {
            signals.add("伏神");
            explainHidden(chart, position, use, location, aids, limits, findings, knowledge);
        }
        if (use.moves()) {
            signals.add("用神发动");
            explainTurn(chart, position, use, changed, location, aids, limits, signals, findings, knowledge);
        }
        boolean chain = MONEY_TOPICS.contains(topic) && target == 2
                && explainMoneyChain(chart, use, influences, findings, knowledge);
        for (Influence influence : influences) {
            if (!influence.active()) continue;
            String role = influence.helpful() ? "原神" : "忌神";
            if (influence.reason().startsWith("发动")) signals.add(role + "发动");
            if (chain && !influence.helpful()) continue;
            (influence.helpful() ? aids : limits).add(Liuyao.POSITIONS[influence.position()] + role
                    + (influence.helpful() ? "生用" : "克用"));
        }
        if (chain) aids.add("兄弟生子孙、子孙再生财的通关路径");
        explainInfluences(chart, location, influences, findings, knowledge);

        String matter = topicMeaning(chart, topic, gender, target, position, use, signals, findings, knowledge);
        String imported = applyImported(topic, question, target, location, signals, findings, knowledge);
        String focus;
        if (use.blockedByMonth()) focus = location + "眼下受月破，" + (use.moves() || use.dayAlly() || dynamicSupport
                ? "有动象或扶助，下一步要看能否填实、逢合或出月。" : "又缺乏发动和有效扶助，眼下较难落实。");
        else if (signals.contains("回头克") && changed != null && effective(changed)) {
            focus = location + "已经发动，所化的" + changed.line().description()
                    + "回头克本位，主要阻力在启动之后。"
                    + (use.strong() || use.dayAlly() ? "本位有日月根气，仍须合看它能否抵住后续受克。" : "本位根气偏弱，这项制约更重。");
        } else if (use.dormantVoid() && !dynamicSupport) focus = location + "旬空且扶力不足，当前缺少把事情落到实处的力量。";
        else if (use.hidden()) focus = location + "藏在本卦同位飞神之下，事情能否显露先看飞伏之间有无扶助或压制。";
        else if (use.dailyBreak()) focus = location + "静弱又被日冲，当前支撑较弱。";
        else if (signals.contains("回头生") && changed != null && effective(changed)) {
            focus = location + "动化" + changed.line().description() + "回头生，事情启动后还有续上的力量。";
        } else if (use.dark()) focus = location + "静旺逢日冲，按暗动看已有触发点，外表仍是静爻。";
        else if (dynamicSupport) focus = location + "有生它的原神发挥作用，可继续看这股力量能否传到用神和世位。";
        else if (use.strong() || use.dayAlly()) focus = location + "有日月根气，可从它与世应或主要动爻的关系看事情怎样推进。";
        else focus = location + "在日月间扶力有限，盘里还要找能持续生扶的来源。";

        StringBuilder summary = new StringBuilder(focus);
        if (!matter.isEmpty()) summary.append("\n\n").append(matter);
        if (!aids.isEmpty()) summary.append("\n\n盘面扶力为").append(String.join("、", aids)).append("。");
        if (!limits.isEmpty()) summary.append("\n盘面制约为").append(String.join("、", limits)).append("。");
        if (selection.tied()) summary.append("\n两处候选地位相近，判断随所问对象的爻位而变。");
        if (!imported.isEmpty()) summary.append("\n").append(imported);
        return summary.toString();
    }

    private static void explainHidden(Liuyao.Chart chart, int i, Condition use, String location, List<String> aids,
                                      List<String> limits, List<OfflineReading.Finding> findings, Knowledge knowledge) {
        Condition cover = state(chart, chart.lines[i], i, false);
        int flight = cover.line().element(), conceal = use.line().element();
        String relation = relation(flight, conceal);
        String label = location + "在" + lineName(i, cover.line()) + "下，飞神" + relation + "。";
        boolean hasCalendarTarget = kin(chart, chart.time.monthBranch()) == use.line().kin()
                || kin(chart, chart.time.dayBranch()) == use.line().kin();
        if (hasCalendarTarget) label += "日月已见同类六亲，古法也取日月作外应，伏爻可再观察盘内是否显露。";
        OfflineReading.Evidence applied = HIDDEN_LOOKUP;
        if (Liuyao.generates(flight, conceal) && effective(cover)) {
            label += "飞神有力且生伏，所问虽藏，盘内已有扶它的来源。";
            aids.add("同位飞神生伏"); applied = HIDDEN_SUPPORT;
        } else if (cover.empty() || cover.blockedByMonth()) {
            label += "飞神" + (cover.empty() ? "旬空" : "月破") + "，它的遮挡比有力时轻，还要确认伏神自身有气。";
            applied = HIDDEN_RELEASE;
        } else if (Liuyao.controls(flight, conceal) && cover.strong()) {
            label += "飞神旺而克伏，伏神显露仍受阻。";
            limits.add("同位旺飞神克伏"); applied = HIDDEN_COVER;
        } else {
            label += use.strong() || use.dayAlly() ? "伏神自得日月扶助，有显露的条件，仍须合看飞神变化。" : "伏神自力有限，要看日月或动爻能否扶起。";
        }
        add(findings, knowledge, "所问藏在哪里", label, HIDDEN_LOOKUP, applied);
    }

    private static void explainTurn(Liuyao.Chart chart, int position, Condition use, Condition changed, String location,
                                    List<String> aids, List<String> limits, Set<String> signals,
                                    List<OfflineReading.Finding> findings, Knowledge knowledge) {
        int from = changed.line().element(), to = use.line().element();
        boolean helps = Liuyao.generates(from, to), hurts = Liuyao.controls(from, to);
        String outcome = helps ? "回头生" : hurts ? "回头克" : relation(from, to);
        if (helps || hurts) {
            signals.add(outcome);
            if (effective(changed)) (helps ? aids : limits).add(Liuyao.POSITIONS[position] + outcome);
        }
        StringBuilder text = new StringBuilder(location).append("动化").append(changed.line().description());
        if (helps || hurts) text.append("，变爻").append(outcome).append("于本位。");
        else text.append("，变爻对本位为").append(outcome).append("。");
        if (changed.empty() || changed.broken()) {
            text.append("变支见").append(changed.empty() ? "旬空" : "").append(changed.broken() ? (changed.empty() ? "、月破" : "月破") : "")
                    .append("，").append(effective(changed) ? "虽有根气，兑现时仍需核对空破。" : "回头作用要等变支有力才看得明。");
        }
        int a = use.line().branch(), b = changed.line().branch();
        int direction = FORWARD[a] == b ? 1 : FORWARD[b] == a ? -1 : 0;
        if (direction != 0) {
            String movement = direction > 0 ? "化进" : "化退";
            signals.add(movement);
            text.append(Liuyao.BRANCHES[a]).append("变").append(Liuyao.BRANCHES[b]).append("为").append(movement)
                    .append("，这里读作用势").append(direction > 0 ? "有延续或增强的条件。" : "后续有回落的条件。");
            if (effective(changed)) (direction > 0 ? aids : limits).add("用神" + movement);
        }
        add(findings, knowledge, "发动以后怎样变化", text.toString(), TURN, direction == 0 ? null : PROGRESS);
    }

    private static List<Influence> influences(Liuyao.Chart chart, int position, Condition use) {
        List<Influence> output = new ArrayList<>();
        boolean allQuiet = !chart.hasChanges();
        for (int i = 0; allQuiet && i < 6; i++) allQuiet = !state(chart, chart.lines[i], i, false).dark();
        for (int i = 0; i < 6; i++) {
            if (i == position) continue;
            Condition actor = state(chart, chart.lines[i], i, false);
            boolean helps = Liuyao.generates(actor.line().element(), use.line().element());
            if (!helps && !Liuyao.controls(actor.line().element(), use.line().element())) continue;
            boolean quietInfluence = allQuiet && actor.strong() && !use.strong();
            if (!(actor.moves() || actor.dark() || quietInfluence)) continue;
            boolean hasForce = actor.strong() || actor.dayAlly() || actor.dark();
            boolean turnsBack = false;
            if (actor.moves()) {
                Condition transform = state(chart, chart.changes[i], i, true);
                turnsBack = Liuyao.controls(transform.line().element(), actor.line().element()) && effective(transform);
                hasForce |= Liuyao.generates(transform.line().element(), actor.line().element()) && effective(transform);
            }
            String action = actor.moves() ? "发动" : actor.dark() ? "暗动" : "旺静";
            String limit = turnsBack ? "化回头克" : actor.blockedByMonth() ? "月破"
                    : actor.dormantVoid() ? "空而缺扶" : hasForce ? "" : "月令" + actor.season() + "且缺日扶与回头生";
            output.add(new Influence(i, helps, limit.isEmpty(), action + (limit.isEmpty() ? "有力" : "而" + limit + "，作用待定"),
                    actor.dark() ? DARK : quietInfluence ? STATIC_FORCE : ACTIVE_STRENGTH));
        }
        return output;
    }

    private static void explainInfluences(Liuyao.Chart chart, String location, List<Influence> influences,
                                          List<OfflineReading.Finding> findings, Knowledge knowledge) {
        if (influences.isEmpty()) return;
        List<String> details = new ArrayList<>();
        List<OfflineReading.Evidence> passages = new ArrayList<>();
        for (Influence influence : influences) {
            String actor = lineName(influence.position(), chart.lines[influence.position()]);
            details.add(actor + (influence.helpful() ? "是原神，能生" : "是忌神，能克") + location
                    + "，本盘" + influence.reason());
            passages.add(influence.evidence());
            if (influence.reason().contains("回头克")) passages.add(TURN);
        }
        add(findings, knowledge, "谁能扶用、谁会制用", String.join("。", details) + "。",
                passages.toArray(new OfflineReading.Evidence[0]));
    }

    private static boolean explainMoneyChain(Liuyao.Chart chart, Condition use, List<Influence> influences,
                                              List<OfflineReading.Finding> findings, Knowledge knowledge) {
        Influence child = null;
        List<Influence> brothers = new ArrayList<>();
        for (Influence node : influences) {
            if (!node.active() || !Liuyao.moving(chart.values[node.position()])) continue;
            if (chart.lines[node.position()].kin() == 1) child = node;
            if (chart.lines[node.position()].kin() == 0) brothers.add(node);
        }
        if (child == null || brothers.isEmpty() || use.blockedByMonth()) return false;
        List<String> sources = new ArrayList<>();
        int otherInterference = 0;
        for (Influence node : influences) {
            if (!node.active() || node.helpful()) continue;
            if (brothers.contains(node)) sources.add(lineName(node.position(), chart.lines[node.position()]));
            else otherInterference++;
        }
        add(findings, knowledge, "财爻的通关", String.join("、", sources) + "发动，既能克财，也能生"
                + lineName(child.position(), chart.lines[child.position()]) + "。本盘子孙也发动而且有力，形成兄弟生子孙、子孙生财的路径。"
                + (otherInterference > 0 ? "其余克财爻另行合看。" : "这一组动爻的作用可沿生扶链理解。"), CHAIN);
        return otherInterference == 0;
    }

    private static String topicMeaning(Liuyao.Chart chart, OfflineReading.Topic topic, OfflineReading.Gender gender,
                                       int target, int position, Condition use, Set<String> signals,
                                       List<OfflineReading.Finding> findings, Knowledge knowledge) {
        int host = chart.placement.host(), guest = chart.placement.guest();
        Liuyao.Line hostLine = chart.lines[host], guestLine = chart.lines[guest];
        String connection = "";
        String useToHost = connection(use.line(), hostLine, !use.hidden() && position == host);
        if (MONEY_TOPICS.contains(topic) && target == 2) {
            String subject = topic == OfflineReading.Topic.DEBT ? "回款" : topic == OfflineReading.Topic.REFUND ? "退款" : "所求款项";
            boolean contacting = Liuyao.controls(use.line().element(), hostLine.element());
            if (!useToHost.isEmpty()) connection = "财爻" + useToHost + "，可把盘中的财势接到占问者身上。";
            else if (contacting) connection = "财爻克世，《求财章》所引旧注把它列作财来接触世位的一种情形。"
                    + (effective(use) ? "本盘财爻有根气，这一层接触可纳入判断。" : "本盘财爻仍受制，需要结合它是否有力再看能否到手。");
            else connection = "财与世之间直接生合不显，财有力时也要看能否真正到手。";
            add(findings, knowledge, "财怎样落实到自己", lineName(position, use.line()) + "代表" + subject + "，"
                    + lineName(host, hostLine) + "代表自己。" + connection, MONEY_LINK, contacting ? MONEY_CONTACT : null);
        } else if (WORK_TOPICS.contains(topic) && target == 3) {
            connection = useToHost.isEmpty() ? "官鬼代表岗位，官与世的直接生合不显，机会与本人能否接上需再看。"
                    : "官鬼" + useToHost + "，岗位与占问者已有直接联系。";
            add(findings, knowledge, "岗位与本人如何相接", lineName(position, use.line()) + "代表岗位，"
                    + lineName(host, hostLine) + "代表本人。" + connection, WORK_LINK);
        } else if ((topic == OfflineReading.Topic.EXAM || topic == OfflineReading.Topic.ADMISSION) && (target == 3 || target == 4)) {
            int another = target == 4 ? 3 : 4;
            List<String> other = new ArrayList<>();
            for (int i : chart.candidates(another, false)) {
                Condition item = state(chart, chart.lines[i], i, false);
                other.add(lineName(i, item.line()) + "为" + item.season() + (item.broken() ? "、月破" : item.empty() ? "、旬空" : ""));
            }
            connection = (target == 4 ? "父母爻看答卷、材料，" : "官鬼爻看录取或名次，")
                    + (other.isEmpty() ? "辅助的" + OfflineReading.TARGETS[another] + "在本卦明爻未见，单看主爻只能判断一部分。"
                    : "另合看" + String.join("、", other) + (target == 4 ? "所示的结果条件。" : "所示的答卷或材料条件。"));
            add(findings, knowledge, "材料与结果分别看", connection, EXAM_LINK);
        } else if (topic.group == OfflineReading.Group.COUPLE && (target == 2 || target == 3 || target == OfflineReading.OTHER_PERSON)) {
            String branch = Liuyao.combines(guestLine.branch(), hostLine.branch()) ? "，世应六合"
                    : Liuyao.clash(guestLine.branch(), hostLine.branch()) ? "，世应相冲" : "";
            String direction = relation(guestLine.element(), hostLine.element());
            if (Liuyao.generates(guestLine.element(), hostLine.element())) signals.add("生世");
            if (Liuyao.controls(guestLine.element(), hostLine.element())) signals.add("克世");
            Condition other = state(chart, guestLine, guest, false);
            connection = target == OfflineReading.OTHER_PERSON
                    ? "以应为对方，应对世为" + direction + branch + "。"
                    : "先看" + OfflineReading.TARGETS[target] + (useToHost.isEmpty() ? "与世无直接生合" : useToHost)
                      + "，再看应对世为" + direction + branch + "。";
            if (other.empty() || other.broken()) connection += "应位" + (other.empty() ? "旬空" : "月破")
                    + "，互动能否落实还要看应位何时有力。";
            add(findings, knowledge, "对方与自己各体现在哪一爻", lineName(host, hostLine) + "为世，"
                    + lineName(guest, guestLine) + "为应。" + connection, COUPLE_LINK,
                    target == 2 && gender == OfflineReading.Gender.MALE ? MALE_TARGET
                            : target == 3 && gender == OfflineReading.Gender.FEMALE ? FEMALE_TARGET : null);
        } else if ((topic == OfflineReading.Topic.TRAVEL || topic == OfflineReading.Topic.JOURNEY_PLAN) && target == OfflineReading.SELF) {
            Condition destination = state(chart, guestLine, guest, false);
            connection = lineName(position, use.line()) + "看能否动身，" + lineName(guest, guestLine) + "看目的地或接应。"
                    + (destination.empty() || destination.blockedByMonth() ? "应位" + (destination.empty() ? "旬空" : "月破")
                    + "，即便世爻有动象，也要单看对方或目的地的安排能否接上。" : "应位月令" + destination.season() + "，可与世位分开看出发和抵达。");
            add(findings, knowledge, "动身与接应", connection, TRAVEL_LINK, TRAVEL_DESTINATION);
        }
        if (topic.group == OfflineReading.Group.HEALTH) {
            return "本段按古籍取象，健康判断以检查和医嘱为准。";
        }
        return connection;
    }

    private static String applyImported(OfflineReading.Topic topic, String question, int target, String location,
                                        Set<String> signals, List<OfflineReading.Finding> findings, Knowledge knowledge) {
        List<String> support = new ArrayList<>(), constraint = new ArrayList<>();
        for (Knowledge.Note note : knowledge.all()) {
            if (!note.imported() || !"chart-rule".equals(note.metadata().get("liuyao-mode"))) continue;
            String category = note.metadata().getOrDefault("category", "");
            if (!category.equals(topic.key) && !category.equals("all")) continue;
            String wanted = note.metadata().getOrDefault("use-god", "");
            if (!wanted.isEmpty() && !wanted.equals(OfflineReading.TARGETS[target])) continue;
            String requirement = note.metadata().getOrDefault("rule-when", "");
            if (requirement.isEmpty()) continue;
            Set<String> conditions = fields(requirement);
            if (conditions.isEmpty() || !signals.containsAll(conditions)) continue;
            Set<String> keywords = fields(note.metadata().getOrDefault("keywords", ""));
            String normalized = question.toLowerCase(Locale.ROOT);
            if (!keywords.isEmpty() && keywords.stream().noneMatch(normalized::contains)) continue;
            String effect = note.metadata().getOrDefault("rule-effect", "");
            if (!effect.equals("支持") && !effect.equals("制约") && !effect.equals("提示")) continue;
            String reading = note.metadata().getOrDefault("rule-reading", "").trim();
            String passage = note.metadata().getOrDefault("rule-quote", "").trim();
            if (reading.isEmpty() || passage.isEmpty() || !note.body().contains(passage)) continue;
            add(findings, knowledge, "导入规则命中 · " + effect, location + "符合「" + String.join("、", conditions)
                    + "」。依这篇笔记，" + reading, new OfflineReading.Evidence(note.id(), passage));
            if (effect.equals("支持")) support.add(note.title());
            if (effect.equals("制约")) constraint.add(note.title());
        }
        if (!support.isEmpty() && !constraint.isEmpty()) return "导入规则对同一盘存在支持和制约两种判断，可逐条核对各自条件。";
        if (!support.isEmpty()) return "另有导入规则给出支持，见「" + String.join("、", support) + "」。";
        if (!constraint.isEmpty()) return "另有导入规则指出制约，见「" + String.join("、", constraint) + "」。";
        return "";
    }

    private static Set<String> fields(String values) {
        Set<String> result = new LinkedHashSet<>();
        for (String field : LIST_SEPARATOR.split(values.replace("[", "").replace("]", "").replace("\"", "").replace("'", ""))) {
            String term = field.trim().toLowerCase(Locale.ROOT);
            if (!term.isEmpty()) result.add(term);
        }
        return result;
    }

    private static Condition state(Liuyao.Chart chart, Liuyao.Line line, int position, boolean hidden) {
        int day = chart.time.dayBranch(), month = chart.time.monthBranch();
        int phase = Math.floorMod(line.element() - Liuyao.BRANCH_ELEMENTS[month], 5);
        int strength = switch (phase) { case 0 -> 4; case 1 -> 3; case 4 -> 2; case 3 -> 1; default -> 0; };
        int dayElement = Liuyao.BRANCH_ELEMENTS[day];
        return new Condition(line, strength, !hidden && Liuyao.moving(chart.values[position]), hidden,
                dayElement == line.element() || Liuyao.generates(dayElement, line.element()), Liuyao.clash(day, line.branch()),
                chart.time.isVoid(line.branch()), Liuyao.clash(month, line.branch()), line.branch() == day);
    }

    private static boolean effective(Condition phase) {
        return !phase.blockedByMonth() && !phase.dormantVoid() && (phase.strong() || phase.dayAlly());
    }

    private static int kin(Liuyao.Chart chart, int branch) {
        return Math.floorMod(Liuyao.BRANCH_ELEMENTS[branch] - chart.placement.element(), 5);
    }

    private static String strengthInterpretation(Condition use, int month, int day) {
        boolean dayAttacks = Liuyao.controls(Liuyao.BRANCH_ELEMENTS[day], use.line().element());
        boolean monthAttacks = Liuyao.controls(Liuyao.BRANCH_ELEMENTS[month], use.line().element()) || use.broken();
        if (use.strong() && dayAttacks) return "用神得令又受日克，短期有扯动，月令的根气仍在。";
        if (monthAttacks && use.dayAlly()) return "日扶可缓和月令的制约，仍要看动变和空破是否允许落实。";
        if (use.strong() && use.dayAlly()) return "月建、日辰两边都能扶用，用神已有根气。";
        if (!use.strong() && !use.dayAlly()) return "日月扶力不足，随后要找有力的原神或动化回生。";
        return use.dayAlly() ? "眼下有日扶，要再查这股支撑能否在动变中延续。" : "用神主要倚仗月令，需合看动爻的扶克。";
    }

    private static OfflineReading.Evidence seasonalPassage(int month) {
        String quote = switch (month) {
            case 0, 11 -> "十、十一月，水旺生木，木为相";
            case 1 -> "十二月建丑，丑土旺，辰戌之土次之。土生金，金为相";
            case 2, 3 -> "正、二月，木旺生火，火为相";
            case 4 -> "三月建辰，辰土旺；丑未之土次之。土生金，金为相";
            case 5, 6 -> "四、五月，火旺生土，土为相";
            case 7 -> "六月建未，未土旺，辰戌之土次之。土生金，金为相";
            case 8, 9 -> "七、八月，金旺生水，水为相";
            default -> "九月建戌，戌土旺，丑未之土次之。土生金，金为相";
        };
        return new OfflineReading.Evidence(OfflineReading.SHENG_WANG, quote);
    }

    private static String connection(Liuyao.Line from, Liuyao.Line to, boolean samePosition) {
        if (samePosition) return "持世";
        boolean sendsSupport = Liuyao.generates(from.element(), to.element());
        boolean combines = Liuyao.combines(from.branch(), to.branch());
        if (sendsSupport && combines) return "生合世爻";
        if (sendsSupport) return "生世";
        if (combines && !Liuyao.controls(from.element(), to.element()) && !Liuyao.controls(to.element(), from.element())) return "与世六合";
        return "";
    }

    private static String calendarRelation(int branch, Liuyao.Line line) {
        int from = Liuyao.BRANCH_ELEMENTS[branch];
        String named = Liuyao.BRANCHES[branch] + Liuyao.ELEMENTS[from];
        if (branch == line.branch()) return named + "临爻";
        String signs = Liuyao.clash(branch, line.branch()) ? "冲、" : Liuyao.combines(branch, line.branch()) ? "合、" : "";
        return named + signs + relation(from, line.element());
    }

    private static String relation(int from, int to) {
        if (from == to) return "同气";
        if (Liuyao.generates(from, to)) return "生扶";
        if (Liuyao.controls(from, to)) return "克制";
        return Liuyao.generates(to, from) ? "受其所生" : "受其所克";
    }

    private static String lineName(int i, Liuyao.Line line) { return Liuyao.POSITIONS[i] + line.description(); }

    private static void add(List<OfflineReading.Finding> findings, Knowledge knowledge, String title, String text,
                            OfflineReading.Evidence... passages) {
        Set<String> ids = new LinkedHashSet<>();
        Set<OfflineReading.Evidence> quotes = new LinkedHashSet<>();
        for (OfflineReading.Evidence passage : passages) {
            if (passage == null) continue;
            Knowledge.Note note = knowledge.get(passage.noteId());
            if (note != null && note.body().contains(passage.quote())) {
                ids.add(passage.noteId());
                quotes.add(passage);
            }
        }
        findings.add(new OfflineReading.Finding(title, text, List.copyOf(ids), List.copyOf(quotes)));
    }
}
