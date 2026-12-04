package cn.liuyao.pocket;

import android.content.Context;
import android.graphics.Typeface;

enum ReadingFont {
    SERIF("宋体（衬线）", "serif", "LiuyaoSerif.ttf"),
    SANS("黑体（无衬线）", "sans-serif", ""),
    KAI("文楷", "serif", "LiuyaoKai.ttf");

    final String label;
    final String systemFamily;
    final String asset;

    ReadingFont(String label, String systemFamily, String asset) {
        this.label = label;
        this.systemFamily = systemFamily;
        this.asset = asset;
    }

    static ReadingFont saved(String value) {
        for (ReadingFont font : values()) if (font.name().equals(value)) return font;
        return SERIF;
    }

    Typeface typeface(Context context) {
        if (asset.isEmpty()) return Typeface.create(systemFamily, Typeface.NORMAL);
        try { return Typeface.createFromAsset(context.getAssets(), asset); }
        catch (RuntimeException unavailable) { return Typeface.create(systemFamily, Typeface.NORMAL); }
    }

}
