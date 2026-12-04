package cn.liuyao.pocket;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

final class Liuyao {
    static final String[] STEMS = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    static final String[] BRANCHES = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    static final String[] ELEMENTS = {"木", "火", "土", "金", "水"};
    static final String[] POSITIONS = {"初爻", "二爻", "三爻", "四爻", "五爻", "上爻"};
    static final String[] VALUES = {"老阴", "少阳", "少阴", "老阳"};
    static final String[] KIN = {"兄弟", "子孙", "妻财", "官鬼", "父母"};
    static final String[] SPIRITS = {"青龙", "朱雀", "勾陈", "螣蛇", "白虎", "玄武"};
    static final String[] PALACES = {"坤", "震", "坎", "兑", "艮", "离", "巽", "乾"};
    static final int[] BRANCH_ELEMENTS = {4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4};
    static final int[] PALACE_ELEMENTS = {2, 0, 4, 3, 2, 1, 0, 3};
    private static final int[] PALACE_STAGES = {0, 1, 3, 7, 15, 31, 23, 16};
    private static final int[] HOSTS = {5, 0, 1, 2, 3, 4, 3, 2};
    private static final int[] INNER_STEMS = {1, 6, 4, 3, 2, 5, 7, 0};
    private static final int[] OUTER_STEMS = {9, 6, 4, 3, 2, 5, 7, 8};
    private static final int[][] BRANCH_START = {{7,1},{0,6},{2,8},{5,11},{4,10},{3,9},{1,7},{0,6}};
    private static final int[] SPIRIT_START = {0,0,1,1,2,3,4,4,5,5};
    private static final int[][] HEXAGRAM_NUMBERS = {
        {2,24,7,19,15,36,46,11}, {16,51,40,54,62,55,32,34},
        {8,3,29,60,39,63,48,5}, {45,17,47,58,31,49,28,43},
        {23,27,4,41,52,22,18,26}, {35,21,64,38,56,30,50,14},
        {20,42,59,61,53,37,57,9}, {12,25,6,10,33,13,44,1}
    };
    private static final String[] HEXAGRAMS = ("乾为天,坤为地,水雷屯,山水蒙,水天需,天水讼,地水师,水地比,风天小畜,天泽履,地天泰,天地否,天火同人,火天大有,地山谦,雷地豫,泽雷随,山风蛊,地泽临,风地观,火雷噬嗑,山火贲,山地剥,地雷复,天雷无妄,山天大畜,山雷颐,泽风大过,坎为水,离为火,泽山咸,雷风恒,天山遁,雷天大壮,火地晋,地火明夷,风火家人,火泽睽,水山蹇,雷水解,山泽损,风雷益,泽天夬,天风姤,泽地萃,地风升,泽水困,水风井,泽火革,火风鼎,震为雷,艮为山,风山渐,雷泽归妹,雷火丰,火山旅,巽为风,兑为泽,风水涣,水泽节,风泽中孚,雷山小过,水火既济,火水未济").split(",");
    private static final SecureRandom RANDOM = new SecureRandom();

    record Toss(int value, int faceMask) {}

    static Toss toss() {
        int faces = RANDOM.nextInt(8);
        return new Toss(valueForBacks(Integer.bitCount(faces)), faces);
    }

    static int valueForBacks(int backs) {
        if (backs < 0 || backs > 3) throw new IllegalArgumentException("背面数量须为 0–3");
        return 6 + backs;
    }

    static boolean yang(int value) { return (value & 1) == 1; }
    static boolean moving(int value) { return value == 6 || value == 9; }
    static int hexagramNumber(int mask) { return HEXAGRAM_NUMBERS[mask >> 3][mask & 7]; }
    static String name(int mask) { return HEXAGRAMS[hexagramNumber(mask) - 1]; }
    static boolean generates(int from, int to) { return (from + 1) % 5 == to; }
    static boolean controls(int from, int to) { return (from + 2) % 5 == to; }
    static boolean clash(int a, int b) { return Math.abs(a - b) == 6; }
    static boolean combines(int a, int b) { return (a + b) % 12 == 1; }

    record Placement(int palace, int stage) {
        int host() { return HOSTS[stage]; }
        int guest() { return (host() + 3) % 6; }
        int element() { return PALACE_ELEMENTS[palace]; }
        String label() {
            String[] stages = {"本宫", "一世", "二世", "三世", "四世", "五世", "游魂", "归魂"};
            return PALACES[palace] + "宫 · " + ELEMENTS[element()] + " · " + stages[stage];
        }
    }

    static Placement placement(int mask) {
        for (int palace = 0; palace < 8; palace++) {
            for (int stage = 0; stage < 8; stage++) {
                if (((palace | (palace << 3)) ^ PALACE_STAGES[stage]) == mask) {
                    return new Placement(palace, stage);
                }
            }
        }
        throw new IllegalArgumentException("无效的六爻组合");
    }

    record Line(int stem, int branch, int element, int kin) {
        String description() { return KIN[kin] + " " + STEMS[stem] + BRANCHES[branch] + ELEMENTS[element]; }
    }

    static Line line(int mask, int position, int palaceElement) {
        boolean outer = position >= 3;
        int trigram = outer ? mask >> 3 : mask & 7;
        int stem = outer ? OUTER_STEMS[trigram] : INNER_STEMS[trigram];
        int start = BRANCH_START[trigram][outer ? 1 : 0];
        int step = start % 2 == 0 ? 2 : -2;
        int branch = Math.floorMod(start + step * (position % 3), 12);
        int element = BRANCH_ELEMENTS[branch];
        int kin = Math.floorMod(element - palaceElement, 5);
        return new Line(stem, branch, element, kin);
    }

    static final class Chart {
        final int[] values;
        final CalendarEngine.CastTime castTime;
        final CalendarEngine.Pillars time;
        final int original;
        final int changed;
        final Placement placement;
        final Line[] lines = new Line[6];
        final Line[] changes = new Line[6];
        final Line[] hidden = new Line[6];

        Chart(int[] input, CalendarEngine.CastTime castTime) {
            if (input.length != 6) throw new IllegalArgumentException("请选择六个爻");
            this.values = input.clone();
            this.castTime = castTime;
            this.time = castTime.pillars();
            int mask = 0;
            int motion = 0;
            for (int i = 0; i < 6; i++) {
                int value = values[i];
                if (value < 6 || value > 9) throw new IllegalArgumentException("每爻须为 6、7、8 或 9");
                if (yang(value)) mask |= 1 << i;
                if (moving(value)) motion |= 1 << i;
            }
            original = mask;
            changed = mask ^ motion;
            placement = placement(mask);
            boolean[] shown = new boolean[KIN.length];
            for (int i = 0; i < 6; i++) {
                lines[i] = line(original, i, placement.element());
                changes[i] = line(changed, i, placement.element());
                shown[lines[i].kin()] = true;
            }
            int pure = placement.palace() * 9;
            for (int i = 0; i < 6; i++) {
                Line candidate = line(pure, i, placement.element());
                if (!shown[candidate.kin()]) hidden[i] = candidate;
            }
        }

        String spirit(int position) { return SPIRITS[(SPIRIT_START[time.day() % 10] + position) % 6]; }
        String role(int position) { return position == placement.host() ? "世" : position == placement.guest() ? "应" : ""; }
        boolean hasChanges() { return original != changed; }

        private String motionPositions() {
            List<String> positions = new ArrayList<>();
            for (int i = 0; i < 6; i++) if (moving(values[i])) positions.add(POSITIONS[i]);
            return positions.isEmpty() ? "无" : String.join("、", positions);
        }

        String description() {
            List<String> kinds = new ArrayList<>(6);
            for (int value : values) kinds.add(VALUES[value - 6] + "（" + value + "）");
            return "本卦为" + name(original) + "，" + placement.label() + "。"
                    + "六爻从初爻到上爻依次为" + String.join("、", kinds) + "。"
                    + (hasChanges() ? "动爻为" + motionPositions() + "，变卦为" + name(changed) + "。"
                        : "六爻皆静，无变卦。")
                    + POSITIONS[placement.host()] + "持世，" + POSITIONS[placement.guest()] + "为应。";
        }

        String jingPath() {
            String name = name(original);
            return "典籍/京氏易传/" + PALACES[placement.palace()] + "宫/" + name + "/" + name + ".md";
        }

        String verificationLine() {
            List<String> numbers = new ArrayList<>(6);
            for (int value : values) numbers.add(Integer.toString(value));
            return "核盘标记｜本卦=" + name(original) + "｜变卦=" + (hasChanges() ? name(changed) : "无")
                    + "｜动爻=" + motionPositions() + "｜爻值=" + String.join(",", numbers);
        }

        String calendarMarks(Line line) {
            List<String> marks = new ArrayList<>(3);
            if (time.isVoid(line.branch())) marks.add("旬空");
            if (line.branch() == time.monthBreak()) marks.add("月破");
            if (line.branch() == time.dayClash()) marks.add("日冲");
            return String.join(" · ", marks);
        }

        String summary() {
            return castTime.summary() + "\n" + linesSummary();
        }

        String linesSummary() {
            StringBuilder result = new StringBuilder("本卦 ").append(name(original)).append("（").append(placement.label()).append("） · ")
                    .append(hasChanges() ? "变卦 " + name(changed) : "静卦");
            for (int i = 5; i >= 0; i--) {
                result.append('\n').append(POSITIONS[i]).append(' ').append(spirit(i)).append(' ')
                        .append(values[i]).append(' ').append(VALUES[values[i] - 6]).append(' ').append(lines[i].description());
                String tag = role(i);
                if (!tag.isEmpty()) result.append(' ').append(tag);
                if (hidden[i] != null) result.append(" · 伏 ").append(hidden[i].description());
                String marks = calendarMarks(lines[i]);
                if (!marks.isEmpty()) result.append(" · ").append(marks);
                if (hasChanges()) {
                    boolean changedYang = (changed & (1 << i)) != 0;
                    result.append(" | 变卦同位 ").append(changedYang ? "阳 " : "阴 ").append(changes[i].description());
                    String changedMarks = calendarMarks(changes[i]);
                    if (!changedMarks.isEmpty()) result.append(" · ").append(changedMarks);
                }
            }
            return result.toString();
        }

        List<Integer> candidates(int kin, boolean concealed) {
            List<Integer> result = new ArrayList<>();
            Line[] source = concealed ? hidden : lines;
            for (int i = 0; i < 6; i++) if (source[i] != null && source[i].kin() == kin) result.add(i);
            return result;
        }
    }
}
