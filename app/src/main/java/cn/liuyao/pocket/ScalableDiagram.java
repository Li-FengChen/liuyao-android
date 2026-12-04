package cn.liuyao.pocket;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class ScalableDiagram extends LinearLayout {
    static final String[] SIZES = {"小号", "中号", "大号"};
    static final int DEFAULT_SIZE = 1;
    private static final int JADE = 0xff275447;
    private static final int MUTED = 0xff62665b;
    private static final int[] SYMBOL_SIZE = {30, 43, 58};
    private final Typeface symbols;
    private final DiagramCatalog.Diagram diagram;
    private final LinearLayout glyphs;

    ScalableDiagram(Context context, DiagramCatalog.Diagram diagram, int size, Typeface symbols, boolean multipleImages, Runnable showOriginal) {
        super(context);
        this.diagram = diagram;
        this.symbols = symbols;
        setOrientation(VERTICAL);
        setPadding(dp(8), dp(9), dp(8), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xfff0f2e9);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0xffd8dfd2);
        setBackground(background);

        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setFillViewport(true);
        glyphs = new LinearLayout(context);
        glyphs.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        scroll.addView(glyphs, new HorizontalScrollView.LayoutParams(-2, -2));
        addView(scroll, new LayoutParams(-1, -2));
        setSymbolSize(size);

        LinearLayout footer = new LinearLayout(context);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        String status = diagram.glyphs().isEmpty() ? "原页未能确认卦象" : diagram.fragment() ? "原文爻符示例" : "";
        TextView note = label(status, 12, MUTED);
        footer.addView(note, new LayoutParams(0, -2, 1));
        TextView original = label(multipleImages ? "核对原页" : "核对原图", 12, JADE);
        original.setGravity(Gravity.CENTER);
        original.setMinHeight(dp(44));
        original.setPadding(dp(8), 0, dp(8), 0);
        original.setFocusable(true);
        original.setOnClickListener(view -> showOriginal.run());
        footer.addView(original, new LayoutParams(-2, -2));
        addView(footer, new LayoutParams(-1, -2));
    }

    static int index(int size) { return Math.max(0, Math.min(SIZES.length - 1, size)); }
    static int symbolSize(int size) { return SYMBOL_SIZE[index(size)]; }

    void setSymbolSize(int requested) {
        int size = index(requested);
        glyphs.removeAllViews();
        for (DiagramCatalog.Glyph glyph : diagram.glyphs()) {
            LinearLayout series = new LinearLayout(getContext());
            series.setOrientation(VERTICAL);
            series.setGravity(Gravity.CENTER_HORIZONTAL);
            series.setMinimumWidth(dp(symbolSize(size) + 22));
            series.setPadding(dp(10), dp(3), dp(10), dp(5));
            String caption = HexagramSymbols.caption(glyph, diagram.fragment());
            TextView symbol = label(HexagramSymbols.text(glyph, diagram.fragment()), symbolSize(size), JADE);
            symbol.setTypeface(symbols);
            symbol.setGravity(Gravity.CENTER);
            symbol.setTextIsSelectable(true);
            series.addView(symbol, new LayoutParams(-2, -2));
            if (!caption.isEmpty()) {
                TextView name = label(caption, 13, JADE);
                name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                name.setGravity(Gravity.CENTER);
                series.addView(name, new LayoutParams(-2, -2));
            }
            String moving = HexagramSymbols.moving(glyph);
            if (!moving.isEmpty()) series.addView(label(moving, 12, MUTED), new LayoutParams(-2, -2));
            glyphs.addView(series, new LayoutParams(-2, -2));
        }
    }

    private TextView label(String text, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
