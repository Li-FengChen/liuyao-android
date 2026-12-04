package cn.liuyao.pocket;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

final class ChartImage {
    static final String ALBUM = "六爻随身";
    private static final int WIDTH = 1440;
    private static final int MARGIN = 72;
    private static final int INSET = 46;
    private static final int LEFT = MARGIN + INSET;
    private static final int CONTENT = WIDTH - 2 * LEFT;
    private static final int GAP = 32;
    private static final int TABLE_HEADING = 92;
    private static final int PAPER = 0xfff6f1e7;
    private static final int SURFACE = 0xfffffcf5;
    private static final int JADE = 0xff15352f;
    private static final int GOLD = 0xffe6c790;
    private static final int INK = 0xff252d28;
    private static final int MUTED = 0xff53594f;
    private static final int EDGE = 0xffdfd6c5;
    private static final int ACTIVE = 0xff943e2c;
    private static final String MIME_TYPE = "image/png";
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private ChartImage() {}

    static void save(Context context, AppStorage.Saved record, Liuyao.Chart chart, Typeface heading) throws IOException {
        String name = "六爻排盘_" + Liuyao.name(chart.original) + "_" + record.time().format(FILE_DATE)
                + "_" + UUID.randomUUID().toString().substring(0, 8) + ".png";
        Bitmap image = render(record, chart, heading);
        try {
            if (Build.VERSION.SDK_INT >= 29) saveToMediaStore(context.getContentResolver(), name, image);
            else saveToLegacyAlbum(context, name, image);
        } finally {
            image.recycle();
        }
    }

    private static void saveToMediaStore(ContentResolver resolver, String name, Bitmap image) throws IOException {
        ContentValues entry = new ContentValues();
        entry.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        entry.put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE);
        entry.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM);
        entry.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri location = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), entry);
        if (location == null) throw new IOException("无法在相册创建图片");
        boolean published = false;
        try {
            try (OutputStream output = resolver.openOutputStream(location, "w")) {
                if (output == null) throw new IOException("无法写入相册");
                writePng(image, output);
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(location, ready, null, null) != 1) throw new IOException("无法将图片加入相册");
            published = true;
        } finally {
            if (!published) resolver.delete(location, null, null);
        }
    }

    private static void saveToLegacyAlbum(Context context, String name, Bitmap image) throws IOException {
        File pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
        File album = new File(pictures, ALBUM);
        if (!album.isDirectory() && !album.mkdirs()) throw new IOException("无法在公共图片目录创建「" + ALBUM + "」相册");
        File target = new File(album, name);
        File pending = File.createTempFile(".liuyao-", ".tmp", album);
        try {
            try (OutputStream output = new FileOutputStream(pending)) { writePng(image, output); }
            if (!pending.renameTo(target)) throw new IOException("无法将图片移入相册");
        } finally {
            if (pending.exists()) pending.delete();
        }
        MediaScannerConnection.scanFile(context, new String[]{target.getAbsolutePath()}, new String[]{MIME_TYPE}, null);
    }

    private static void writePng(Bitmap image, OutputStream output) throws IOException {
        if (!image.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("PNG 图片写入失败");
    }

    private record LineRow(StaticLayout original, StaticLayout changed, int height) {}

    private static Bitmap render(AppStorage.Saved record, Liuyao.Chart chart, Typeface heading) {
        boolean movingChart = chart.hasChanges();
        int leftColumn = LEFT + 225;
        int rightColumn = LEFT + 735;
        String topic = record.topic().label;
        if (record.gender() != OfflineReading.Gender.UNSPECIFIED) topic += "  ·  占问者 " + record.gender().label;
        String question = record.visibleQuestion().replaceAll("[\\s\\p{Z}]+", " ").trim();
        String inquiry = question.isEmpty() ? topic : topic + "\n" + question;
        StaticLayout questionText = paragraph(inquiry, CONTENT, 40, INK);
        StaticLayout calendar = paragraph(chart.castTime.summary(), CONTENT, 40, INK);
        StaticLayout description = paragraph(chart.description(), CONTENT, 39, INK);
        int tableHeight = TABLE_HEADING + 25;

        LineRow[] rows = new LineRow[chart.values.length];
        for (int i = 0; i < rows.length; i++) {
            boolean moving = Liuyao.moving(chart.values[i]);
            String role = chart.role(i);
            String originalLine = chart.lines[i].description()
                    + (role.isEmpty() ? "" : "  ·  " + role + "爻") + "\n"
                    + chart.values[i] + " " + Liuyao.VALUES[chart.values[i] - 6] + (moving ? "  ·  动爻" : "");
            String marks = chart.calendarMarks(chart.lines[i]);
            if (!marks.isEmpty()) originalLine += "\n" + marks;
            if (chart.hidden[i] != null) originalLine += "\n伏神 " + chart.hidden[i].description();
            StaticLayout original = paragraph(originalLine, movingChart ? 477 : CONTENT - 225, 37, INK);
            StaticLayout changed = null;
            if (movingChart) {
                String changedLine = chart.changes[i].description();
                String changedMarks = chart.calendarMarks(chart.changes[i]);
                if (!changedMarks.isEmpty()) changedLine += "\n" + changedMarks;
                changed = paragraph(changedLine, CONTENT - 735, 37, INK);
            }
            int textHeight = Math.max(original.getHeight(), changed == null ? 0 : changed.getHeight());
            rows[i] = new LineRow(original, changed, 92 + textHeight);
            tableHeight += rows[i].height();
        }

        int height = 334 + GAP * 4 + boxHeight(questionText) + boxHeight(calendar) + boxHeight(description) + tableHeight;
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, height + MARGIN * 2, Bitmap.Config.ARGB_8888);
        bitmap.setHasAlpha(false);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(PAPER);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        int y = MARGIN;
        panel(canvas, pen, y, 334, JADE);
        text(canvas, pen, "六爻排盘", LEFT, y + 68, 38, GOLD, heading);
        text(canvas, pen, "本卦", LEFT, y + 139, 35, GOLD, Typeface.DEFAULT);
        text(canvas, pen, Liuyao.name(chart.original), LEFT, y + 232, 81, Color.WHITE, heading);
        text(canvas, pen, chart.placement.label(), LEFT, y + 291, 36, GOLD, Typeface.DEFAULT);
        int secondary = LEFT + 650;
        text(canvas, pen, movingChart ? "变卦" : "卦象", secondary, y + 139, 35, GOLD, Typeface.DEFAULT);
        text(canvas, pen, movingChart ? Liuyao.name(chart.changed) : "六爻皆静", secondary, y + 232, 76, Color.WHITE, heading);
        y += 334 + GAP;
        y = section(canvas, pen, heading, y, "占问", questionText) + GAP;
        y = section(canvas, pen, heading, y, "起卦时间", calendar) + GAP;

        panel(canvas, pen, y, tableHeight, SURFACE);
        text(canvas, pen, "爻位／六神", LEFT, y + 61, 33, MUTED, Typeface.DEFAULT);
        text(canvas, pen, "本卦六爻", leftColumn, y + 61, 36, JADE, heading);
        if (movingChart) text(canvas, pen, "变卦六爻", rightColumn, y + 61, 36, JADE, heading);
        y += TABLE_HEADING;
        for (int i = rows.length - 1; i >= 0; i--) {
            LineRow row = rows[i];
            pen.setColor(EDGE);
            canvas.drawRect(LEFT, y, WIDTH - LEFT, y + 2, pen);
            text(canvas, pen, Liuyao.POSITIONS[i], LEFT, y + 58, 40, JADE, heading);
            text(canvas, pen, chart.spirit(i), LEFT, y + 109, 35, MUTED, Typeface.DEFAULT);
            boolean moving = Liuyao.moving(chart.values[i]);
            HexagramLine.draw(canvas, pen, leftColumn, y + 46, 226, 3.2f, Liuyao.yang(chart.values[i]), moving);
            drawParagraph(canvas, row.original(), leftColumn, y + 74);
            if (row.changed() != null) {
                HexagramLine.draw(canvas, pen, rightColumn, y + 46, 226, 3.2f, (chart.changed & (1 << i)) != 0, false);
                drawParagraph(canvas, row.changed(), rightColumn, y + 74);
            }
            if (moving) {
                pen.setColor(ACTIVE);
                canvas.drawRoundRect(MARGIN + 17, y + 28, MARGIN + 23, y + 70, 3, 3, pen);
            }
            y += row.height();
        }
        section(canvas, pen, heading, y + 25 + GAP, "卦象文字描述", description);
        return bitmap;
    }

    private static int boxHeight(StaticLayout layout) { return 121 + layout.getHeight(); }

    private static int section(Canvas canvas, Paint pen, Typeface headings, int top, String title, StaticLayout layout) {
        int height = boxHeight(layout);
        panel(canvas, pen, top, height, SURFACE);
        text(canvas, pen, title, LEFT, top + 63, 43, JADE, headings);
        drawParagraph(canvas, layout, LEFT, top + 88);
        return top + height;
    }

    private static void panel(Canvas canvas, Paint pen, int y, int height, int fill) {
        pen.setColor(fill);
        canvas.drawRoundRect(MARGIN, y, WIDTH - MARGIN, y + height, 30, 30, pen);
    }

    private static StaticLayout paragraph(String value, int width, int size, int color) {
        TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        pen.setTextSize(size);
        pen.setColor(color);
        pen.setTypeface(Typeface.DEFAULT);
        return StaticLayout.Builder.obtain(value, 0, value.length(), pen, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(9, 1f).build();
    }

    private static void drawParagraph(Canvas canvas, StaticLayout layout, int x, int y) {
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }

    private static void text(Canvas canvas, Paint pen, String value, int x, int baseline, int size, int color, Typeface font) {
        pen.setTypeface(font);
        pen.setTextSize(size);
        pen.setColor(color);
        canvas.drawText(value, x, baseline, pen);
    }
}
