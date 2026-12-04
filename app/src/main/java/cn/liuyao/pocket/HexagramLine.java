package cn.liuyao.pocket;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

final class HexagramLine extends View {
    private static final int INK = 0xff275447;
    private static final int ACTIVE = 0xff943e2c;
    private final boolean yang;
    private final boolean moving;
    private final float scale;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

    HexagramLine(Context context, boolean yang, boolean moving) { this(context, yang, moving, 1); }

    HexagramLine(Context context, boolean yang, boolean moving, float scale) {
        super(context);
        this.yang = yang;
        this.moving = moving;
        this.scale = scale;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        draw(canvas, pen, 0, getHeight() / 2f, getWidth(), scale * getResources().getDisplayMetrics().density, yang, moving);
    }

    static void draw(Canvas canvas, Paint pen, float start, float center, float width, float unit, boolean yang, boolean moving) {
        float end = start + width - 17 * unit;
        pen.setColor(moving ? ACTIVE : INK);
        float thickness = 2 * unit;
        if (yang) bar(canvas, pen, start, end, center, thickness, unit);
        else {
            float half = (start + end) / 2f;
            bar(canvas, pen, start, half - 4 * unit, center, thickness, unit);
            bar(canvas, pen, half + 4 * unit, end, center, thickness, unit);
        }
        if (!moving) return;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.4f * unit);
        float symbol = end + 8 * unit;
        float radius = 3 * unit;
        if (yang) canvas.drawCircle(symbol, center, radius, pen);
        else {
            canvas.drawLine(symbol - radius, center - radius, symbol + radius, center + radius, pen);
            canvas.drawLine(symbol - radius, center + radius, symbol + radius, center - radius, pen);
        }
        pen.setStyle(Paint.Style.FILL);
    }

    private static void bar(Canvas canvas, Paint pen, float start, float end, float center, float thickness, float radius) {
        canvas.drawRoundRect(start, center - thickness, end, center + thickness, radius, radius, pen);
    }
}
