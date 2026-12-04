package cn.liuyao.pocket;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class MainActivity extends Activity implements SensorEventListener {
    private static final int PAPER = 0xfff6f1e7;
    private static final int SURFACE = 0xfffffcf5;
    private static final int INK = 0xff252d28;
    private static final int MUTED = 0xff62665b;
    private static final int JADE = 0xff275447;
    private static final int DEEP = 0xff15352f;
    private static final int GOLD = 0xffe6c790;
    private static final int CINNABAR = 0xff943e2c;
    private static final int EDGE = 0xffdfd6c5;
    private static final int MIST = 0xffe8eee4;
    private static final int REQUEST_MARKDOWN = 21;
    private static final int REQUEST_MARKDOWN_FOLDER = 22;
    private static final int REQUEST_ALBUM_WRITE = 23;
    private static final int ICON_EYE = 6;
    private static final int ICON_EYE_CLOSED = 7;
    private static final int ICON_COPY = 8;
    private static final String[] LEGACY_ALBUM_PERMISSIONS = {
            Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE
    };
    private static final int MIN_SHAKE_VIBRATION_MS = 200;
    private static final int MAX_SHAKE_VIBRATION_MS = 800;
    private static final int SHAKE_DURATION_STEP_MS = 100;
    private static final int DEFAULT_SHAKE_VIBRATION_MS = 400;
    private static final int VIBRATION_SETTLE_MS = 60;
    private static final String SHAKE_VIBRATION_ENABLED = "shake-vibration-enabled";
    private static final String SHAKE_VIBRATION_DURATION = "shake-vibration-duration";
    private static final String SHAKE_VIBRATION_STRENGTH = "shake-vibration-strength";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] TABS = {"起卦", "卦例", "更多"};
    private static final String[] SCREENS = {"cast", "history", "more"};
    private static final int[] TAB_ICONS = {0, 2, 4};
    private static final OfflineReading.Report CAST_ONLY = new OfflineReading.Report("", List.of());

    private enum VibrationStrength {
        GENTLE("轻柔", 96), MEDIUM("适中", 175), STRONG("强烈", 255);

        final String label;
        final int amplitude;

        VibrationStrength(String label, int amplitude) {
            this.label = label;
            this.amplitude = amplitude;
        }
    }
    private final ExecutorService work = Executors.newFixedThreadPool(2);
    private final int[] draft = new int[6];
    private final Map<String, Integer> libraryScroll = new HashMap<>();
    private String page = "cast";
    private String question = "";
    private String searchQuery = "";
    private String libraryPath = "";
    private int topicIndex = OfflineReading.Topic.OTHER.ordinal();
    private int genderIndex;
    private int count;
    private int lastCoinMask = -1;
    private boolean manual;
    private boolean shaking;
    private String pendingAiCastId;
    private String selectedAiReading;
    private String expandedAiId;
    private boolean apiFromReading;
    private boolean exportingChart;
    private AppStorage.Saved exportAwaitingPermission;
    private boolean importing;
    private boolean importedOnly;
    private boolean draftCommitted;
    private boolean draftQuestionHidden;
    private String draftId;
    private LocalDateTime castTime;
    private SensorManager sensors;
    private Sensor motionSensor;
    private ShakeDetector shakeDetector;
    private Vibrator shakeVibrator;
    private boolean adjustableVibrationStrength;
    private long vibrationSettledAtNanos;
    private AppStorage storage;
    private ReadingFont readingFont;
    private Typeface readingTypeface;
    private Typeface headingTypeface;
    private CalendarEngine calendar;
    private Knowledge knowledge;
    private DiagramCatalog diagrams;
    private AppStorage.Saved current;
    private LinearLayout body;
    private ScrollView pageScroll;
    private LinearLayout castBoard;
    private View[] castSteps;
    private TextView castStatus;
    private TextView castAction;
    private TextView chartAction;
    private TextView chartExportAction;
    private LinearLayout shakeControls;
    private TextView timeAction;
    private CoinsView coins;
    private TextView topicView;
    private Spinner genderView;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(DEEP);
        getWindow().setNavigationBarColor(SURFACE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        storage = new AppStorage(this);
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager manager = getSystemService(VibratorManager.class);
            shakeVibrator = manager == null ? null : manager.getDefaultVibrator();
        } else shakeVibrator = getSystemService(Vibrator.class);
        adjustableVibrationStrength = shakeVibrator != null && shakeVibrator.hasAmplitudeControl();
        readingFont = ReadingFont.saved(storage.settings.getString("reading-font", ""));
        readingTypeface = readingFont.typeface(this);
        headingTypeface = readingFont == ReadingFont.SERIF ? readingTypeface : ReadingFont.SERIF.typeface(this);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensors != null) {
            motionSensor = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
            if (motionSensor == null) motionSensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        if (state != null) {
            question = state.getString("question", "");
            topicIndex = state.getInt("topic", topicIndex);
            genderIndex = state.getInt("gender");
            count = state.getInt("count");
            lastCoinMask = state.getInt("coins", -1);
            int[] values = state.getIntArray("draft");
            if (values != null) System.arraycopy(values, 0, draft, 0, draft.length);
            manual = state.getBoolean("manual");
            shaking = state.getBoolean("shaking");
            draftCommitted = state.getBoolean("draftCommitted");
            draftQuestionHidden = state.getBoolean("draftQuestionHidden");
            draftId = state.getString("draftId");
            String savedTime = state.getString("castTime");
            if (savedTime != null) castTime = LocalDateTime.parse(savedTime);
            page = state.getString("page", "cast");
            if (page.equals("reading")) page = "cast";
            importedOnly = state.getBoolean("importedOnly");
            libraryPath = state.getString("libraryPath", "");
            searchQuery = state.getString("searchQuery", "");
            libraryScroll.put(libraryScrollKey(), state.getInt("libraryScroll"));
        }
        try (InputStream solar = getAssets().open("solar-terms.tsv");
             InputStream lunar = getAssets().open("lunar-months.tsv");
             InputStream figureData = getAssets().open("figures.jsonl")) {
            calendar = new CalendarEngine(new InputStreamReader(solar, StandardCharsets.UTF_8),
                    new InputStreamReader(lunar, StandardCharsets.UTF_8));
            knowledge = storage.loadKnowledge();
            diagrams = DiagramCatalog.load(new InputStreamReader(figureData, StandardCharsets.UTF_8));
            knowledge.diagramSearch(diagrams);
            if (knowledge.all().isEmpty()) throw new IllegalStateException("安装包缺少内置笔记");
        } catch (Exception error) {
            textFailure("启动失败", error);
            return;
        }
        render();
        Context app = getApplicationContext();
        work.execute(() -> {
            try { TrashCleanupJob.schedule(app, storage.purgeExpired()); }
            catch (Exception failure) { android.util.Log.w("Liuyao", "Unable to check expired readings", failure); }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        updateSensor();
        if (page.equals("trash") && pageScroll != null) refreshSavedReading();
    }

    @Override protected void onPause() {
        if (sensors != null) sensors.unregisterListener(this);
        stopShakeVibration();
        if (page.equals("cast") && count == 6 && draftId != null) saveCompletedDraft(false);
        super.onPause();
    }

    @Override protected void onDestroy() {
        work.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        captureTopic();
        saveLibraryScroll();
        state.putString("question", question);
        state.putInt("topic", topicIndex);
        state.putInt("gender", genderIndex);
        state.putInt("count", count);
        state.putInt("coins", lastCoinMask);
        state.putIntArray("draft", draft.clone());
        state.putBoolean("manual", manual);
        state.putBoolean("shaking", shaking);
        state.putBoolean("draftCommitted", draftCommitted);
        state.putBoolean("draftQuestionHidden", draftQuestionHidden);
        state.putString("draftId", draftId);
        if (castTime != null) state.putString("castTime", castTime.toString());
        state.putString("page", page);
        state.putBoolean("importedOnly", importedOnly);
        state.putString("libraryPath", libraryPath);
        state.putString("searchQuery", searchQuery);
        state.putInt("libraryScroll", libraryScroll.getOrDefault(libraryScrollKey(), 0));
        super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (page.equals("library") && !searchQuery.isEmpty()) changeLibraryFolder(libraryPath);
        else if (page.equals("library") && !libraryPath.isEmpty()) changeLibraryFolder(parentFolder(libraryPath));
        else if (page.equals("api")) leaveApiSettings();
        else if (page.startsWith("setting-")) navigate("settings");
        else if (page.equals("settings") || page.equals("trash") || page.equals("library")) navigate("more");
        else if (page.equals("reading")) navigate("history");
        else if (page.equals("cast")) super.onBackPressed();
        else navigate("cast");
    }

    private void updateSensor() {
        if (sensors == null || motionSensor == null) return;
        sensors.unregisterListener(this);
        if (shaking && count < 6 && page.equals("cast") && !manual) {
            shakeDetector = new ShakeDetector();
            if (SystemClock.elapsedRealtimeNanos() < vibrationSettledAtNanos) {
                shakeDetector.suppressUntil(vibrationSettledAtNanos);
            }
            if (!sensors.registerListener(this, motionSensor, SensorManager.SENSOR_DELAY_GAME)) {
                notifyUser("无法读取运动传感器，可点按摇卦");
            }
        }
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (!shaking || !page.equals("cast") || manual || count >= 6 || shakeDetector == null) return;
        if (shakeDetector.sample(event.timestamp, event.values, event.sensor.getType() == Sensor.TYPE_ACCELEROMETER)) toss(true);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void navigate(String next) {
        if (page.equals(next)) return;
        captureTopic();
        if (page.equals("cast") && count == 6 && !next.equals("reading")) saveCompletedDraft(true);
        saveLibraryScroll();
        if (!next.equals(page)) hideKeyboard();
        page = next;
        render();
        updateSensor();
    }

    private void captureTopic() {
        if (page.equals("cast") && genderView != null) genderIndex = Math.max(0, genderView.getSelectedItemPosition());
    }

    private void render() {
        LinearLayout root = column();
        root.setBackgroundColor(PAPER);
        root.setFocusableInTouchMode(true);
        setContentView(root);
        root.requestFocus();
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(10), dp(19), dp(10));
        header.setMinimumHeight(dp(50));
        header.setBackgroundColor(DEEP);
        header.addView(title("六爻随身", 22, Color.WHITE), weight(1));
        if (page.equals("reading")) header.addView(label("排盘与解读", 13, GOLD));
        root.addView(header, wide());

        ScrollView scroller = new ScrollView(this);
        pageScroll = scroller;
        scroller.setFillViewport(true);
        scroller.setClipToPadding(false);
        scroller.setVerticalScrollBarEnabled(false);
        body = column();
        body.setPadding(dp(18), dp(17), dp(18), dp(24));
        body.setFocusableInTouchMode(true);
        scroller.addView(body, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1));
        View divider = new View(this);
        divider.setBackgroundColor(EDGE);
        root.addView(divider, size(-1, 1));
        LinearLayout tabBar = row();
        tabBar.setPadding(dp(10), dp(5), dp(10), dp(5));
        tabBar.setBackgroundColor(SURFACE);
        for (int i = 0; i < TABS.length; i++) {
            String target = SCREENS[i];
            boolean selected = switch (target) {
                case "cast" -> page.equals("cast");
                case "history" -> page.equals("history") || page.equals("reading");
                default -> !page.equals("cast") && !page.equals("history") && !page.equals("reading");
            };
            TextView tab = action(TABS[i], false, () -> navigate(target));
            tab.setSelected(selected);
            tab.setTextColor(selected ? DEEP : MUTED);
            tab.setTextSize(12);
            tab.setMinHeight(dp(50));
            tab.setBackground(touchSurface(selected ? MIST : SURFACE, 13, 0));
            tab.setCompoundDrawables(null, icon(TAB_ICONS[i], selected ? JADE : MUTED, 21), null, null);
            tab.setCompoundDrawablePadding(dp(2));
            LinearLayout.LayoutParams params = weight(1);
            params.setMargins(dp(2), 0, dp(2), 0);
            tabBar.addView(tab, params);
        }
        root.addView(tabBar, wide());

        switch (page) {
            case "library" -> showLibrary();
            case "history" -> showHistory();
            case "trash" -> showTrash();
            case "more" -> showMore();
            case "settings" -> showSettings();
            case "api" -> showApiSettings();
            case "setting-keys" -> showKeySettings();
            case "setting-prompt" -> showPromptSettings();
            case "setting-vibration" -> showVibrationSetting();
            case "setting-strength" -> showVibrationStrengthSetting();
            case "setting-duration" -> showVibrationDurationSetting();
            case "setting-calendar" -> showCalendarSetting();
            case "setting-font" -> showFontSetting();
            case "reading" -> showReading();
            default -> showCasting();
        }
        if (page.equals("library")) {
            int position = libraryScroll.getOrDefault(libraryScrollKey(), 0);
            if (position != 0) scroller.post(() -> scroller.scrollTo(0, position));
        }
    }

    private void showCasting() {
        body.addView(title("问一事，起一卦", 31, DEEP));
        spaced(body, label("从初爻到上爻，依次记录六次抛掷。", 14, MUTED), 4);
        LinearLayout details = card();
        spaced(body, details, 15);
        details.addView(title("占问", 17, INK));
        EditText input = field(draftQuestionHidden ? "占问已隐藏" : "例如：这次面试的进展如何？",
                draftQuestionHidden ? "" : question, false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setEnabled(!draftQuestionHidden);
        spaced(details, input, 8);
        if (!draftQuestionHidden) observe(input, value -> question = value);

        LinearLayout info = row();
        info.setGravity(Gravity.CENTER_VERTICAL);
        topicView = action("", false, this::chooseTopic);
        topicView.setTextSize(14);
        updateTopicLabel();
        info.addView(topicView, weight(1.4f));
        timeAction = action("起卦时间", false, this::chooseTime);
        info.addView(timeAction, weight(2.2f));
        spaced(details, info, 9);

        LinearLayout person = row();
        person.setGravity(Gravity.CENTER_VERTICAL);
        person.addView(label("占问者性别", 14, MUTED), weight(1));
        genderView = new Spinner(this, Spinner.MODE_DROPDOWN);
        genderView.setContentDescription("占问者性别，用于感情占取用");
        OfflineReading.Gender[] genders = OfflineReading.Gender.values();
        String[] genderLabels = new String[genders.length];
        for (int i = 0; i < genders.length; i++) genderLabels[i] = genders[i].label;
        genderView.setAdapter(fontAdapter(genderLabels));
        genderView.setSelection(genderIndex);
        genderView.setMinimumHeight(dp(44));
        person.addView(genderView, weight(1));
        spaced(details, person, 3);

        LinearLayout mode = row();
        mode.addView(action("摇一摇", !manual, () -> setMode(false)), weight(1));
        LinearLayout.LayoutParams second = weight(1);
        second.leftMargin = dp(7);
        mode.addView(action("手动录入", manual, () -> setMode(true)), second);
        spaced(body, mode, 13);

        LinearLayout ritual = column();
        ritual.setPadding(dp(16), dp(14), dp(16), dp(16));
        ritual.setBackground(gradient(DEEP, JADE, 22));
        castStatus = label("", 15, Color.WHITE);
        castStatus.setGravity(Gravity.CENTER);
        castStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ritual.addView(castStatus, wide());
        LinearLayout progress = row();
        castSteps = new View[6];
        for (int i = 0; i < castSteps.length; i++) {
            castSteps[i] = new View(this);
            LinearLayout.LayoutParams step = new LinearLayout.LayoutParams(0, dp(3), 1);
            if (i > 0) step.leftMargin = dp(5);
            progress.addView(castSteps[i], step);
        }
        spaced(ritual, progress, 9);
        if (!manual) {
            coins = new CoinsView(this);
            LinearLayout.LayoutParams coinSize = size(-1, 82);
            coinSize.topMargin = dp(4);
            ritual.addView(coins, coinSize);
            shakeControls = row();
            castAction = action("开始摇卦", false, this::toggleShake);
            castAction.setTextColor(DEEP);
            castAction.setBackground(touchSurface(GOLD, 11, 0));
            TextView tapAction = action("按键代摇", false, this::tapToss);
            tapAction.setTextColor(Color.WHITE);
            tapAction.setBackground(touchSurface(0xff335f51, 11, 0xff6b8a76));
            shakeControls.addView(castAction, weight(1));
            LinearLayout.LayoutParams tapSize = weight(1);
            tapSize.leftMargin = dp(8);
            shakeControls.addView(tapAction, tapSize);
            ritual.addView(shakeControls, wide());
        } else {
            coins = null;
            shakeControls = null;
            LinearLayout values = row();
            for (int i = 0; i < 4; i++) {
                int backs = i;
                TextView entry = action(backs + " 背\n" + Liuyao.VALUES[backs], false, () -> addManual(backs));
                entry.setTextSize(12);
                LinearLayout.LayoutParams valueSize = weight(1);
                valueSize.rightMargin = i < 3 ? dp(5) : 0;
                values.addView(entry, valueSize);
            }
            spaced(ritual, values, 10);
        }
        chartAction = action("查看排盘", false, this::createReading);
        chartAction.setBackground(touchSurface(GOLD, 11, 0));
        spaced(ritual, chartAction, manual ? 10 : 0);
        spaced(body, ritual, 11);

        LinearLayout chart = card();
        LinearLayout controls = row();
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(title("六爻记录", 17, INK), weight(1));
        controls.addView(action("撤销", false, this::undo));
        LinearLayout.LayoutParams clearSize = new LinearLayout.LayoutParams(-2, -2);
        clearSize.leftMargin = dp(6);
        controls.addView(action("重起", false, this::resetDraft), clearSize);
        chart.addView(controls, wide());
        castBoard = column();
        spaced(chart, castBoard, 6);
        spaced(body, chart, 11);
        refreshCasting();
    }

    private void setMode(boolean nextManual) {
        if (nextManual == manual) return;
        captureTopic();
        manual = nextManual;
        shaking = false;
        hideKeyboard();
        render();
        updateSensor();
    }

    private void chooseTime() {
        LocalDateTime start = castTime == null ? CalendarEngine.now() : castTime;
        DatePickerDialog dates = new DatePickerDialog(this, (datePicker, year, month, day) -> {
            TimePickerDialog times = new TimePickerDialog(this, (timePicker, hour, minute) -> {
                castTime = LocalDateTime.of(year, month + 1, day, hour, minute);
                draftCommitted = false;
                refreshCasting();
            }, start.getHour(), start.getMinute(), true);
            times.setTitle("起卦时间 · 北京时间");
            times.show();
        }, start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth());
        dates.getDatePicker().setMinDate(java.sql.Date.valueOf("1901-01-01").getTime());
        dates.getDatePicker().setMaxDate(java.sql.Date.valueOf("2100-12-31").getTime());
        dates.show();
    }

    private void updateTopicLabel() {
        OfflineReading.Topic topic = OfflineReading.Topic.values()[topicIndex];
        topicView.setText((topic == OfflineReading.Topic.OTHER ? "选择占问类型" : topic.label) + " ▾");
        topicView.setContentDescription("占问类型 · " + topic.label);
    }

    private void chooseTopic() {
        hideKeyboard();
        LinearLayout panel = column();
        panel.setPadding(dp(18), dp(7), dp(18), 0);
        panel.setFocusableInTouchMode(true);
        EditText search = field("搜索占问类型，例如面试、退款、宠物走失", "", true);
        panel.addView(search, wide());
        ScrollView list = new ScrollView(this);
        LinearLayout rows = column();
        list.addView(rows, new ScrollView.LayoutParams(-1, -2));
        int preferred = Math.min(dp(390), Math.round(getResources().getDisplayMetrics().heightPixels * .48f));
        panel.addView(list, new LinearLayout.LayoutParams(-1, preferred));
        AlertDialog picker = new AlertDialog.Builder(this).setTitle("选择占问类型").setView(panel)
                .setNegativeButton("取消", null).create();
        class Options {
            OfflineReading.Group selected;

            void refresh() {
                rows.removeAllViews();
                list.scrollTo(0, 0);
                String query = search.getText().toString().trim();
                OfflineReading.Topic currentTopic = OfflineReading.Topic.values()[topicIndex];
                if (query.isEmpty() && selected == null) {
                    for (OfflineReading.Group group : OfflineReading.Group.values()) {
                        if (group == OfflineReading.Group.OTHER) continue;
                        spaced(rows, action(group.label + "  ›", false, () -> { selected = group; refresh(); }), 5);
                    }
                    addTopicChoice(rows, picker, OfflineReading.Topic.OTHER, currentTopic);
                    return;
                }
                if (query.isEmpty()) {
                    spaced(rows, action("‹ 全部分类", false, () -> { selected = null; refresh(); }), 5);
                    spaced(rows, title(selected.label, 17, INK), 7);
                }
                int shown = 0;
                for (OfflineReading.Topic topic : OfflineReading.Topic.values()) {
                    if (query.isEmpty() ? topic.group != selected : !topic.matches(query)) continue;
                    addTopicChoice(rows, picker, topic, currentTopic);
                    shown++;
                }
                if (shown == 0) {
                    spaced(rows, label("没有匹配的类型。", 14, MUTED), 10);
                    addTopicChoice(rows, picker, OfflineReading.Topic.OTHER, currentTopic);
                }
            }
        }
        Options options = new Options();
        observe(search, ignored -> options.refresh());
        options.refresh();
        picker.show();
        panel.requestFocus();
        if (picker.getWindow() != null) picker.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void addTopicChoice(LinearLayout rows, AlertDialog picker, OfflineReading.Topic topic, OfflineReading.Topic selected) {
        TextView choice = action(topic.label, topic == selected, () -> {
            picker.dismiss();
            if (topic.ordinal() == topicIndex) return;
            topicIndex = topic.ordinal();
            updateTopicLabel();
            if (count == 6) saveCompletedDraft(true);
        });
        choice.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        choice.setPadding(dp(13), dp(5), dp(13), dp(5));
        spaced(rows, choice, 5);
    }

    private void toggleShake() {
        if (count >= 6) return;
        hideKeyboard();
        shaking = !shaking;
        if (shaking && motionSensor == null) notifyUser("这台设备没有运动传感器，可用按键代摇");
        updateSensor();
        refreshCasting();
    }

    private void tapToss() {
        if (count >= 6) return;
        hideKeyboard();
        toss(false);
        if (shaking) updateSensor();
    }

    private void toss(boolean fromShake) {
        if (count >= 6 || (coins != null && coins.isTurning())) return;
        Liuyao.Toss toss = Liuyao.toss();
        lastCoinMask = toss.faceMask();
        if (coins != null) coins.turn(toss.faceMask());
        append(toss.value(), fromShake);
    }

    private void addManual(int backs) {
        if (count >= 6) { notifyUser("六爻已齐，可撤销再录入"); return; }
        append(Liuyao.valueForBacks(backs), false);
    }

    private void append(int value, boolean fromShake) {
        if (count >= 6) return;
        if (castTime == null) castTime = CalendarEngine.now();
        draft[count++] = value;
        draftCommitted = false;
        if (count == 6) {
            shaking = false;
            updateSensor();
        }
        if (fromShake) vibrateForShake();
        else if (shakeVibrationEnabled()) castBoard.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        refreshCasting();
        if (count == 6 && saveCompletedDraft(true)) notifyUser("已自动保存到卦例");
    }

    private boolean shakeVibrationEnabled() {
        return storage.settings.getBoolean(SHAKE_VIBRATION_ENABLED, true);
    }

    private int shakeVibrationDuration() {
        int duration = storage.settings.getInt(SHAKE_VIBRATION_DURATION, DEFAULT_SHAKE_VIBRATION_MS);
        return Math.max(MIN_SHAKE_VIBRATION_MS, Math.min(MAX_SHAKE_VIBRATION_MS, duration));
    }

    private VibrationStrength shakeVibrationStrength() {
        int strength = storage.settings.getInt(SHAKE_VIBRATION_STRENGTH, VibrationStrength.STRONG.ordinal());
        VibrationStrength[] options = VibrationStrength.values();
        return options[Math.max(0, Math.min(options.length - 1, strength))];
    }

    private void vibrateForShake() {
        if (!shakeVibrationEnabled() || shakeVibrator == null) return;
        int duration = shakeVibrationDuration();
        int amplitude = adjustableVibrationStrength ? shakeVibrationStrength().amplitude : VibrationEffect.DEFAULT_AMPLITUDE;
        shakeVibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude));
        vibrationSettledAtNanos = SystemClock.elapsedRealtimeNanos() + (duration + VIBRATION_SETTLE_MS) * 1_000_000L;
        if (shakeDetector != null) shakeDetector.suppressUntil(vibrationSettledAtNanos);
    }

    private void stopShakeVibration() {
        long now = SystemClock.elapsedRealtimeNanos();
        if (shakeVibrator != null && now < vibrationSettledAtNanos) {
            shakeVibrator.cancel();
            vibrationSettledAtNanos = now + VIBRATION_SETTLE_MS * 1_000_000L;
        }
    }

    private void undo() {
        if (count == 0) return;
        draft[--count] = 0;
        lastCoinMask = -1;
        draftCommitted = false;
        refreshCasting();
    }

    private void resetDraft() {
        if (count == 0 && castTime == null) return;
        if (draftCommitted) clearDraft();
        else new AlertDialog.Builder(this).setTitle("重起一卦？").setMessage(draftQuestionHidden
                ? "将清除当前六爻、起卦时间和已隐藏的占问。" : "将清除当前六爻和起卦时间，保留占问。")
                .setNegativeButton("继续录入", null).setPositiveButton("重起", (dialog, which) -> clearDraft()).show();
    }

    private void clearDraft() {
        boolean wasHidden = draftQuestionHidden;
        if (wasHidden) question = "";
        draftQuestionHidden = false;
        count = 0;
        castTime = null;
        lastCoinMask = -1;
        shaking = false;
        draftCommitted = false;
        draftId = null;
        Arrays.fill(draft, 0);
        if (page.equals("cast")) {
            if (wasHidden) render();
            else refreshCasting();
        }
        updateSensor();
    }

    private void refreshCasting() {
        if (castBoard == null) return;
        String progress = count + " / 6";
        boolean turning = coins != null && coins.isTurning();
        String next = turning ? "铜钱翻转中…" : count == 6 ? "六爻已齐" : "下一爻 · " + Liuyao.POSITIONS[count];
        castStatus.setText(progress + "  ·  " + next + (!turning && !manual && shaking ? "  ·  摇动后停一下" : ""));
        for (int i = 0; i < castSteps.length; i++) castSteps[i].setBackground(rounded(i < count ? GOLD : 0xff567568, 2, 0));
        timeAction.setText(castTime == null ? "时间 · 自动（北京时间）" : castTime.format(DATE));
        timeAction.setContentDescription("起卦时间，北京时间。" + timeAction.getText());
        if (coins != null) {
            coins.setContentDescription(turning ? "三枚铜钱正在翻转" : lastCoinMask < 0 ? "三枚铜钱"
                    : "上次抛出 " + Integer.bitCount(lastCoinMask) + " 枚背面 · "
                    + Liuyao.VALUES[Liuyao.valueForBacks(Integer.bitCount(lastCoinMask)) - 6]);
            coins.invalidate();
            castAction.setText(shaking ? "暂停摇卦" : count == 0 ? "开始摇卦" : "继续摇卦");
            shakeControls.setVisibility(count < 6 ? View.VISIBLE : View.GONE);
        }
        chartAction.setVisibility(count == 6 ? View.VISIBLE : View.GONE);
        enable(chartAction, !turning);
        castBoard.removeAllViews();
        for (int i = 5; i >= 0; i--) {
            LinearLayout line = row();
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setMinimumHeight(dp(34));
            if (i == count) line.setBackground(rounded(MIST, 7, 0));
            TextView position = label(Liuyao.POSITIONS[i], 13, MUTED);
            position.setPadding(dp(8), 0, 0, 0);
            line.addView(position, size(57, -2));
            if (i < count) {
                line.addView(new HexagramLine(this, Liuyao.yang(draft[i]), Liuyao.moving(draft[i])), size(83, 22));
                line.addView(label(Liuyao.VALUES[draft[i] - 6] + (Liuyao.moving(draft[i]) ? " · 动" : ""), 14,
                        Liuyao.moving(draft[i]) ? CINNABAR : INK), weight(1));
            } else {
                line.addView(label(i == count ? "待录入" : "—", 13, MUTED), weight(1));
            }
            castBoard.addView(line, wide());
        }
    }

    private void createReading() {
        if (count == 6 && saveCompletedDraft(true)) navigate("reading");
    }

    private boolean saveCompletedDraft(boolean reportError) {
        captureTopic();
        OfflineReading.Topic topic = OfflineReading.Topic.values()[topicIndex];
        OfflineReading.Gender gender = OfflineReading.Gender.values()[genderIndex];
        String prompt = question.trim();
        try {
            AppStorage.Saved previous = draftId == null ? null : current != null && current.id().equals(draftId)
                    ? current : storage.findReading(draftId);
            if (previous != null && previous.sameCast(prompt, topic, gender, castTime, draft)) {
                current = previous;
            } else {
                boolean zi = previous == null ? storage.settings.getBoolean("zi-rollover", false) : previous.ziRollover();
                calendar.resolve(castTime, zi);
                boolean preservePrevious = previous != null && (previous.id().equals(pendingAiCastId)
                        || (!previous.aiReadings().isEmpty()
                            && (!previous.time().equals(castTime) || !Arrays.equals(previous.lines(), draft))));
                String id = previous == null || preservePrevious ? UUID.randomUUID().toString() : draftId;
                AppStorage.Saved saved = new AppStorage.Saved(id, prompt, topic, gender, OfflineReading.AUTO, castTime, zi,
                        draft.clone(), CAST_ONLY,
                        previous == null || preservePrevious ? java.util.Collections.emptyList() : previous.aiReadings(),
                        previous == null || preservePrevious ? "" : previous.remark(),
                        previous == null ? draftQuestionHidden : previous.questionHidden(), 0);
                storage.save(saved);
                current = saved;
                draftId = id;
            }
            draftQuestionHidden = current.questionHidden();
            draftCommitted = true;
            return true;
        } catch (Exception ex) {
            if (reportError) textFailure("卦例保存失败", ex);
            else android.util.Log.w("Liuyao", "Unable to save edits to the cast", ex);
            return false;
        }
    }

    private void showReading() {
        if (current == null) { showCasting(); return; }
        Liuyao.Chart chart = new Liuyao.Chart(current.lines(), calendar.resolve(current.time(), current.ziRollover()));
        AppStorage.Saved reading = current;
        if (!reading.id().equals(expandedAiId)) expandedAiId = null;
        String change = chart.hasChanges() ? "变卦 · " + Liuyao.name(chart.changed) : "静卦";
        LinearLayout heading = column();
        heading.setPadding(dp(17), dp(16), dp(17), dp(17));
        heading.setBackground(gradient(DEEP, JADE, 17));
        heading.addView(label(current.topic().label + "  ·  " + chart.placement.label(), 13, GOLD));
        spaced(heading, title(Liuyao.name(chart.original), 29, Color.WHITE), 4);
        spaced(heading, label(change, 15, GOLD), 1);
        body.addView(heading, wide());
        LinearLayout inquiry = card();
        String visibleQuestion = reading.visibleQuestion();
        String question = reading.questionHidden() ? "占问已隐藏" : visibleQuestion.isEmpty() ? "未填写占问" : visibleQuestion;
        LinearLayout inquiryHeader = savedHeading(reading, question, 17);
        if (!visibleQuestion.isEmpty()) {
            inquiryHeader.addView(copyAction("复制", "占问", () -> visibleQuestion), 1);
        }
        inquiry.addView(inquiryHeader, wide());
        if (current.gender() != OfflineReading.Gender.UNSPECIFIED) spaced(inquiry, label("占问者性别 · " + current.gender().label, 13, MUTED), 3);
        spaced(body, inquiry, 9);
        LinearLayout tools = row();
        tools.addView(copyAction("复制卦盘", "卦盘", () -> ReadingCopy.chart(reading, chart)), weight(1));
        chartExportAction = action("导出图片", false, () -> requestChartExport(reading, chart));
        updateChartExportAction();
        LinearLayout.LayoutParams exportSlot = weight(1);
        exportSlot.leftMargin = dp(6);
        tools.addView(chartExportAction, exportSlot);
        spaced(body, tools, 9);

        LinearLayout table = card();
        table.addView(title("六爻排盘", 18, INK), wide());
        LinearLayout legend = row();
        legend.addView(label("六神", 12, MUTED), size(43, -2));
        legend.addView(label("本卦", 12, MUTED), weight(1));
        if (chart.hasChanges()) legend.addView(label("变卦", 12, MUTED), weight(0.86f));
        spaced(table, legend, 5);
        for (int i = 5; i >= 0; i--) {
            View divider = new View(this);
            divider.setBackgroundColor(EDGE);
            table.addView(divider, size(-1, 1));
            LinearLayout line = row();
            line.setGravity(Gravity.TOP);
            line.setPadding(0, dp(7), 0, dp(7));
            LinearLayout spirit = column();
            spirit.addView(label(chart.spirit(i), 12, MUTED));
            spirit.addView(label(Liuyao.POSITIONS[i], 11, MUTED));
            line.addView(spirit, size(43, -2));
            LinearLayout original = column();
            boolean moving = Liuyao.moving(chart.values[i]);
            original.addView(new HexagramLine(this, Liuyao.yang(chart.values[i]), moving), size(65, 14));
            original.addView(label(chart.values[i] + " · " + Liuyao.VALUES[chart.values[i] - 6], 11, moving ? CINNABAR : MUTED));
            String role = chart.role(i);
            original.addView(label(chart.lines[i].description() + (role.isEmpty() ? "" : " · " + role), 13, INK));
            String flags = chart.calendarMarks(chart.lines[i]);
            if (!flags.isEmpty()) original.addView(label(flags, 11, CINNABAR));
            if (chart.hidden[i] != null) original.addView(label("伏 " + chart.hidden[i].description(), 11, MUTED));
            line.addView(original, weight(1));
            if (chart.hasChanges()) {
                LinearLayout changed = column();
                boolean changedYang = (chart.changed & (1 << i)) != 0;
                changed.addView(new HexagramLine(this, changedYang, false), size(65, 14));
                changed.addView(label(chart.changes[i].description(), 13, moving ? CINNABAR : INK));
                String changedFlags = chart.calendarMarks(chart.changes[i]);
                if (!changedFlags.isEmpty()) changed.addView(label(changedFlags, 11, CINNABAR));
                line.addView(changed, weight(0.86f));
            }
            table.addView(line, wide());
        }
        spaced(body, table, 14);

        LinearLayout timeCard = card();
        timeCard.addView(title("起卦时间", 18, INK), wide());
        for (String detail : chart.castTime.summary().split("\n")) spaced(timeCard, label(detail, 14, INK), 4);
        spaced(body, timeCard, 11);
        spaced(body, recordActions(reading), 9);

        boolean expanded = reading.id().equals(expandedAiId);
        TextView toggle = action(expanded ? "收起 AI 解卦 ▴" : "展开 AI 解卦 ▾", false, () -> {
            expandedAiId = expanded ? null : reading.id();
            rerenderReadingAtCurrentPosition();
        });
        toggle.setContentDescription(expanded ? "收起 AI 解卦" : "展开 AI 解卦");
        spaced(body, toggle, 13);
        if (expanded) spaced(body, aiReadingsCard(chart), 9);
    }

    private View copyHeading(String caption, int size, Supplier<String> text) {
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title(caption, size, INK), weight(1));
        header.addView(copyAction("复制", caption, text));
        return header;
    }

    private TextView copyAction(String caption, String section, Supplier<String> text) {
        TextView button = action(caption, false, () -> copyToClipboard(section, text.get()));
        button.setTextSize(13);
        button.setCompoundDrawables(icon(ICON_COPY, JADE, 16), null, null, null);
        button.setCompoundDrawablePadding(dp(4));
        button.setContentDescription("复制" + section);
        return button;
    }

    private void copyToClipboard(String section, String text) {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        if (clipboard == null) { notifyUser("剪贴板不可用"); return; }
        ClipData clip = ClipData.newPlainText(section, text);
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        clip.getDescription().setExtras(extras);
        try {
            clipboard.setPrimaryClip(clip);
            if (Build.VERSION.SDK_INT < 33) notifyUser("已复制" + section);
        } catch (RuntimeException unavailable) {
            notifyUser("无法复制" + section);
        }
    }

    private void requestChartExport(AppStorage.Saved record, Liuyao.Chart chart) {
        if (exportingChart || exportAwaitingPermission != null) return;
        if (Build.VERSION.SDK_INT < 29 && !hasLegacyAlbumPermission()) {
            exportAwaitingPermission = record;
            requestPermissions(LEGACY_ALBUM_PERMISSIONS, REQUEST_ALBUM_WRITE);
            return;
        }
        exportChart(record, chart);
    }

    private boolean hasLegacyAlbumPermission() {
        for (String permission : LEGACY_ALBUM_PERMISSIONS) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != REQUEST_ALBUM_WRITE) return;
        AppStorage.Saved record = exportAwaitingPermission;
        exportAwaitingPermission = null;
        if (record == null) return;
        if (!hasLegacyAlbumPermission()) {
            notifyUser("允许存储权限后即可保存到相册");
            return;
        }
        exportChart(record, new Liuyao.Chart(record.lines(), calendar.resolve(record.time(), record.ziRollover())));
    }

    private void exportChart(AppStorage.Saved record, Liuyao.Chart chart) {
        exportingChart = true;
        updateChartExportAction();
        Context context = getApplicationContext();
        Typeface heading = headingTypeface;
        work.execute(() -> {
            Exception failure = null;
            try { ChartImage.save(context, record, chart, heading); }
            catch (Exception error) { failure = error; }
            Exception result = failure;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                exportingChart = false;
                updateChartExportAction();
                if (result == null) notifyUser("PNG 已保存到相册「" + ChartImage.ALBUM + "」");
                else textFailure("无法导出卦盘图片", result);
            });
        });
    }

    private void updateChartExportAction() {
        if (!page.equals("reading") || chartExportAction == null) return;
        chartExportAction.setText(exportingChart ? "导出中…" : "导出图片");
        chartExportAction.setContentDescription(exportingChart ? "正在导出卦盘图片" : "导出卦盘图片");
        enable(chartExportAction, !exportingChart);
    }

    private View aiReadingsCard(Liuyao.Chart chart) {
        LinearLayout api = card();
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title("AI 解卦", 18, INK), weight(1));
        AppStorage.Saved record = current;
        List<AppStorage.AiReading> saved = record.aiReadings();
        header.addView(label(saved.size() + " / " + AppStorage.MAX_AI_READINGS + " 份已保存", 13, MUTED));
        api.addView(header, wide());
        if (!saved.isEmpty()) {
            int selected = saved.size() - 1;
            for (int i = 0; i < saved.size(); i++) {
                if (saved.get(i).id().equals(selectedAiReading)) selected = i;
            }
            AppStorage.AiReading reading = saved.get(selected);
            if (saved.size() > 1) {
                LinearLayout tabs = row();
                for (int i = 0; i < saved.size(); i++) {
                    String id = saved.get(i).id();
                    TextView tab = action("第 " + (i + 1) + " 份", i == selected, () -> {
                        selectedAiReading = id;
                        rerenderReadingAtCurrentPosition();
                    });
                    LinearLayout.LayoutParams slot = weight(1);
                    if (i > 0) slot.leftMargin = dp(5);
                    tabs.addView(tab, slot);
                }
                spaced(api, tabs, 8);
            }
            String metadata = reading.generatedAt() == null ? "此前保存的解读"
                    : reading.model() + " · " + reading.generatedAt().format(DATE);
            String visibleMarkdown = record.visibleReadingText(reading.markdown());
            String markdown = MarkdownPage.reportMarkdown(visibleMarkdown);
            LinearLayout readingActions = row();
            readingActions.setGravity(Gravity.CENTER_VERTICAL);
            readingActions.addView(label(metadata, 12, MUTED), weight(1));
            readingActions.addView(copyAction("复制本份", "本份 AI 解读",
                    () -> ReadingCopy.ai(record, markdown, reading, knowledge, false)));
            spaced(api, readingActions, 6);
            NativeMarkdownView formatted = new NativeMarkdownView(this, this::openReadingLink, readingTypeface);
            formatted.setNestedScrollingEnabled(false);
            formatted.setOverScrollMode(View.OVER_SCROLL_NEVER);
            try {
                List<String> sections = MarkdownPage.reportSections(markdown);
                formatted.show(MarkdownPage.renderReport(visibleMarkdown, knowledge), "", (sectionTitle, index) -> {
                    if (index >= sections.size()) return null;
                    return copyAction("复制", sectionTitle,
                            () -> ReadingCopy.ai(record, sections.get(index), reading, knowledge, false));
                });
                spaced(api, formatted, 7);
            } catch (RuntimeException malformed) {
                spaced(api, readingLabel(markdown, 15, INK), 7);
            }
            String castId = current.id();
            spaced(api, action("删除此份解读", false, () -> deleteAiReading(castId, reading.id())), 7);
        } else {
            spaced(api, label("解读完成后自动保存到这条卦例。", 14, MUTED), 5);
        }
        boolean full = saved.size() >= AppStorage.MAX_AI_READINGS;
        boolean awaitingAi = pendingAiCastId != null;
        TextView run = action(awaitingAi ? "AI 解卦中…" : full ? "已保存 3 份" : "开始 AI 解卦", true,
                () -> requestAiReading(chart));
        enable(run, !awaitingAi && !full);
        spaced(api, run, 8);
        if (full) spaced(api, label("删除一份后可重新请求。", 12, MUTED), 4);
        return api;
    }

    private void deleteAiReading(String castId, String readingId) {
        new AlertDialog.Builder(this).setTitle("删除这份 AI 解读？")
                .setNegativeButton("取消", null).setPositiveButton("删除", (dialog, which) -> {
                    try {
                        AppStorage.Saved latest = storage.findReading(castId);
                        if (latest == null) return;
                        AppStorage.Saved saved = latest.withoutAiReading(readingId);
                        storage.save(saved);
                        if (current != null && current.id().equals(castId)) {
                            current = saved;
                            rerenderReadingAtCurrentPosition();
                        }
                    } catch (Exception error) { textFailure("无法删除解读", error); }
                }).show();
    }

    private void openReadingLink(String url) {
        Uri uri = Uri.parse(url);
        if (MarkdownPage.HOST.equalsIgnoreCase(uri.getHost())) {
            Knowledge.Note note = knowledge.get(uri.getQueryParameter("id"));
            if (note != null) openNote(note);
        } else if (MarkdownPage.webLink(url)) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (android.content.ActivityNotFoundException unavailable) { notifyUser("设备没有可打开链接的浏览器"); }
        }
    }

    private void rerenderReadingAtCurrentPosition() {
        if (!page.equals("reading")) return;
        ScrollView before = (ScrollView) body.getParent();
        int position = before.getScrollY();
        render();
        ScrollView after = (ScrollView) body.getParent();
        after.post(() -> after.scrollTo(0, position));
    }

    private void requestAiReading(Liuyao.Chart chart) {
        if (pendingAiCastId != null || current == null || current.aiReadings().size() >= AppStorage.MAX_AI_READINGS) return;
        String address = storage.settings.getString("endpoint", "");
        String model = storage.settings.getString("model", "");
        if (address.isEmpty() || model.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("配置 API").setMessage("接入兼容 Chat Completions 的服务需要 HTTPS 地址和模型名。")
                    .setPositiveButton("设置 AI 服务", (dialog, which) -> {
                        apiFromReading = true;
                        navigate("api");
                    }).setNegativeButton("关闭", null).show();
            return;
        }
        URI endpoint;
        try { endpoint = ApiClient.endpoint(address); }
        catch (IllegalArgumentException ex) { textFailure("API 地址无效", ex); return; }
        AppStorage.Saved requested = current;
        new AlertDialog.Builder(this).setTitle("发送这次占问给 API？")
                .setMessage("将向 " + endpoint + " 发送本次占问、已填写的性别、盘面、卦象描述，以及内置和导入知识库中与本卦、变卦对应的文献原文。资料较多时可能分多次请求。"
                        + (requested.questionHidden() ? "\n\n本卦的占问原文已隐藏，确认发送后 AI 仍会读取它。" : ""))
                .setNegativeButton("取消", null).setPositiveButton("发送", (dialog, which) -> {
                    Knowledge snapshot = knowledge.snapshot();
                    String prompt = ApiClient.configuredPrompt(storage.settings.getString("ai-prompt", ""));
                    String configuredKey;
                    try { configuredKey = storage.apiKeyFor(endpoint.toString()); }
                    catch (Exception error) { textFailure("无法读取保存的密钥", error); return; }
                    pendingAiCastId = requested.id();
                    rerenderReadingAtCurrentPosition();
                    work.submit(() -> {
                        try {
                            AiKnowledge sources = new AiKnowledge(snapshot, diagrams, chart);
                            String context = ApiClient.userContext(requested.question(), requested.topic(), chart,
                                    requested.target(), requested.gender());
                            ApiClient.Result supplement = ApiClient.complete(endpoint, model, configuredKey, prompt, context, sources, chart);
                            runOnUiThread(() -> {
                                if (isDestroyed()) return;
                                pendingAiCastId = null;
                                applySupplement(requested, supplement, model);
                                rerenderReadingAtCurrentPosition();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> {
                                if (isDestroyed()) return;
                                pendingAiCastId = null;
                                rerenderReadingAtCurrentPosition();
                                if (current != null && current.id().equals(requested.id()) && page.equals("reading")) {
                                    textFailure("API 解读失败", error);
                                }
                            });
                        }
                    });
                }).show();
    }

    private void applySupplement(AppStorage.Saved requested, ApiClient.Result supplement, String model) {
        try {
            AppStorage.Saved latest = storage.findReading(requested.id());
            if (latest == null || !latest.sameCast(requested.question(),
                    requested.topic(), requested.gender(), requested.time(), requested.lines())
                    || latest.aiReadings().size() >= AppStorage.MAX_AI_READINGS) return;
            AppStorage.AiReading reading = new AppStorage.AiReading(UUID.randomUUID().toString(), supplement.markdown(),
                    supplement.sources(), model, CalendarEngine.now());
            AppStorage.Saved saved = latest.withAiReading(reading);
            storage.save(saved);
            if (current != null && current.id().equals(saved.id())) {
                current = saved;
                selectedAiReading = reading.id();
            }
        } catch (Exception error) { textFailure("无法保存 AI 解读", error); }
    }

    private void showLibrary() {
        LibraryTree tree = new LibraryTree(knowledge.all(), importedOnly);
        while (tree.folder(libraryPath) == null) libraryPath = parentFolder(libraryPath);
        LibraryTree.Folder folder = tree.folder(libraryPath);
        if (libraryPath.isEmpty()) {
            body.addView(action("‹  更多", false, () -> navigate("more")));
            LinearLayout shelf = row();
            shelf.setGravity(Gravity.CENTER_VERTICAL);
            shelf.addView(title("六爻知识库", 29, DEEP), weight(1));
            TextView add = action(importing ? "导入中…" : "导入 Markdown", false, this::chooseMarkdownImport);
            add.setTextSize(13);
            enable(add, !importing);
            shelf.addView(add);
            spaced(body, shelf, 8);
            LinearLayout filters = row();
            filters.addView(action("内置古籍", !importedOnly, () -> filterLibrary(false)), weight(1));
            LinearLayout.LayoutParams importedSize = weight(1);
            importedSize.leftMargin = dp(7);
            filters.addView(action("已导入", importedOnly, () -> filterLibrary(true)), importedSize);
            spaced(body, filters, 13);
        } else {
            LinearLayout trail = row();
            trail.setGravity(Gravity.CENTER_VERTICAL);
            String parent = parentFolder(libraryPath);
            trail.addView(action(parent.isEmpty() ? "‹ 书架" : "‹ 上一级", false, () -> changeLibraryFolder(parent)));
            String[] names = libraryPath.split("/");
            if (!importedOnly) for (int i = 0; i < names.length; i++) names[i] = LibraryTree.displayName(names[i]);
            TextView path = label((importedOnly ? "已导入" : "内置古籍") + "  /  " + String.join("  /  ", names), 12, MUTED);
            path.setMaxLines(1);
            path.setEllipsize(TextUtils.TruncateAt.START);
            path.setPadding(dp(11), 0, dp(3), 0);
            trail.addView(path, weight(1));
            body.addView(trail, wide());
            spaced(body, title(folder.name, 27, DEEP), 12);
        }
        EditText input = field(libraryPath.isEmpty() ? "搜索书名、篇名或关键词" : "在此目录内搜索", searchQuery, true);
        spaced(body, input, 11);
        LinearLayout results = column();
        spaced(body, results, 6);
        populateNotes(results, tree, folder, 35);
        observe(input, query -> {
            searchQuery = query;
            populateNotes(results, tree, folder, 35);
        });
    }

    private void filterLibrary(boolean imported) {
        if (imported == importedOnly) return;
        saveLibraryScroll();
        importedOnly = imported;
        libraryPath = "";
        searchQuery = "";
        hideKeyboard();
        render();
    }

    private void changeLibraryFolder(String path) {
        saveLibraryScroll();
        libraryPath = path;
        searchQuery = "";
        hideKeyboard();
        render();
    }

    private static String parentFolder(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "" : path.substring(0, slash);
    }

    private String libraryScrollKey() {
        return (importedOnly ? "imported:" : "builtin:") + libraryPath + "\n" + searchQuery;
    }

    private void saveLibraryScroll() {
        if (page.equals("library") && pageScroll != null) libraryScroll.put(libraryScrollKey(), pageScroll.getScrollY());
    }

    private void populateNotes(LinearLayout results, LibraryTree tree, LibraryTree.Folder folder, int limit) {
        results.removeAllViews();
        if (searchQuery.trim().isEmpty()) {
            List<LibraryTree.Folder> directories = tree.directories(folder);
            if (folder.total == 0) {
                spaced(results, label(importedOnly ? "还没有导入笔记。" : "这个目录没有笔记。", 15, MUTED), 10);
                return;
            }
            for (LibraryTree.Folder child : directories) {
                String subtitle = (child.children.isEmpty() ? "" : child.children.size() + " 个目录  ·  ") + child.total + " 篇笔记";
                libraryRow(results, child.name, subtitle, 1, () -> changeLibraryFolder(child.path));
            }
            for (Knowledge.Note note : folder.notes) {
                boolean index = LibraryTree.isIndex(note.fileName());
                libraryRow(results, note.title(), index ? "目录索引" : "", 4, () -> openNote(note));
            }
            return;
        }
        List<Knowledge.Note> matches = knowledge.search(searchQuery.trim(), note -> tree.contains(folder, note), limit + 1);
        if (matches.isEmpty()) {
            spaced(results, label("没有匹配的笔记。", 15, MUTED), 10);
            return;
        }
        for (Knowledge.Note note : matches.subList(0, Math.min(limit, matches.size()))) {
            String provenance = !note.importFolder().isEmpty() ? note.importFolder()
                    : note.book().isEmpty() ? "" : note.book() + (note.volume().isEmpty() ? "" : " / " + note.volume());
            libraryRow(results, note.title(), provenance, 4, () -> openNote(note));
        }
        if (matches.size() > limit) spaced(results, action("查看更多笔记", false,
                () -> populateNotes(results, tree, folder, limit + 35)), 8);
    }

    private void libraryRow(LinearLayout results, String name, String detail, int icon, Runnable open) {
        LinearLayout item = row();
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setMinimumHeight(dp(62));
        item.setPadding(dp(11), dp(9), dp(12), dp(9));
        item.setBackground(touchSurface(SURFACE, 15, EDGE));
        item.setFocusable(true);
        ImageView glyph = mark(icon, icon == 1 ? JADE : 0xff8b653a, icon == 1 ? MIST : 0xfff5ebd9, 10, 22);
        LinearLayout.LayoutParams glyphSize = size(41, 41);
        glyphSize.rightMargin = dp(12);
        item.addView(glyph, glyphSize);
        LinearLayout text = column();
        text.addView(title(name, 17, INK), wide());
        if (!detail.isEmpty()) spaced(text, label(detail, 12, MUTED), 2);
        item.addView(text, weight(1));
        TextView arrow = label("›", 24, JADE);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.setGravity(Gravity.END);
        item.addView(arrow, size(22, -2));
        item.setOnClickListener(view -> open.run());
        spaced(results, item, 7);
    }

    private void openNote(Knowledge.Note note) {
        openNote(note, -1);
    }

    private void openNote(Knowledge.Note note, int caseLine) {
        openNote(note, caseLine, MarkdownPage.CASE_HEADING);
    }

    private void openNote(Knowledge.Note note, int line, String marker) {
        hideKeyboard();
        new KnowledgeReader(this, knowledge, diagrams, storage.settings, this::confirmRemoveNote, readingTypeface,
                this::chooseReadingFont).show(note, line, marker);
    }

    private void confirmRemoveNote(Knowledge.Note note) {
        new AlertDialog.Builder(this)
                .setTitle("移除这篇导入笔记？").setMessage(note.title()).setNegativeButton("取消", null)
                .setPositiveButton("移除", (confirmation, button) -> {
                    if (storage.deleteNote(note)) {
                        knowledge.remove(note.id());
                        if (page.equals("library")) {
                            saveLibraryScroll();
                            render();
                        }
                        else rerenderReadingAtCurrentPosition();
                    } else notifyUser("无法移除笔记");
                }).show();
    }

    private void chooseMarkdownImport() {
        if (importing) return;
        new AlertDialog.Builder(this).setTitle("导入 Markdown")
                .setItems(new String[]{"选择 Markdown 文件", "选择文件夹"}, (menu, option) -> pickMarkdown(option == 1))
                .setNegativeButton("取消", null).show();
    }

    private void pickMarkdown(boolean folder) {
        if (importing) return;
        Intent picker = new Intent(folder ? Intent.ACTION_OPEN_DOCUMENT_TREE : Intent.ACTION_OPEN_DOCUMENT);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (!folder) picker.addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(picker, folder ? REQUEST_MARKDOWN_FOLDER : REQUEST_MARKDOWN); }
        catch (Exception error) { textFailure("无法打开文件选择器", error); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request != REQUEST_MARKDOWN && request != REQUEST_MARKDOWN_FOLDER) || result != RESULT_OK || data == null) return;
        Uri tree = request == REQUEST_MARKDOWN_FOLDER ? data.getData() : null;
        Set<Uri> files = new LinkedHashSet<>();
        if (data.getData() != null) files.add(data.getData());
        ClipData selections = data.getClipData();
        if (selections != null) for (int i = 0; i < selections.getItemCount(); i++) files.add(selections.getItemAt(i).getUri());
        if (tree == null && files.isEmpty()) return;
        importing = true;
        if (page.equals("library")) {
            saveLibraryScroll();
            render();
        }
        work.submit(() -> {
            List<Knowledge.Note> notes = new ArrayList<>();
            List<String> failures = new ArrayList<>();
            String importedFolder = "";
            if (tree != null) {
                try {
                    importedFolder = FolderImport.read(getContentResolver(), storage, tree, notes, failures, MainActivity::readable);
                } catch (Exception failure) { failures.add(readable(failure)); }
            } else {
                for (Uri uri : files) {
                    String name = "未识别文件";
                    try {
                        name = documentName(uri);
                        try (InputStream stream = getContentResolver().openInputStream(uri)) {
                            notes.add(storage.importFile(name, stream));
                        }
                    } catch (Exception failure) { failures.add(name + " · " + readable(failure)); }
                }
            }
            String destination = importedFolder;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                importing = false;
                Set<String> unique = new LinkedHashSet<>();
                for (Knowledge.Note note : notes) { knowledge.put(note); unique.add(note.id()); }
                if (page.equals("library")) {
                    if (!notes.isEmpty()) {
                        importedOnly = true;
                        libraryPath = destination;
                        searchQuery = "";
                        libraryScroll.remove(libraryScrollKey());
                    }
                    render();
                }
                if (failures.isEmpty()) notifyUser(unique.isEmpty() ? "所选目录没有 Markdown 文件" : "已导入 " + unique.size() + " 篇 Markdown 笔记");
                else new AlertDialog.Builder(this).setTitle("已导入 " + unique.size() + " 篇笔记")
                        .setMessage(String.join("\n", failures.subList(0, Math.min(15, failures.size())))
                                + (failures.size() > 15 ? "\n另有 " + (failures.size() - 15) + " 项无法读取" : ""))
                        .setPositiveButton("关闭", null).show();
            });
        });
    }

    private String documentName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) return cursor.getString(0);
        }
        String name = uri.getLastPathSegment();
        return name == null ? "未命名文件" : name;
    }

    private void showHistory() {
        body.addView(title("历史卦例", 29, INK));
        List<AppStorage.Saved> records;
        try { records = storage.loadHistory(); }
        catch (Exception error) { spaced(body, label("读不到卦例。" + readable(error), 15, CINNABAR), 11); return; }
        if (records.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(label("六爻齐全后会自动保存到这里。", 15, MUTED));
            spaced(empty, action("起一卦", true, () -> navigate("cast")), 11);
            spaced(body, empty, 14);
            return;
        }
        for (AppStorage.Saved record : records) {
            LinearLayout item = savedCard(record);
            item.setBackground(touchSurface(SURFACE, 13, EDGE));
            spaced(item, recordActions(record), 7);
            item.setOnClickListener(view -> { current = record; navigate("reading"); });
            spaced(body, item, 8);
        }
    }

    private void showTrash() {
        pageHeading("卦例回收站", "更多", () -> navigate("more"));
        spaced(body, label("卦例移入后保留七天，到期自动删除。", 14, MUTED), 8);
        List<AppStorage.Saved> records;
        try { records = storage.loadTrash(); }
        catch (Exception error) { spaced(body, label("读不到回收站。" + readable(error), 15, CINNABAR), 11); return; }
        if (records.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(label("回收站为空", 16, MUTED));
            spaced(body, empty, 12);
            return;
        }
        for (AppStorage.Saved record : records) {
            LinearLayout item = savedCard(record);
            String expires = Instant.ofEpochMilli(AppStorage.expiry(record.trashedAt())).atOffset(ZoneOffset.ofHours(8)).format(DATE);
            spaced(item, label(expires + " 到期", 13, MUTED), 5);
            LinearLayout controls = row();
            controls.addView(action("恢复卦例", false, () -> restoreReading(record)), weight(1));
            LinearLayout.LayoutParams right = weight(1);
            right.leftMargin = dp(7);
            TextView remove = action("永久删除", false, () -> confirmPermanentDelete(record));
            remove.setTextColor(CINNABAR);
            controls.addView(remove, right);
            spaced(item, controls, 9);
            spaced(body, item, 8);
        }
    }

    private LinearLayout savedCard(AppStorage.Saved record) {
        Liuyao.Chart chart = new Liuyao.Chart(record.lines(), calendar.resolve(record.time(), record.ziRollover()));
        String name = Liuyao.name(chart.original);
        String visible = record.visibleQuestion();
        LinearLayout item = card();
        item.addView(savedHeading(record, visible.isEmpty() ? name : visible, 17), wide());
        String state = record.questionHidden() ? " · 占问已隐藏" : "";
        spaced(item, label(record.topic().label + " · " + name + " · " + record.time().format(DATE) + state, 13, MUTED), 4);
        return item;
    }

    private LinearLayout savedHeading(AppStorage.Saved record, String text, int size) {
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title(text, size, INK), weight(1));
        ImageButton visibility = new ImageButton(this);
        visibility.setImageDrawable(icon(record.questionHidden() ? ICON_EYE_CLOSED : ICON_EYE, JADE, 23));
        visibility.setScaleType(ImageView.ScaleType.CENTER);
        visibility.setBackground(touchSurface(record.questionHidden() ? MIST : SURFACE, 10, EDGE));
        visibility.setContentDescription(record.questionHidden() ? "显示占问" : "隐藏占问");
        visibility.setOnClickListener(ignored -> toggleSavedQuestion(record));
        LinearLayout.LayoutParams placement = size(46, 46);
        placement.leftMargin = dp(8);
        header.addView(visibility, placement);
        return header;
    }

    private void toggleSavedQuestion(AppStorage.Saved record) {
        try {
            AppStorage.Saved updated = storage.toggleQuestion(record.id());
            if (updated == null) { notifyUser("这条卦例已删除"); refreshSavedReading(); return; }
            if (draftId != null && draftId.equals(updated.id())) draftQuestionHidden = updated.questionHidden();
            if (current != null && current.id().equals(updated.id())) current = updated;
            refreshSavedReading();
        } catch (Exception failure) { textFailure("无法切换占问显示", failure); }
    }

    private View recordActions(AppStorage.Saved record) {
        LinearLayout panel = column();
        if (!record.remark().isEmpty()) {
            String visibleRemark = record.visibleReadingText(record.remark());
            TextView remark = label(page.equals("reading") ? visibleRemark : "备注 · " + visibleRemark, 14, INK);
            if (page.equals("reading")) {
                panel.addView(copyHeading("备注", 16, () -> visibleRemark), wide());
            }
            if (page.equals("history")) {
                remark.setMaxLines(3);
                remark.setEllipsize(TextUtils.TruncateAt.END);
            }
            panel.addView(remark, wide());
        }
        LinearLayout controls = row();
        controls.addView(action(record.remark().isEmpty() ? "添加备注" : "编辑备注", false, () -> editRemark(record)), weight(1));
        LinearLayout.LayoutParams right = weight(1);
        right.leftMargin = dp(7);
        controls.addView(action("删除卦例", false, () -> confirmMoveReadingToTrash(record)), right);
        spaced(panel, controls, record.remark().isEmpty() ? 0 : 6);
        return panel;
    }

    private void editRemark(AppStorage.Saved record) {
        EditText input = field("例如：事后应验、回看心得", record.remark(), false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        input.setMinLines(3);
        input.setMaxLines(7);
        LinearLayout holder = column();
        holder.setPadding(dp(20), dp(6), dp(20), dp(5));
        holder.addView(input, wide());
        new AlertDialog.Builder(this).setTitle("卦例备注").setView(holder)
                .setNegativeButton("取消", null).setPositiveButton("保存备注", (dialog, which) -> {
                    try {
                        AppStorage.Saved latest = storage.findReading(record.id());
                        if (latest == null) { notifyUser("这条卦例已删除"); return; }
                        AppStorage.Saved saved = latest.withRemark(input.getText().toString().trim());
                        storage.save(saved);
                        if (current != null && current.id().equals(saved.id())) current = saved;
                        refreshSavedReading();
                    } catch (Exception failure) { textFailure("无法保存备注", failure); }
                }).show();
    }

    private void confirmMoveReadingToTrash(AppStorage.Saved record) {
        new AlertDialog.Builder(this).setTitle("移入回收站？")
                .setMessage("这条卦例移入后可在七天内恢复。")
                .setNegativeButton("取消", null).setPositiveButton("移入回收站", (dialog, which) -> {
                    try {
                        if (!storage.moveToTrash(record.id())) { refreshSavedReading(); return; }
                        if (record.id().equals(draftId)) clearDraft();
                        notifyUser("已移入回收站");
                        if (current != null && current.id().equals(record.id())) {
                            current = null;
                            if (page.equals("reading")) { navigate("history"); return; }
                        }
                        refreshSavedReading();
                    } catch (Exception failure) { textFailure("无法移入回收站", failure); }
                }).show();
    }

    private void restoreReading(AppStorage.Saved record) {
        try {
            notifyUser(storage.restoreFromTrash(record.id()) ? "已恢复到历史卦例" : "这条卦例已到期或被删除");
            refreshSavedReading();
        } catch (Exception failure) { textFailure("无法恢复卦例", failure); }
    }

    private void confirmPermanentDelete(AppStorage.Saved record) {
        new AlertDialog.Builder(this).setTitle("永久删除这条卦例？")
                .setMessage("删除后无法恢复本次排盘、备注和已保存的解读。")
                .setNegativeButton("取消", null).setPositiveButton("永久删除", (dialog, which) -> {
                    try {
                        notifyUser(storage.deleteFromTrash(record.id()) ? "已永久删除" : "这条卦例已到期或被删除");
                        refreshSavedReading();
                    } catch (Exception failure) { textFailure("无法永久删除卦例", failure); }
                }).show();
    }

    private void refreshSavedReading() {
        if (page.equals("reading")) rerenderReadingAtCurrentPosition();
        else if (page.equals("history") || page.equals("trash")) {
            int position = pageScroll.getScrollY();
            render();
            ScrollView history = pageScroll;
            history.post(() -> history.scrollTo(0, position));
        }
    }

    private void pageHeading(String name, String backLabel, Runnable back) {
        body.addView(action("‹  " + backLabel, false, back));
        spaced(body, title(name, 29, INK), 8);
    }

    private void menuItem(String name, String summary, Runnable open) {
        LinearLayout item = menuRow(name, summary, open);
        item.setMinimumHeight(dp(59));
        item.setBackground(touchSurface(SURFACE, 13, EDGE));
        spaced(body, item, 7);
    }

    private LinearLayout menuRow(String name, String summary, Runnable open) {
        LinearLayout item = row();
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(14), dp(8), dp(13), dp(8));
        LinearLayout words = column();
        words.addView(title(name, 17, INK));
        if (!summary.isEmpty()) spaced(words, label(summary, 13, MUTED), 2);
        item.addView(words, weight(1));
        TextView chevron = label("›", 23, JADE);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(chevron);
        item.setOnClickListener(view -> open.run());
        return item;
    }

    private void showMore() {
        body.addView(title("更多", 29, INK));
        menuItem("设置", "", () -> navigate("settings"));
        menuItem("回收站", "", () -> navigate("trash"));
        menuItem("知识库", "", () -> navigate("library"));
    }

    private void settingHeading(String name) {
        pageHeading(name, "设置", () -> navigate("settings"));
    }

    private void showSettings() {
        pageHeading("设置", "更多", () -> navigate("more"));

        LinearLayout ai = settingsGroup("AI 解卦");
        String address = storage.settings.getString("endpoint", "");
        String model = storage.settings.getString("model", "");
        String connection = address.isEmpty() || model.isEmpty() ? "尚未配置"
                : ApiProvider.fromAddress(address).label + " · " + model;
        settingItem(ai, "API 连接", connection, () -> { apiFromReading = false; navigate("api"); });
        settingItem(ai, "API 密钥", "", () -> navigate("setting-keys"));
        settingItem(ai, "AI 解读提示词", storage.settings.contains("ai-prompt") ? "自定义" : "默认",
                () -> navigate("setting-prompt"));

        LinearLayout vibration = settingsGroup("摇卦震动");
        settingItem(vibration, "震动开关", shakeVibrationEnabled() ? "已开启" : "已关闭", () -> navigate("setting-vibration"));
        settingItem(vibration, "震动强度", adjustableVibrationStrength ? shakeVibrationStrength().label : "随设备系统",
                () -> navigate("setting-strength"));
        settingItem(vibration, "震动时长", shakeVibrationDuration() + " 毫秒", () -> navigate("setting-duration"));

        LinearLayout display = settingsGroup("排盘与阅读");
        settingItem(display, "排盘日界", storage.settings.getBoolean("zi-rollover", false) ? "23:00 子初换日" : "00:00 午夜换日",
                () -> navigate("setting-calendar"));
        settingItem(display, "阅读字体", readingFont.label, () -> navigate("setting-font"));
    }

    private LinearLayout settingsGroup(String caption) {
        TextView heading = title(caption, 16, JADE);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        spaced(body, heading, 15);
        LinearLayout section = column();
        section.setBackground(rounded(SURFACE, 13, EDGE));
        section.setClipToOutline(true);
        section.setPadding(dp(1), dp(1), dp(1), dp(1));
        spaced(body, section, 5);
        return section;
    }

    private void settingItem(LinearLayout section, String name, String summary, Runnable open) {
        if (section.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(EDGE);
            LinearLayout.LayoutParams dividerSize = size(-1, 1);
            dividerSize.setMargins(dp(14), 0, dp(14), 0);
            section.addView(divider, dividerSize);
        }
        LinearLayout item = menuRow(name, summary, open);
        item.setMinimumHeight(dp(53));
        item.setBackground(touchSurface(Color.TRANSPARENT, 0, 0));
        section.addView(item, wide());
    }

    private void leaveApiSettings() {
        String target = apiFromReading && current != null ? "reading" : "settings";
        apiFromReading = false;
        navigate(target);
    }

    private void showCalendarSetting() {
        settingHeading("排盘日界");
        LinearLayout section = card();
        section.addView(label("按北京时间排盘，月建在节气交接时切换。", 14, MUTED));
        Switch rollover = new Switch(this);
        rollover.setText("子初换日（23:00）");
        rollover.setTextColor(INK);
        rollover.setMinHeight(dp(48));
        rollover.setChecked(storage.settings.getBoolean("zi-rollover", false));
        rollover.setOnCheckedChangeListener((button, checked) -> storage.settings.edit().putBoolean("zi-rollover", checked).apply());
        spaced(section, rollover, 5);
        spaced(section, label("关闭时以 00:00 为日界。", 13, MUTED), 3);
        spaced(body, section, 10);
    }

    private void showFontSetting() {
        settingHeading("阅读字体");
        for (ReadingFont font : ReadingFont.values()) {
            menuItem(font.label, font == readingFont ? "当前字体" : "", () -> {
                setReadingFont(font);
                render();
            });
        }
    }

    private void showApiSettings() {
        pageHeading("API 连接", apiFromReading ? "卦盘" : "设置", this::leaveApiSettings);
        LinearLayout service = card();
        service.addView(title("模型连接", 18, INK));
        String originalAddress = storage.settings.getString("endpoint", "");
        String originalModel = storage.settings.getString("model", "");
        ApiProvider originalProvider = ApiProvider.fromAddress(originalAddress);
        ApiProvider initial = storage.settings.contains("endpoint") ? originalProvider : ApiProvider.DEEPSEEK;
        ApiProvider[] selected = {initial};
        EditText address = field("HTTPS 接口地址或基址", originalAddress.isEmpty() ? initial.address : originalAddress, true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setEnabled(initial == ApiProvider.CUSTOM);
        EditText model = field("模型名", originalModel, true);
        TextView provider = action(initial.label + " ▾", false, () -> {});
        provider.setOnClickListener(view -> {
            ApiProvider[] providers = ApiProvider.values();
            String[] names = new String[providers.length];
            for (int i = 0; i < providers.length; i++) names[i] = providers[i].label;
            new AlertDialog.Builder(this).setTitle("选择 API 厂商")
                    .setSingleChoiceItems(names, selected[0].ordinal(), (dialog, index) -> {
                        dialog.dismiss();
                        ApiProvider next = providers[index];
                        if (next == selected[0]) return;
                        String oldAddress = address.getText().toString();
                        String newAddress = next == originalProvider && !originalAddress.isEmpty()
                                ? originalAddress : next.address;
                        selected[0] = next;
                        provider.setText(next.label + " ▾");
                        address.setEnabled(next == ApiProvider.CUSTOM);
                        if (!ApiProvider.sameAddress(oldAddress, newAddress)) {
                            address.setText(newAddress);
                            model.setText(ApiProvider.sameAddress(newAddress, originalAddress) ? originalModel : "");
                        }
                        if (next == ApiProvider.CUSTOM) address.requestFocus();
                        else hideKeyboard();
                    }).setNegativeButton("取消", null).show();
        });
        spaced(service, label("厂商", 13, MUTED), 11);
        spaced(service, provider, 3);
        spaced(service, label("服务地址", 13, MUTED), 8);
        spaced(service, address, 3);
        spaced(service, label("模型名", 13, MUTED), 8);
        spaced(service, model, 3);
        spaced(body, service, 12);

        spaced(body, action("保存 API 设置", true, () -> {
            String newAddress = address.getText().toString().trim();
            String newModel = model.getText().toString().trim();
            try {
                newAddress = ApiClient.endpoint(newAddress).toString();
                if (newModel.isEmpty()) { model.setError("请输入服务提供的模型名"); return; }
                storage.saveApiSettings(newAddress, newModel);
                hideKeyboard();
                render();
                notifyUser("API 设置已保存");
            } catch (Exception error) { textFailure("无法保存 API 设置", error); }
        }), 10);

        if (apiFromReading) spaced(body, action("返回卦盘", false, this::leaveApiSettings), 8);
    }

    private void showKeySettings() {
        settingHeading("API 密钥");
        LinearLayout credentials = card();
        String endpoint = storage.settings.getString("endpoint", "");
        TextView status = label("", 13, MUTED);
        Runnable refresh = () -> updateApiKeyStatus(status, endpoint);
        spaced(credentials, action("管理 API 密钥", false, () -> showApiKeys(refresh)), 4);
        if (endpoint.isEmpty()) {
            spaced(credentials, label("保存 API 连接后即可添加该服务的密钥。", 14, MUTED), 7);
            spaced(credentials, action("配置 API 连接", false, () -> { apiFromReading = false; navigate("api"); }), 7);
        } else {
            refresh.run();
            spaced(credentials, status, 7);
            EditText name = field("密钥名称（可选）", "", true);
            name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
            EditText key = field("输入要新增的 API 密钥", "", true);
            key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            spaced(credentials, name, 8);
            spaced(credentials, key, 5);
            spaced(credentials, action("新增密钥", true, () -> {
                String cleartext = key.getText().toString().trim();
                if (cleartext.isEmpty()) { key.setError("请输入密钥"); return; }
                try {
                    storage.addApiKey(endpoint, name.getText().toString(), cleartext);
                    key.setText("");
                    name.setText("");
                    hideKeyboard();
                    refresh.run();
                    notifyUser("API 密钥已保存");
                } catch (Exception error) { textFailure("无法保存密钥", error); }
            }), 8);
        }
        spaced(body, credentials, 10);
    }

    private void showVibrationSetting() {
        settingHeading("震动开关");
        Switch enabled = new Switch(this);
        enabled.setText("摇卦时震动");
        enabled.setTextColor(INK);
        enabled.setMinHeight(dp(48));
        enabled.setChecked(shakeVibrationEnabled());
        enabled.setOnCheckedChangeListener((button, checked) -> {
            storage.settings.edit().putBoolean(SHAKE_VIBRATION_ENABLED, checked).apply();
            if (!checked) stopShakeVibration();
        });
        LinearLayout section = card();
        section.addView(enabled, wide());
        spaced(body, section, 10);
    }

    private void showVibrationStrengthSetting() {
        settingHeading("震动强度");
        if (!adjustableVibrationStrength) {
            spaced(body, label("此设备的震动强度由系统决定。", 14, MUTED), 8);
            return;
        }
        for (VibrationStrength strength : VibrationStrength.values()) {
            menuItem(strength.label, strength == shakeVibrationStrength() ? "当前强度" : "", () -> {
                storage.settings.edit().putInt(SHAKE_VIBRATION_STRENGTH, strength.ordinal()).apply();
                render();
            });
        }
        addVibrationPreview(body);
    }

    private void showVibrationDurationSetting() {
        settingHeading("震动时长");
        LinearLayout section = card();
        LinearLayout timing = row();
        timing.setGravity(Gravity.CENTER_VERTICAL);
        timing.addView(label("震动时长", 14, MUTED), weight(1));
        TextView duration = label(shakeVibrationDuration() + " 毫秒", 14, JADE);
        timing.addView(duration);
        spaced(section, timing, 9);
        SeekBar slider = new SeekBar(this);
        slider.setMax((MAX_SHAKE_VIBRATION_MS - MIN_SHAKE_VIBRATION_MS) / SHAKE_DURATION_STEP_MS);
        slider.setProgress((shakeVibrationDuration() - MIN_SHAKE_VIBRATION_MS) / SHAKE_DURATION_STEP_MS);
        slider.setContentDescription("震动时长");
        if (Build.VERSION.SDK_INT >= 30) slider.setStateDescription(duration.getText());
        section.addView(slider, size(-1, 44));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int millis = MIN_SHAKE_VIBRATION_MS + progress * SHAKE_DURATION_STEP_MS;
                storage.settings.edit().putInt(SHAKE_VIBRATION_DURATION, millis).apply();
                duration.setText(millis + " 毫秒");
                if (Build.VERSION.SDK_INT >= 30) slider.setStateDescription(duration.getText());
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });

        addVibrationPreview(section);
        spaced(body, section, 10);
    }

    private void addVibrationPreview(LinearLayout section) {
        TextView preview = action("试震一下", false, this::vibrateForShake);
        enable(preview, shakeVibrationEnabled() && shakeVibrator != null);
        spaced(section, preview, 8);
    }

    private void showPromptSettings() {
        settingHeading("AI 解读提示词");
        EditText editor = field("输入 AI 解读时使用的提示词",
                ApiClient.configuredPrompt(storage.settings.getString("ai-prompt", "")), false);
        editor.setGravity(Gravity.TOP);
        editor.setMinLines(9);
        editor.setMaxLines(14);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8000)});
        spaced(body, editor, 9);
        LinearLayout controls = row();
        controls.addView(action("恢复默认", false, () -> editor.setText(ApiClient.DEFAULT_PROMPT)), weight(1));
        LinearLayout.LayoutParams slot = weight(1);
        slot.leftMargin = dp(7);
        controls.addView(action("保存提示词", true, () -> {
            String prompt = editor.getText().toString().trim();
            if (prompt.isEmpty() || prompt.equals(ApiClient.DEFAULT_PROMPT)) storage.settings.edit().remove("ai-prompt").apply();
            else storage.settings.edit().putString("ai-prompt", prompt).apply();
            hideKeyboard();
            navigate("settings");
            notifyUser("提示词已保存");
        }), slot);
        spaced(body, controls, 8);
    }

    private void setReadingFont(ReadingFont font) {
        readingFont = font;
        readingTypeface = font.typeface(this);
        storage.settings.edit().putString("reading-font", font.name()).apply();
    }

    private void chooseReadingFont(Consumer<Typeface> onSelected) {
        ReadingFont[] fonts = ReadingFont.values();
        String[] names = new String[fonts.length];
        for (int i = 0; i < fonts.length; i++) names[i] = fonts[i].label;
        new AlertDialog.Builder(this).setTitle("选择阅读字体")
                .setSingleChoiceItems(names, readingFont.ordinal(), (dialog, index) -> {
                    dialog.dismiss();
                    if (readingFont == fonts[index]) return;
                    setReadingFont(fonts[index]);
                    onSelected.accept(readingTypeface);
                }).setNegativeButton("取消", null).show();
    }

    private ArrayAdapter<String> fontAdapter(String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void updateApiKeyStatus(TextView status, String endpoint) {
        try {
            ApiKeyRing ring = storage.apiKeys();
            ApiKeyRing.Entry key = ring.active(endpoint);
            if (key != null) status.setText("当前地址使用：" + key.name());
            else if (ring.containsAddress(endpoint)) status.setText("当前地址有已存密钥，请在列表选择一条使用。");
            else status.setText("当前地址尚无已存密钥。");
        } catch (Exception failure) {
            status.setText("暂时无法读取密钥列表。");
        }
    }

    private void showApiKeys(Runnable refresh) {
        try {
            List<ApiKeyRing.Entry> keys = storage.apiKeys().entries();
            AlertDialog list = new AlertDialog.Builder(this).setTitle("管理 API 密钥")
                    .setNegativeButton("关闭", null).create();
            if (keys.isEmpty()) list.setMessage("还没有保存密钥。");
            else {
                LinearLayout cards = column();
                cards.setPadding(dp(18), dp(4), dp(18), dp(8));
                for (ApiKeyRing.Entry key : keys) {
                    LinearLayout item = card();
                    LinearLayout keyHeader = row();
                    keyHeader.setGravity(Gravity.CENTER_VERTICAL);
                    keyHeader.addView(title(key.name(), 16, INK), weight(1));
                    if (key.active()) {
                        TextView status = label("已选用", 12, JADE);
                        status.setBackground(rounded(MIST, 7, 0));
                        status.setPadding(dp(8), dp(3), dp(8), dp(3));
                        keyHeader.addView(status);
                    }
                    item.addView(keyHeader, wide());
                    spaced(item, label(key.service(), 13, MUTED), 4);
                    if (!key.service().equals(key.endpoint())) spaced(item, label(key.endpoint(), 12, MUTED), 2);
                    spaced(item, action("操作 · " + key.name(), false, () -> {
                        list.dismiss();
                        showApiKeyActions(key, refresh);
                    }), 7);
                    spaced(cards, item, 8);
                }
                ScrollView scroller = new ScrollView(this);
                scroller.addView(cards, new ScrollView.LayoutParams(-1, -2));
                list.setView(scroller);
            }
            list.show();
        } catch (Exception failure) { textFailure("无法读取密钥列表", failure); }
    }

    private void showApiKeyActions(ApiKeyRing.Entry key, Runnable refresh) {
        String[] actions = {"查看这条密钥", "设为该地址使用的密钥", "删除这条密钥"};
        new AlertDialog.Builder(this).setTitle(key.name() + " · " + key.service()).setItems(actions, (dialog, which) -> {
            switch (which) {
                case 0 -> showStoredApiKey(key, refresh);
                case 1 -> {
                    try {
                        storage.selectApiKey(key.id());
                        refresh.run();
                        showApiKeys(refresh);
                    } catch (Exception failure) { textFailure("无法选用密钥", failure); }
                }
                case 2 -> confirmDeleteApiKey(key, refresh);
            }
        }).setNegativeButton("返回列表", (dialog, which) -> showApiKeys(refresh)).show();
    }

    private void showStoredApiKey(ApiKeyRing.Entry key, Runnable refresh) {
        try {
            String savedKey = storage.revealApiKey(key.id());
            TextView value = label(savedKey, 15, INK);
            value.setTypeface(Typeface.MONOSPACE);
            value.setTextIsSelectable(true);
            value.setPadding(dp(22), dp(10), dp(22), dp(14));
            ScrollView scroller = new ScrollView(this);
            scroller.addView(value, new ScrollView.LayoutParams(-1, -2));
            AlertDialog dialog = new AlertDialog.Builder(this).setTitle("API 密钥 · " + key.name())
                    .setView(scroller).setPositiveButton("返回列表", (ignored, which) -> showApiKeys(refresh)).create();
            if (dialog.getWindow() != null) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.show();
        } catch (Exception failure) { textFailure("无法查看密钥", failure); }
    }

    private void confirmDeleteApiKey(ApiKeyRing.Entry key, Runnable refresh) {
        new AlertDialog.Builder(this).setTitle("删除这条 API 密钥？")
                .setMessage("将从这台手机删除「" + key.name() + "」。\n" + key.service())
                .setNegativeButton("取消", (dialog, which) -> showApiKeys(refresh))
                .setPositiveButton("删除", (dialog, which) -> {
                    try {
                        storage.deleteApiKey(key.id());
                        refresh.run();
                        showApiKeys(refresh);
                        notifyUser("已删除「" + key.name() + "」");
                    }
                    catch (Exception failure) { textFailure("无法删除密钥", failure); }
                }).show();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private LinearLayout row() { return new LinearLayout(this); }
    private LinearLayout.LayoutParams wide() { return new LinearLayout.LayoutParams(-1, -2); }
    private LinearLayout.LayoutParams weight(float value) { return new LinearLayout.LayoutParams(0, -2, value); }
    private LinearLayout.LayoutParams size(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private void spaced(LinearLayout group, View item, int margin) {
        LinearLayout.LayoutParams params = wide();
        params.topMargin = dp(margin);
        group.addView(item, params);
    }

    private LinearLayout card() {
        LinearLayout section = column();
        section.setBackground(rounded(SURFACE, 16, EDGE));
        section.setPadding(dp(14), dp(12), dp(14), dp(12));
        return section;
    }

    private TextView label(String text, float size, int color) {
        TextView view = new TextView(this);
        view.setTypeface(Typeface.DEFAULT);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setLineSpacing(dp(2), 1);
        return view;
    }

    private TextView title(String text, float size, int color) {
        TextView view = label(text, size, color);
        view.setTypeface(headingTypeface, Typeface.BOLD);
        view.setIncludeFontPadding(false);
        return view;
    }

    private TextView readingLabel(String text, float size, int color) {
        TextView view = label(text, size, color);
        view.setTypeface(readingTypeface);
        NativeMarkdownView.spaceLines(view);
        return view;
    }

    private TextView action(String text, boolean primary, Runnable click) {
        TextView view = label(text, 15, primary ? Color.WHITE : JADE);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setBackground(touchSurface(primary ? JADE : SURFACE, 11, primary ? 0 : EDGE));
        view.setMinHeight(dp(45));
        view.setPadding(dp(9), dp(4), dp(9), dp(4));
        view.setFocusable(true);
        view.setOnClickListener(clicked -> click.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        return view;
    }

    private void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1 : 0.48f);
    }

    private EditText field(String hint, String text, boolean singleLine) {
        EditText field = new EditText(this);
        field.setTextColor(INK);
        field.setHintTextColor(MUTED);
        field.setTextSize(15);
        field.setSingleLine(singleLine);
        if (!singleLine) field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setTypeface(Typeface.DEFAULT);
        field.setPadding(dp(11), dp(8), dp(11), dp(8));
        field.setMinHeight(dp(46));
        field.setBackground(rounded(PAPER, 9, EDGE));
        field.setHint(hint);
        field.setText(text);
        return field;
    }

    private void observe(EditText view, java.util.function.Consumer<String> action) {
        view.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { action.accept(text.toString()); }
            @Override public void afterTextChanged(Editable text) {}
        });
    }

    private GradientDrawable rounded(int color, int radius, int border) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (border != 0) drawable.setStroke(dp(1), border);
        return drawable;
    }

    private GradientDrawable gradient(int from, int to, int radius) {
        GradientDrawable result = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        result.setCornerRadius(dp(radius));
        return result;
    }

    private RippleDrawable touchSurface(int color, int radius, int border) {
        return new RippleDrawable(ColorStateList.valueOf(0x24648c79), rounded(color, radius, border), null);
    }

    private ImageView mark(int shape, int color, int background, int radius, int scale) {
        ImageView mark = new ImageView(this);
        mark.setBackground(rounded(background, radius, 0));
        mark.setScaleType(ImageView.ScaleType.CENTER);
        mark.setImageDrawable(icon(shape, color, scale));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return mark;
    }

    private Drawable icon(int shape, int color, int scale) {
        Drawable icon = new Drawable() {
            private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();

            @Override public void draw(Canvas canvas) {
                int state = canvas.save();
                canvas.translate(getBounds().left, getBounds().top);
                canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
                ink.setColor(color);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(1.65f);
                ink.setStrokeCap(Paint.Cap.ROUND);
                ink.setStrokeJoin(Paint.Join.ROUND);
                switch (shape) {
                    case 0 -> {
                        canvas.drawLine(4, 7, 20, 7, ink);
                        canvas.drawLine(4, 12, 9, 12, ink);
                        canvas.drawLine(15, 12, 20, 12, ink);
                        canvas.drawLine(4, 17, 20, 17, ink);
                    }
                    case 1 -> {
                        canvas.drawRoundRect(5, 3, 20, 21, 2, 2, ink);
                        canvas.drawLine(9, 3, 9, 21, ink);
                        canvas.drawLine(12.5f, 8, 16.5f, 8, ink);
                        canvas.drawLine(12.5f, 12, 16.5f, 12, ink);
                    }
                    case 2 -> {
                        canvas.drawCircle(12, 12, 8.5f, ink);
                        canvas.drawLine(12, 7, 12, 12, ink);
                        canvas.drawLine(12, 12, 16, 14, ink);
                    }
                    case 3 -> {
                        canvas.drawLine(4, 7, 20, 7, ink);
                        canvas.drawLine(4, 12, 20, 12, ink);
                        canvas.drawLine(4, 17, 20, 17, ink);
                        ink.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(9, 7, 2.5f, ink);
                        canvas.drawCircle(15, 12, 2.5f, ink);
                        canvas.drawCircle(8, 17, 2.5f, ink);
                    }
                    case 4 -> {
                        ink.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(5, 12, 1.6f, ink);
                        canvas.drawCircle(12, 12, 1.6f, ink);
                        canvas.drawCircle(19, 12, 1.6f, ink);
                    }
                    case ICON_EYE, ICON_EYE_CLOSED -> {
                        path.reset();
                        path.moveTo(2.5f, 12);
                        path.cubicTo(7, 4.8f, 17, 4.8f, 21.5f, 12);
                        path.cubicTo(17, 19.2f, 7, 19.2f, 2.5f, 12);
                        path.close();
                        canvas.drawPath(path, ink);
                        canvas.drawCircle(12, 12, 2.6f, ink);
                        if (shape == ICON_EYE_CLOSED) {
                            ink.setStrokeWidth(4);
                            ink.setColor(MIST);
                            canvas.drawLine(4, 4, 20, 20, ink);
                            ink.setColor(color);
                            ink.setStrokeWidth(1.65f);
                            canvas.drawLine(4, 4, 20, 20, ink);
                        }
                    }
                    case ICON_COPY -> {
                        canvas.drawRoundRect(8, 8, 20, 21, 2, 2, ink);
                        path.reset();
                        path.moveTo(5, 16);
                        path.lineTo(5, 5);
                        path.quadTo(5, 3.5f, 6.5f, 3.5f);
                        path.lineTo(16, 3.5f);
                        canvas.drawPath(path, ink);
                    }
                    default -> {
                        path.reset();
                        path.moveTo(6, 3); path.lineTo(14, 3); path.lineTo(19, 8);
                        path.lineTo(19, 21); path.lineTo(6, 21); path.close();
                        path.moveTo(14, 3); path.lineTo(14, 8); path.lineTo(19, 8);
                        canvas.drawPath(path, ink);
                        canvas.drawLine(9, 12, 16, 12, ink);
                        canvas.drawLine(9, 16, 15, 16, ink);
                    }
                }
                canvas.restoreToCount(state);
            }

            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter filter) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return dp(scale); }
            @Override public int getIntrinsicHeight() { return dp(scale); }
        };
        icon.setBounds(0, 0, dp(scale), dp(scale));
        return icon;
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (focus != null && keyboard != null) keyboard.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private void notifyUser(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private static String readable(Exception error) {
        if (error instanceof java.nio.charset.CharacterCodingException) return "请选择 UTF-8 编码的 Markdown 文件";
        return error.getLocalizedMessage() != null ? error.getLocalizedMessage() : error.getClass().getSimpleName();
    }

    private void textFailure(String title, Exception error) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(readable(error)).setPositiveButton("关闭", null).show();
    }

    private final class CoinsView extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface inscription = Typeface.create("serif", Typeface.BOLD);
        private ValueAnimator animation;
        private float progress = 1;
        private int landingMask;

        CoinsView(Context context) { super(context); }

        boolean isTurning() { return animation != null; }

        void turn(int mask) {
            landingMask = mask;
            progress = 0;
            animation = ValueAnimator.ofFloat(0, 1);
            animation.setDuration(490);
            animation.setInterpolator(new android.view.animation.LinearInterpolator());
            animation.addUpdateListener(frame -> {
                progress = (float) frame.getAnimatedValue();
                invalidate();
            });
            animation.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator ended) {
                    animation = null;
                    progress = 1;
                    if (coins == CoinsView.this && page.equals("cast")) refreshCasting();
                }
            });
            animation.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (animation != null) {
                animation.removeAllListeners();
                animation.cancel();
                animation = null;
            }
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float center = getWidth() / 2f;
            float surface = getHeight() * .58f;
            float radius = Math.min(Math.min(dp(29), getWidth() / 9f), getHeight() * .33f);
            pen.setTextSize(radius * 0.42f);
            pen.setTextAlign(Paint.Align.CENTER);
            pen.setTypeface(inscription);
            for (int coin = 0; coin < 3; coin++) {
                float cx = center + (coin - 1) * radius * 2.55f;
                int exactMask = isTurning() ? landingMask : lastCoinMask;
                boolean back = exactMask >= 0 && (exactMask & (1 << coin)) != 0;
                float local = Math.min(1, Math.max(0, (progress - coin * .07f) / .86f));
                float lift = (float) Math.sin(Math.PI * local);
                float wobble = (float) Math.cos((6 - coin) * Math.PI * local);
                float width = 1f - lift * (1f - Math.max(.2f, Math.abs(wobble)));
                float cy = surface - lift * radius * .57f;
                if (local < .86f && wobble < 0) back = !back;
                pen.setColor(0x55471502);
                canvas.drawOval(cx - radius, surface + radius * .46f, cx + radius, surface + radius * 1.1f, pen);
                int saved = canvas.save();
                canvas.rotate((coin - 1) * 14 * lift + wobble * 12 * lift, cx, cy);
                canvas.scale(width, 1f, cx, cy);
                pen.setColor(back ? 0xffbb965b : 0xffe1bd83);
                canvas.drawCircle(cx, cy, radius, pen);
                pen.setColor(0xff8d6c42);
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(dp(1));
                canvas.drawCircle(cx, cy, radius * 0.82f, pen);
                pen.setStyle(Paint.Style.FILL);
                float hole = radius * 0.20f;
                pen.setColor(DEEP);
                canvas.drawRect(cx - hole, cy - hole, cx + hole, cy + hole, pen);
                if (exactMask >= 0) canvas.drawText(back ? "背" : "字", cx, cy - radius * 0.31f, pen);
                canvas.restoreToCount(saved);
            }
        }
    }

}
