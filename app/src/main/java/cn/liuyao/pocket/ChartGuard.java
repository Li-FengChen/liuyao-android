package cn.liuyao.pocket;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ChartGuard {
    private static final String POSITION = "(?:初爻|二爻|三爻|四爻|五爻|上爻)";
    private static final Pattern POSITION_MATCH = Pattern.compile(POSITION);
    private static final String BOUNDARY = "(?=$|[\\s》」”』，,。、；:：！（(｜|）)])";
    private static final Pattern HEXAGRAM_ASSERTION = Pattern.compile(
            "(本卦|主卦|原卦|变卦|之卦)\\s*(?:为|是|[:：=])?\\s*[《「“『]?("
                    + CaseLookup.NAME + "|无变卦|静卦|无)(?:卦)?" + BOUNDARY);
    private static final Pattern MOTION_ASSERTION = Pattern.compile("(?:动爻|发动的爻)\\s*(?:为|是|有|[:：=])\\s*("
            + POSITION + "(?:\\s*[、和与,，]\\s*" + POSITION + ")*|无)" + BOUNDARY);
    private static final Pattern STATIC_ASSERTION = Pattern.compile("六爻(?:皆|均|全|俱)(?:安)?静|(?:本卦|此卦)(?:为|是)静卦");
    private static final Pattern LINE_ASSERTION = Pattern.compile(
            "(" + POSITION + ")\\s*(?:爻值)?\\s*(?:为|是|[:：=])\\s*(老阴|少阳|少阴|老阳|[6-9])");
    private static final Pattern FORWARD_ROLE = Pattern.compile("(" + POSITION + ")\\s*(?:持|为|是)\\s*(世|应)(?:爻)?" + BOUNDARY);
    private static final Pattern REVERSE_ROLE = Pattern.compile("(世|应)爻\\s*(?:在|为|是|[:：=])\\s*(" + POSITION + ")");
    private static final Pattern OTHER_HEXAGRAM = Pattern.compile(
            "(?:得|起出|变成|变为|卦为|取作|分析)\\s*[《「“『]?(" + CaseLookup.NAME + ")卦");

    private ChartGuard() {}

    static String verify(String response, Liuyao.Chart chart) throws IOException {
        String source = response.trim();
        if (source.startsWith("```") && source.endsWith("```")) {
            int newline = source.indexOf('\n');
            if (newline >= 0) source = source.substring(newline + 1, source.length() - 3).trim();
        }
        int lineEnd = source.indexOf('\n');
        if (lineEnd < 0 || !source.substring(0, lineEnd).trim().equals(chart.verificationLine())) throw mismatch();
        String body = source.substring(lineEnd + 1).trim();
        if (body.isEmpty()) throw mismatch();

        String plain = body.replace("*", "").replace("`", "");
        for (int mask = 0; mask < 64; mask++) {
            if (mask != chart.original && mask != chart.changed && plain.contains(Liuyao.name(mask))) throw mismatch();
        }
        Matcher assertion = HEXAGRAM_ASSERTION.matcher(plain);
        while (assertion.find()) {
            boolean changing = assertion.group(1).equals("变卦") || assertion.group(1).equals("之卦");
            if (!changing && assertion.group(2).equals("静卦") && !chart.hasChanges()) continue;
            int named = CaseLookup.maskForName(assertion.group(2));
            int expected = changing ? (chart.hasChanges() ? chart.changed : -1) : chart.original;
            if (named != expected) throw mismatch();
        }
        Matcher unrelated = OTHER_HEXAGRAM.matcher(plain);
        while (unrelated.find()) {
            int named = CaseLookup.maskForName(unrelated.group(1));
            if (named != chart.original && named != chart.changed) throw mismatch();
        }
        Matcher motion = MOTION_ASSERTION.matcher(plain);
        while (motion.find()) {
            int actual = chart.original ^ chart.changed;
            int described = 0;
            Matcher positions = POSITION_MATCH.matcher(motion.group(1));
            while (positions.find()) described |= 1 << position(positions.group());
            if (described != actual) throw mismatch();
        }
        if (chart.hasChanges() && STATIC_ASSERTION.matcher(plain).find()) throw mismatch();
        Matcher lines = LINE_ASSERTION.matcher(plain);
        while (lines.find()) {
            int value = chart.values[position(lines.group(1))];
            if (!Liuyao.VALUES[value - 6].equals(lines.group(2)) && !Integer.toString(value).equals(lines.group(2))) throw mismatch();
        }
        Matcher forward = FORWARD_ROLE.matcher(plain);
        while (forward.find()) if (!chart.role(position(forward.group(1))).equals(forward.group(2))) throw mismatch();
        Matcher reverse = REVERSE_ROLE.matcher(plain);
        while (reverse.find()) if (!chart.role(position(reverse.group(2))).equals(reverse.group(1))) throw mismatch();
        return body;
    }

    private static int position(String label) {
        for (int i = 0; i < Liuyao.POSITIONS.length; i++) if (Liuyao.POSITIONS[i].equals(label)) return i;
        throw new AssertionError(label);
    }

    private static IOException mismatch() {
        return new IOException("模型返回内容未通过卦象核对，请重试或换用模型。");
    }
}
