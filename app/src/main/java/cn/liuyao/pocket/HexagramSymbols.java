package cn.liuyao.pocket;

import java.util.List;

final class HexagramSymbols {
    private static final char FIRST = '䷀';
    private static final char LAST = '䷿';
    private static final String TRIGRAMS = "☷☳☵☱☶☲☴☰";
    private static final String TRIGRAM_NAMES = "坤震坎兑艮离巽乾";
    private static final int[] MASKS = new int[64];

    static {
        for (int i = 0; i < 64; i++) MASKS[Liuyao.hexagramNumber(i) - 1] = i;
    }

    private HexagramSymbols() {}

    static char hexagram(int mask) { return (char) (FIRST + Liuyao.hexagramNumber(mask) - 1); }

    static int mask(char symbol) { return isHexagram(symbol) ? MASKS[symbol - FIRST] : -1; }

    static boolean isHexagram(char symbol) { return symbol >= FIRST && symbol <= LAST; }

    static boolean isSymbol(char symbol) { return isHexagram(symbol) || TRIGRAMS.indexOf(symbol) >= 0 || symbol == '⚊' || symbol == '⚋'; }

    static int strokeMask(List<DiagramCatalog.Stroke> strokes) {
        int mask = 0;
        for (DiagramCatalog.Stroke stroke : strokes) mask = (mask << 1) | (stroke.yang() ? 1 : 0);
        return mask;
    }

    static String text(DiagramCatalog.Glyph glyph, boolean fragment) {
        List<DiagramCatalog.Stroke> strokes = glyph.strokes();
        if (!fragment && strokes.size() == 6) return Character.toString(hexagram(strokeMask(strokes)));
        if (!fragment && strokes.size() == 3) return Character.toString(TRIGRAMS.charAt(strokeMask(strokes)));
        StringBuilder symbols = new StringBuilder();
        for (DiagramCatalog.Stroke stroke : strokes) {
            if (symbols.length() > 0) symbols.append(' ');
            symbols.append(stroke.yang() ? '⚊' : '⚋');
            if (stroke.moving()) symbols.append(stroke.yang() ? '○' : '×');
        }
        return symbols.toString();
    }

    static String caption(DiagramCatalog.Glyph glyph, boolean fragment) {
        if (!glyph.name().isEmpty() || fragment) return glyph.name();
        List<DiagramCatalog.Stroke> strokes = glyph.strokes();
        if (strokes.size() == 6) return Liuyao.name(strokeMask(strokes));
        if (strokes.size() == 3) return TRIGRAM_NAMES.charAt(strokeMask(strokes)) + "卦";
        return "";
    }

    static String moving(DiagramCatalog.Glyph glyph) {
        if (glyph.strokes().size() != 6) return "";
        StringBuilder moving = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            if (!glyph.strokes().get(5 - i).moving()) continue;
            if (moving.length() > 0) moving.append('、');
            moving.append(Liuyao.POSITIONS[i]);
        }
        return moving.length() == 0 ? "" : "动爻 " + moving;
    }
}
