package cn.liuyao.pocket;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

final class CalendarEngine {
    static final ZoneOffset BEIJING = ZoneOffset.ofHours(8);
    static final int FIRST_YEAR = 1901;
    static final int LAST_YEAR = 2100;
    private static final String[] TERM_NAMES = {"小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
            "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑", "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"};
    private static final String[] LUNAR_MONTHS = {"正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二"};
    private static final String[] LUNAR_DAYS = {"初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
            "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
            "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Map<Integer, long[]> terms = new HashMap<>();
    private final NavigableMap<LocalDate, LunarMonth> lunarMonths = new TreeMap<>();

    CalendarEngine(Reader solarData, Reader lunarData) throws IOException {
        try (BufferedReader lines = new BufferedReader(solarData)) {
            String row;
            while ((row = lines.readLine()) != null) {
                if (row.trim().isEmpty() || row.startsWith("#")) continue;
                String[] columns = row.split("\t");
                if (columns.length != TERM_NAMES.length + 1) throw new IOException("节气表格式有误");
                int year = Integer.parseInt(columns[0]);
                long[] boundaries = new long[TERM_NAMES.length];
                for (int i = 0; i < boundaries.length; i++) boundaries[i] = Long.parseLong(columns[i + 1]);
                terms.put(year, boundaries);
            }
        }
        for (int year = FIRST_YEAR - 1; year <= LAST_YEAR; year++) {
            if (!terms.containsKey(year)) throw new IOException("节气表缺少 " + year + " 年");
        }
        try (BufferedReader lines = new BufferedReader(lunarData)) {
            String row;
            LocalDate previous = null;
            while ((row = lines.readLine()) != null) {
                if (row.trim().isEmpty() || row.startsWith("#")) continue;
                String[] columns = row.split("\t");
                if (columns.length != 3) throw new IOException("农历表格式有误");
                LocalDate start = LocalDate.parse(columns[0]);
                int month = Integer.parseInt(columns[2]);
                long gap = previous == null ? 29 : ChronoUnit.DAYS.between(previous, start);
                if (month == 0 || Math.abs(month) > 12 || (gap != 29 && gap != 30)) throw new IOException("农历月份记录有误");
                lunarMonths.put(start, new LunarMonth(Integer.parseInt(columns[1]), month));
                previous = start;
            }
        }
        if (lunarMonths.floorKey(LocalDate.of(FIRST_YEAR, 1, 1)) == null
                || lunarMonths.ceilingKey(LocalDate.of(LAST_YEAR + 1, 1, 1)) == null) {
            throw new IOException("农历表的日期范围不完整");
        }
    }

    private record LunarMonth(int year, int month) {}

    record LunarDate(int year, int month, int day) {
        String label() {
            int cycle = Math.floorMod(year - 4, 60);
            return pair(cycle % 10, cycle % 12) + "年" + (month < 0 ? "闰" : "")
                    + LUNAR_MONTHS[Math.abs(month) - 1] + "月" + LUNAR_DAYS[day - 1];
        }
    }

    record SolarTerm(String name, long epochSecond) {
        String label() { return name + "（" + LocalDateTime.ofEpochSecond(epochSecond, 0, BEIJING).format(CLOCK) + "）"; }
    }

    record CastTime(LocalDateTime local, boolean ziRollover, LunarDate lunar, SolarTerm term, SolarTerm monthStart, Pillars pillars) {
        String civilLabel() { return local.format(CLOCK) + "（北京时间 UTC+8）"; }
        String monthLabel() { return Liuyao.BRANCHES[pillars.monthBranch()] + "月起于" + monthStart.label(); }
        String dayBoundary() { return ziRollover ? "23:00 子初换日" : "00:00 午夜换日"; }
        String summary() {
            return "公历 " + civilLabel() + "\n农历 " + lunar.label() + "\n节气 " + term.label() + "\n月建交节 "
                    + monthLabel() + "\n四柱 " + pillars.label() + "\n" + pillars.calendarMarks() + "\n日界 " + dayBoundary();
        }
    }

    record Pillars(int year, int monthStem, int monthBranch, int day, int hourStem, int hourBranch) {
        int dayBranch() { return day % 12; }
        int firstVoid() { return Math.floorMod(10 - (day / 10) * 2, 12); }
        int monthBreak() { return (monthBranch + 6) % 12; }
        int dayClash() { return (dayBranch() + 6) % 12; }
        boolean isVoid(int branch) { return branch == firstVoid() || branch == firstVoid() + 1; }
        String label() {
            return pair(year % 10, year % 12) + "年  " + pair(monthStem, monthBranch) + "月  "
                    + pair(day % 10, dayBranch()) + "日  " + pair(hourStem, hourBranch) + "时";
        }

        String calendarMarks() {
            return "月建 " + Liuyao.BRANCHES[monthBranch] + "  ·  日辰 " + Liuyao.BRANCHES[dayBranch()]
                    + "  ·  旬空 " + Liuyao.BRANCHES[firstVoid()] + Liuyao.BRANCHES[firstVoid() + 1]
                    + "  ·  月破 " + Liuyao.BRANCHES[monthBreak()] + "  ·  日冲 " + Liuyao.BRANCHES[dayClash()];
        }
    }

    CastTime resolve(LocalDateTime time, boolean ziRollover) {
        int year = time.getYear();
        long[] boundaries = terms.get(year);
        if (boundaries == null) throw new IllegalArgumentException("排盘日期须在 1901–2100 年内");
        long timestamp = time.toEpochSecond(BEIJING);
        int termIndex = -1;
        for (int i = 0; i < boundaries.length && timestamp >= boundaries[i]; i++) termIndex = i;
        int monthIndex = termIndex < 0 ? -1 : termIndex / 2;
        int yearCycle = Math.floorMod(year - (monthIndex < 1 ? 1 : 0) - 4, 60);
        int monthBranch = (monthIndex + 13) % 12;
        int offset = Math.floorMod(monthBranch - 2, 12);
        int monthStem = ((yearCycle % 5) * 2 + 2 + offset) % 10;
        LocalDate civilDate = time.toLocalDate();
        LocalDate dayDate = ziRollover && time.getHour() == 23 ? civilDate.plusDays(1) : civilDate;
        int day = (int) Math.floorMod(dayDate.toEpochDay() + 17, 60L);
        int hourBranch = ((time.getHour() + 1) / 2) % 12;
        int hourStem = ((day % 5) * 2 + hourBranch) % 10;
        Pillars pillars = new Pillars(yearCycle, monthStem, monthBranch, day, hourStem, hourBranch);
        SolarTerm term = termIndex < 0 ? term(year - 1, 23) : term(year, termIndex);
        SolarTerm monthStart = monthIndex < 0 ? term(year - 1, 22) : term(year, monthIndex * 2);
        Map.Entry<LocalDate, LunarMonth> month = lunarMonths.floorEntry(civilDate);
        int lunarDay = (int) ChronoUnit.DAYS.between(month.getKey(), civilDate) + 1;
        LunarDate lunar = new LunarDate(month.getValue().year(), month.getValue().month(), lunarDay);
        return new CastTime(time, ziRollover, lunar, term, monthStart, pillars);
    }

    private SolarTerm term(int year, int index) { return new SolarTerm(TERM_NAMES[index], terms.get(year)[index]); }

    static LocalDateTime now() { return LocalDateTime.ofInstant(Instant.now(), BEIJING).withNano(0); }

    private static String pair(int stem, int branch) { return Liuyao.STEMS[stem] + Liuyao.BRANCHES[branch]; }
}
