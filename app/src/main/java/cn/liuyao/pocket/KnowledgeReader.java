package cn.liuyao.pocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayDeque;
import java.util.function.Consumer;

final class KnowledgeReader {
    private static final String DIAGRAM_SIZE = "knowledge-diagram-size";
    private static final int PAPER = 0xfffffcf5;
    private static final int INK = 0xff243f36;
    private static final int MUTED = 0xff62665b;
    private static final int EDGE = 0xffe4dbcb;

    private record Location(Knowledge.Note note, int scroll, int sourceLine, String marker) {}

    private final Activity activity;
    private final Knowledge knowledge;
    private final DiagramCatalog diagrams;
    private final SharedPreferences settings;
    private final Consumer<Knowledge.Note> removeNote;
    private final Consumer<Consumer<Typeface>> chooseFont;
    private final ArrayDeque<Location> history = new ArrayDeque<>();
    private final NativeMarkdownView content;
    private Dialog dialog;
    private TextView title;
    private TextView breadcrumb;
    private TextView previous;
    private TextView remove;
    private TextView diagramSize;
    private Knowledge.Note current;
    private int currentSourceLine = -1;
    private String currentMarker = "";

    KnowledgeReader(Activity activity, Knowledge knowledge, DiagramCatalog diagrams, SharedPreferences settings,
                    Consumer<Knowledge.Note> removeNote, Typeface typeface, Consumer<Consumer<Typeface>> chooseFont) {
        this.activity = activity;
        this.knowledge = knowledge;
        this.diagrams = diagrams;
        this.settings = settings;
        this.removeNote = removeNote;
        this.chooseFont = chooseFont;
        content = new NativeMarkdownView(activity, url -> follow(Uri.parse(url)), typeface);
        content.setDiagramSize(diagramSize());
        content.setReadingMargins(23, 11, 28);
    }

    void show(Knowledge.Note note) {
        show(note, -1);
    }

    void show(Knowledge.Note note, int caseLine) {
        show(note, caseLine, MarkdownPage.CASE_HEADING);
    }

    void show(Knowledge.Note note, int sourceLine, String marker) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(PAPER);
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(16), dp(8), dp(16), dp(8));
        toolbar.addView(button("关闭", () -> dialog.dismiss()));
        View space = new View(activity);
        toolbar.addView(space, new LinearLayout.LayoutParams(0, 1, 1));
        previous = button("上一篇", this::back);
        toolbar.addView(previous);
        diagramSize = button("卦象大小", this::chooseDiagramSize);
        toolbar.addView(diagramSize);
        toolbar.addView(button("字体", () -> chooseFont.accept(content::setReadingTypeface)));
        layout.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        addDivider(layout);

        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setPadding(dp(23), dp(14), dp(23), dp(12));
        breadcrumb = label(12, MUTED);
        breadcrumb.setMaxLines(1);
        breadcrumb.setEllipsize(TextUtils.TruncateAt.END);
        heading.addView(breadcrumb, new LinearLayout.LayoutParams(-1, -2));
        title = label(20, INK);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        heading.addView(title, new LinearLayout.LayoutParams(-1, -2));
        layout.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        addDivider(layout);
        layout.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        remove = button("移除导入", () -> {
            dialog.dismiss();
            removeNote.accept(current);
        });
        layout.addView(remove, new LinearLayout.LayoutParams(-1, -2));

        dialog = new Dialog(activity, activity.getApplicationInfo().theme) {
            @Override public void onBackPressed() { back(); }
        };
        dialog.setContentView(layout);
        showNote(note, sourceLine < 0 ? "" : marker, 0, sourceLine, marker);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(-1, -1);
            window.setStatusBarColor(INK);
            window.setNavigationBarColor(PAPER);
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    private void addDivider(LinearLayout group) {
        View divider = new View(activity);
        divider.setBackgroundColor(EDGE);
        group.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private TextView label(int size, int color) {
        TextView view = new TextView(activity);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private TextView button(String label, Runnable click) {
        TextView view = label(14, INK);
        view.setText(label);
        view.setGravity(Gravity.CENTER);
        view.setMinWidth(dp(53));
        view.setMinHeight(dp(44));
        view.setPadding(dp(8), 0, dp(8), 0);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(12));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23245446), null, mask));
        view.setFocusable(true);
        view.setOnClickListener(ignored -> click.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        return view;
    }

    private void back() {
        if (history.isEmpty()) dialog.dismiss();
        else {
            Location prior = history.pop();
            showNote(prior.note(), "", prior.scroll(), prior.sourceLine(), prior.marker());
        }
    }

    private void showNote(Knowledge.Note note, String heading, int scroll) {
        showNote(note, heading, scroll, -1, "");
    }

    private void showNote(Knowledge.Note note, String heading, int scroll, int sourceLine, String marker) {
        current = note;
        currentSourceLine = sourceLine;
        currentMarker = marker;
        title.setText(note.title());
        String source = !note.importFolder().isEmpty() ? note.importFolder()
                : note.book().isEmpty() ? (note.imported() ? "导入笔记" : "六爻知识库") : note.book();
        breadcrumb.setText(note.volume().isEmpty() ? source : source + "  /  " + note.volume());
        previous.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
        remove.setVisibility(note.imported() ? View.VISIBLE : View.GONE);
        content.diagramSource(diagrams, note);
        try {
            content.show(MarkdownPage.render(note, knowledge, sourceLine, marker), heading);
        } catch (RuntimeException renderError) {
            android.util.Log.w("Liuyao", "Unable to format note " + note.id(), renderError);
            content.showPlain(note.plain());
        }
        diagramSize.setVisibility(content.hasDiagrams() ? View.VISIBLE : View.GONE);
        if (scroll != 0) content.post(() -> {
            if (current == note) content.scrollTo(0, scroll);
        });
    }

    private int diagramSize() {
        return ScalableDiagram.index(settings.getInt(DIAGRAM_SIZE, ScalableDiagram.DEFAULT_SIZE));
    }

    private void chooseDiagramSize() {
        new AlertDialog.Builder(activity).setTitle("卦象大小")
                .setSingleChoiceItems(ScalableDiagram.SIZES, diagramSize(), (choice, size) -> {
                    settings.edit().putInt(DIAGRAM_SIZE, size).apply();
                    content.setDiagramSize(size);
                    choice.dismiss();
                }).setNegativeButton("取消", null).show();
    }

    private void follow(Uri uri) {
        if (MarkdownPage.HOST.equalsIgnoreCase(uri.getHost())) {
            if (!"/note".equals(uri.getPath())) return;
            Knowledge.Note note = knowledge.get(uri.getQueryParameter("id"));
            if (note == null) return;
            String heading = uri.getQueryParameter("heading");
            if (note.equals(current)) {
                if (heading != null) content.jump(heading);
                return;
            }
            history.push(new Location(current, content.getScrollY(), currentSourceLine, currentMarker));
            showNote(note, heading == null ? "" : heading, 0);
        } else if (MarkdownPage.webLink(uri.toString())) {
            try { activity.startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (ActivityNotFoundException unavailable) {
                Toast.makeText(activity, "设备没有可打开链接的浏览器", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
}
