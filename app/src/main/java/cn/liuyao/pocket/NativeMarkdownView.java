package cn.liuyao.pocket;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.Html;
import android.text.Layout;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.SpannableStringBuilder;
import android.text.method.LinkMovementMethod;
import android.text.style.BulletSpan;
import android.text.style.ClickableSpan;
import android.text.style.LineHeightSpan;
import android.text.style.MetricAffectingSpan;
import android.text.style.QuoteSpan;
import android.text.style.URLSpan;
import android.util.Base64;
import android.util.TypedValue;
import android.os.Build;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NativeMarkdownView extends ScrollView {
    private static final int INK = 0xff252d28;
    private static final int JADE = 0xff245546;
    private static final int EDGE = 0xffdfd6c5;
    private static final int PAPER = 0xfffffcf5;
    private static final int MIST = 0xffe8eee4;
    private static final Pattern BLOCK = Pattern.compile("(?s)<div class=\"table-scroll\">(<table>.*?</table>)</div>"
            + "|<pre><code[^>]*>(.*?)</code></pre>|<hr\\s*/?>|<h([1-6])(?: id=\"([^\"]+)\")?>(.*?)</h[1-6]>"
            + "|<p>\\s*<img src=\"(" + Pattern.quote(MarkdownPage.PICTURE_URL) + "[^\"]+)\" alt=\"([^\"]*)\"[^>]*>\\s*</p>"
            + "|<p>\\s*([䷀-䷿☰-☷⚊⚋])\\s*</p>");
    private static final Pattern ROW = Pattern.compile("(?s)<tr>(.*?)</tr>");
    private static final Pattern CELL = Pattern.compile("(?s)<(th|td)[^>]*>(.*?)</(?:th|td)>");
    private static final Pattern LIST = Pattern.compile("</?(?:ul|ol)(?: [^>]*)?>|</?li>");

    private record FixedLineHeight(int height) implements LineHeightSpan {
        @Override public void chooseHeight(CharSequence text, int start, int end, int spanStart, int vertical,
                                           Paint.FontMetricsInt metrics) {
            metrics.ascent = -Math.round(height * .75f);
            metrics.descent = height + metrics.ascent;
            metrics.top = metrics.ascent;
            metrics.bottom = metrics.descent;
        }
    }
    private static final class GlyphTypeface extends MetricAffectingSpan {
        private final Typeface font;
        GlyphTypeface(Typeface font) { this.font = font; }
        @Override public void updateDrawState(TextPaint paint) { paint.setTypeface(font); }
        @Override public void updateMeasureState(TextPaint paint) { paint.setTypeface(font); }
    }
    private final Map<String, View> anchors = new HashMap<>();
    private final LinearLayout content;
    private final Consumer<String> follow;
    private final List<TextView> prose = new ArrayList<>();
    private final List<ScalableDiagram> diagrams = new ArrayList<>();
    private final List<TextView> standaloneSymbols = new ArrayList<>();
    private final Map<String, Integer> diagramOccurrences = new HashMap<>();
    private Map<Integer, DiagramCatalog.Panel> panels = Map.of();
    private DiagramCatalog diagramCatalog;
    private Knowledge.Note diagramNote;
    private int diagramSize = ScalableDiagram.DEFAULT_SIZE;
    private Typeface typeface;
    private Typeface symbolTypeface;

    NativeMarkdownView(Context context, Consumer<String> follow, Typeface typeface) {
        super(context);
        this.follow = follow;
        this.typeface = typeface;
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(17), dp(9), dp(17), dp(17));
        setBackgroundColor(PAPER);
        addView(content, new ScrollView.LayoutParams(-1, -2));
    }

    void setReadingMargins(int sides, int top, int bottom) {
        content.setPadding(dp(sides), dp(top), dp(sides), dp(bottom));
    }

    void setReadingTypeface(Typeface font) {
        preserveReadingPosition(() -> {
            typeface = font;
            for (TextView text : prose) {
                int style = text.getTypeface() == null ? Typeface.NORMAL : text.getTypeface().getStyle();
                text.setTypeface(typeface, style);
            }
        });
    }

    void diagramSource(DiagramCatalog catalog, Knowledge.Note note) {
        diagramCatalog = catalog;
        diagramNote = note;
        panels = catalog.panels(note);
    }

    void setDiagramSize(int requested) {
        diagramSize = ScalableDiagram.index(requested);
        if (hasDiagrams()) preserveReadingPosition(() -> {
            for (ScalableDiagram diagram : diagrams) diagram.setSymbolSize(diagramSize);
            for (TextView text : standaloneSymbols) sizeStandalone(text);
        });
    }

    boolean hasDiagrams() { return !diagrams.isEmpty() || !standaloneSymbols.isEmpty(); }

    private void preserveReadingPosition(Runnable update) {
        int top = getScrollY();
        View first = null;
        int character = -1;
        int lineInset = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            View block = content.getChildAt(i);
            if (block.getBottom() <= top) continue;
            first = block;
            if (block instanceof TextView text && text.getLayout() != null) {
                Layout lines = text.getLayout();
                int vertical = top - block.getTop() - text.getTotalPaddingTop();
                int line = lines.getLineForVertical(vertical);
                character = lines.getLineStart(line);
                lineInset = vertical - lines.getLineTop(line);
            }
            break;
        }
        View anchor = first;
        int offset = character;
        int inside = first == null ? 0 : top - first.getTop();
        int inset = lineInset;
        update.run();
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                if (anchor == null || top == 0 || anchor.getParent() != content) return true;
                int y = anchor.getTop() + inside;
                if (offset >= 0 && anchor instanceof TextView text && text.getLayout() != null) {
                    Layout lines = text.getLayout();
                    y = anchor.getTop() + text.getTotalPaddingTop() + lines.getLineTop(lines.getLineForOffset(offset)) + inset;
                }
                scrollTo(0, y);
                return true;
            }
        });
    }

    private void clear() {
        content.removeAllViews();
        anchors.clear();
        prose.clear();
        diagrams.clear();
        standaloneSymbols.clear();
        diagramOccurrences.clear();
        scrollTo(0, 0);
    }

    void showPlain(String body) {
        clear();
        TextView text = label(body);
        text.setTextIsSelectable(true);
        content.addView(text, new LinearLayout.LayoutParams(-1, -2));
    }

    void show(String html, String heading) {
        show(html, heading, null);
    }

    void show(String html, String heading, BiFunction<String, Integer, View> headingAction) {
        clear();
        Matcher blocks = BLOCK.matcher(html);
        int offset = 0;
        int headingIndex = 0;
        while (blocks.find()) {
            paragraph(html.substring(offset, blocks.start()));
            if (blocks.group(1) != null) addBlock(table(blocks.group(1)));
            else if (blocks.group(2) != null) addBlock(code(blocks.group(2)));
            else if (blocks.group(3) != null) {
                TextView label = formatted(blocks.group(5));
                label.setTextSize(switch (blocks.group(3)) { case "1" -> 23; case "2" -> 20; default -> 17; });
                label.setTypeface(typeface, Typeface.BOLD);
                spaceLines(label);
                label.setTextColor(JADE);
                label.setPadding(0, dp(12), 0, dp(7));
                if (Build.VERSION.SDK_INT >= 28) label.setAccessibilityHeading(true);
                View action = headingAction == null ? null : headingAction.apply(label.getText().toString(), headingIndex);
                headingIndex++;
                View anchor = label;
                if (action != null) {
                    LinearLayout row = new LinearLayout(getContext());
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
                    LinearLayout.LayoutParams trailing = new LinearLayout.LayoutParams(-2, -2);
                    trailing.leftMargin = dp(7);
                    row.addView(action, trailing);
                    anchor = row;
                }
                content.addView(anchor, new LinearLayout.LayoutParams(-1, -2));
                if (blocks.group(4) != null) anchors.put(unescape(blocks.group(4)), anchor);
            } else if (blocks.group(6) != null) {
                Uri location = Uri.parse(unescape(blocks.group(6)));
                String path = location.getQueryParameter("id");
                String rawLine = location.getQueryParameter("line");
                DiagramCatalog.Panel panel = rawLine == null ? null : panels.get(Integer.parseInt(rawLine));
                if (panel == null || panel.diagram() != null) addBlock(symbolDiagram(path, unescape(blocks.group(7)), panel));
            } else if (blocks.group(8) != null) {
                TextView symbol = label(blocks.group(8));
                symbol.setTextIsSelectable(true);
                addBlock(symbol);
            } else {
                View rule = new View(getContext());
                rule.setBackgroundColor(EDGE);
                LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(1));
                line.setMargins(0, dp(9), 0, dp(9));
                content.addView(rule, line);
            }
            offset = blocks.end();
        }
        paragraph(html.substring(offset));
        jump(heading);
    }

    void jump(String heading) {
        View target = anchors.get(heading);
        if (target == null) return;
        if (target.isLaidOut() && !isLayoutRequested()) {
            smoothScrollTo(0, target.getTop());
            return;
        }
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                if (target.getParent() == content) scrollTo(0, target.getTop());
                return true;
            }
        });
    }

    private TextView paragraph(String html) {
        if (html.trim().isEmpty()) return null;
        TextView text = formatted(html);
        content.addView(text, new LinearLayout.LayoutParams(-1, -2));
        return text;
    }

    private TextView formatted(String html) {
        String normalized = numberedLists(html).replace("<code>", "<tt>").replace("</code>", "</tt>")
                .replace("<del>", "<s>").replace("</del>", "</s>")
                .replaceAll("<input\\b(?=[^>]*\\bchecked\\b)[^>]*>", "☑ ")
                .replaceAll("<input\\b[^>]*>", "☐ ");
        SpannableStringBuilder styled = new SpannableStringBuilder(Html.fromHtml(normalized,
                Html.FROM_HTML_MODE_COMPACT, this::embeddedImage, null));
        while (styled.length() > 0 && styled.charAt(styled.length() - 1) == '\n') {
            styled.delete(styled.length() - 1, styled.length());
        }
        for (BulletSpan bullet : styled.getSpans(0, styled.length(), BulletSpan.class)) {
            styled.setSpan(new BulletSpan(dp(9), JADE), styled.getSpanStart(bullet), styled.getSpanEnd(bullet), styled.getSpanFlags(bullet));
            styled.removeSpan(bullet);
        }
        for (QuoteSpan quote : styled.getSpans(0, styled.length(), QuoteSpan.class)) {
            styled.setSpan(new QuoteSpan(0xff88a494), styled.getSpanStart(quote), styled.getSpanEnd(quote), styled.getSpanFlags(quote));
            styled.removeSpan(quote);
        }
        for (URLSpan link : styled.getSpans(0, styled.length(), URLSpan.class)) {
            int start = styled.getSpanStart(link);
            int end = styled.getSpanEnd(link);
            int flags = styled.getSpanFlags(link);
            styled.removeSpan(link);
            styled.setSpan(new ClickableSpan() {
                @Override public void onClick(View view) {
                    String url = link.getURL();
                    if (url.startsWith("#")) jump(android.net.Uri.decode(url.substring(1)));
                    else follow.accept(url);
                }
            }, start, end, flags);
        }
        TextView text = label(styled);
        text.setTextIsSelectable(true);
        text.setMovementMethod(LinkMovementMethod.getInstance());
        text.setLinkTextColor(JADE);
        text.setPadding(0, dp(4), 0, dp(4));
        return text;
    }

    private View table(String html) {
        TableLayout table = new TableLayout(getContext());
        table.setBackgroundColor(EDGE);
        Matcher rows = ROW.matcher(html);
        while (rows.find()) {
            TableRow row = new TableRow(getContext());
            Matcher cells = CELL.matcher(rows.group(1));
            while (cells.find()) {
                TextView cell = formatted(cells.group(2));
                boolean header = cells.group(1).equals("th");
                cell.setPadding(dp(9), dp(5), dp(9), dp(5));
                cell.setBackgroundColor(header ? MIST : PAPER);
                if (header) {
                    cell.setTypeface(typeface, Typeface.BOLD);
                    spaceLines(cell);
                }
                TableRow.LayoutParams size = new TableRow.LayoutParams(dp(136), -1);
                size.setMargins(dp(1), dp(1), 0, 0);
                row.addView(cell, size);
            }
            table.addView(row);
        }
        return horizontal(table);
    }

    private View code(String html) {
        TextView code = label(unescape(html));
        prose.remove(code);
        code.setTypeface(Typeface.MONOSPACE);
        spaceLines(code);
        code.setTextIsSelectable(true);
        code.setPadding(dp(10), dp(6), dp(10), dp(6));
        code.setBackgroundColor(0xffeee8dc);
        return horizontal(code);
    }

    private View symbolDiagram(String path, String alt, DiagramCatalog.Panel panel) {
        if (diagramCatalog == null) return label(alt);
        int occurrence = diagramOccurrences.getOrDefault(path, 0);
        diagramOccurrences.put(path, occurrence + 1);
        DiagramCatalog.Diagram diagram = panel == null ? diagramCatalog.diagram(path, diagramNote, occurrence) : panel.diagram();
        List<String> sources = panel == null ? List.of(path) : panel.sources();
        ScalableDiagram block = new ScalableDiagram(getContext(), diagram, diagramSize, symbolFont(), sources.size() > 1, () -> {
                    ScrollView pane = new ScrollView(getContext());
                    LinearLayout pages = new LinearLayout(getContext());
                    pages.setOrientation(LinearLayout.VERTICAL);
                    for (String image : sources) {
                        pages.addView(originalPicture(image, alt), new LinearLayout.LayoutParams(-1, -2));
                    }
                    pane.addView(pages, new ScrollView.LayoutParams(-1, -2));
                    new AlertDialog.Builder(getContext()).setTitle("卦象原图").setView(pane)
                            .setPositiveButton("关闭", null).show();
                });
        diagrams.add(block);
        return block;
    }

    private View originalPicture(String path, String alt) {
        if (MarkdownPage.isPicture(path)) {
            String asset = "knowledge-images/" + path;
            BitmapFactory.Options sizing = new BitmapFactory.Options();
            sizing.inJustDecodeBounds = true;
            try {
                try (InputStream input = getContext().getAssets().open(asset)) {
                    BitmapFactory.decodeStream(input, null, sizing);
                }
                sizing.inJustDecodeBounds = false;
                sizing.inSampleSize = Math.max(1, Math.max(sizing.outWidth, sizing.outHeight) / 1400);
                try (InputStream input = getContext().getAssets().open(asset)) {
                    Bitmap picture = BitmapFactory.decodeStream(input, null, sizing);
                    if (picture != null) {
                        ImageView figure = new ImageView(getContext());
                        figure.setImageBitmap(picture);
                        figure.setAdjustViewBounds(true);
                        figure.setContentDescription(alt);
                        return figure;
                    }
                }
            } catch (IOException unavailable) {
                android.util.Log.w("Liuyao", "Unable to open original diagram " + path, unavailable);
            }
        }
        return label(alt.isEmpty() ? "卦图暂无法显示" : alt);
    }

    private Drawable embeddedImage(String source) {
        if (source == null || !source.startsWith("data:image/")) return null;
        try {
            byte[] data = Base64.decode(source.substring(source.indexOf(',') + 1), Base64.DEFAULT);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, options);
            options.inJustDecodeBounds = false;
            options.inSampleSize = Math.max(1, Math.max(options.outWidth, options.outHeight) / 768);
            Bitmap image = BitmapFactory.decodeByteArray(data, 0, data.length, options);
            if (image == null) return null;
            BitmapDrawable drawable = new BitmapDrawable(getResources(), image);
            int width = Math.min(dp(270), image.getWidth());
            drawable.setBounds(0, 0, width, Math.round(width * (image.getHeight() / (float) image.getWidth())));
            return drawable;
        } catch (IllegalArgumentException invalidImage) { return null; }
    }

    private static String numberedLists(String html) {
        Matcher tags = LIST.matcher(html);
        ArrayDeque<Integer> numbers = new ArrayDeque<>();
        StringBuffer result = new StringBuffer();
        while (tags.find()) {
            String tag = tags.group();
            String replacement = tag;
            if (tag.startsWith("<ol")) {
                Matcher start = Pattern.compile("start=\"(\\d+)\"").matcher(tag);
                numbers.push(start.find() ? Integer.parseInt(start.group(1)) : 1);
                replacement = "";
            } else if (tag.startsWith("<ul")) numbers.push(0);
            else if (tag.equals("</ol>") || tag.equals("</ul>")) {
                if (!numbers.isEmpty()) numbers.pop();
                if (tag.equals("</ol>")) replacement = "";
            } else if (!numbers.isEmpty() && numbers.peek() > 0) {
                replacement = "</div>";
                if (tag.equals("<li>")) {
                    int number = numbers.pop();
                    numbers.push(number + 1);
                    replacement = "<div>" + number + ". ";
                }
            }
            tags.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        return tags.appendTail(result).toString();
    }

    private static String unescape(String html) {
        return html.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
    }

    private HorizontalScrollView horizontal(View contentView) {
        HorizontalScrollView horizontal = new HorizontalScrollView(getContext());
        horizontal.addView(contentView, new HorizontalScrollView.LayoutParams(-2, -2));
        return horizontal;
    }

    private void addBlock(View block) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.setMargins(0, dp(5), 0, dp(7));
        content.addView(block, size);
    }

    private TextView label(CharSequence value) {
        TextView text = new TextView(getContext());
        text.setTypeface(typeface);
        SpannableStringBuilder styled = null;
        for (int i = 0; i < value.length(); i++) {
            if (!HexagramSymbols.isSymbol(value.charAt(i))) continue;
            if (styled == null) styled = new SpannableStringBuilder(value);
            styled.setSpan(new GlyphTypeface(symbolFont()), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        text.setText(styled == null ? value : styled);
        text.setTextSize(16);
        text.setTextColor(INK);
        spaceLines(text);
        String standalone = styled == null ? "" : styled.toString().trim();
        if (standalone.length() == 1 && HexagramSymbols.isSymbol(standalone.charAt(0))) {
            standaloneSymbols.add(text);
            sizeStandalone(text);
        }
        prose.add(text);
        return text;
    }

    private Typeface symbolFont() {
        if (symbolTypeface == null) symbolTypeface = ReadingFont.KAI.typeface(getContext());
        return symbolTypeface;
    }

    private void sizeStandalone(TextView text) {
        text.setTextSize(ScalableDiagram.symbolSize(diagramSize));
        spaceLines(text);
    }

    static void spaceLines(TextView text) {
        text.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 28) text.setFallbackLineSpacing(false);
        text.setLineSpacing(0, 1);
        if (text.length() == 0) return;
        float minimum = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 27, text.getResources().getDisplayMetrics());
        int height = Math.round(Math.max(minimum, text.getTextSize() * 1.55f));
        SpannableStringBuilder lines = new SpannableStringBuilder(text.getText());
        for (FixedLineHeight previous : lines.getSpans(0, lines.length(), FixedLineHeight.class)) lines.removeSpan(previous);
        lines.setSpan(new FixedLineHeight(height), 0, lines.length(), Spanned.SPAN_PARAGRAPH);
        text.setText(lines);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
