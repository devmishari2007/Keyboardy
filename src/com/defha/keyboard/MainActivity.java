package com.defha.keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** «كيبوردي» settings app: enable the keyboard, test typing, and every
 *  setting in exactly one place, grouped by category. Arabic RTL first. */
public final class MainActivity extends Activity {
    private static final int REQ_BG_IMAGE = 101;
    private static final int REQ_EXPORT = 102;
    private static final int REQ_IMPORT = 103;

    private Prefs prefs;
    private LinearLayout content;
    private TextView titleView;
    private String currentScreen = "home";
    private String currentPhraseCategory = null;
    private final List<String> backStack = new ArrayList<>();

    // app palette (independent of keyboard theme)
    private static final int BG = Color.parseColor("#F4F6F9");
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.parseColor("#1C1E21");
    private static final int MUTED = Color.parseColor("#6B7280");
    private static final int ACCENT = Color.parseColor("#1F7AE0");

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));
        ImageButton back = new ImageButton(this);
        back.setImageDrawable(new MsIcons(this).sized(
                R.drawable.ic_ms_chevron_right, ACCENT, dp(26)));
        back.setContentDescription("رجوع");
        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setOnClickListener(v -> onBackPressed());
        header.addView(back);
        titleView = new TextView(this);
        titleView.setTextSize(21);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(TEXT);
        header.addView(titleView);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        show("home");
    }

    @Override protected void onResume() {
        super.onResume();
        show(currentScreen, false);
    }

    @Override public void onBackPressed() {
        if (!backStack.isEmpty()) {
            String prev = backStack.remove(backStack.size() - 1);
            show(prev, false);
        } else {
            super.onBackPressed();
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void show(String screen) { show(screen, true); }

    private void show(String screen, boolean push) {
        if (push && !screen.equals(currentScreen)) backStack.add(currentScreen);
        currentScreen = screen;
        content.removeAllViews();
        switch (screen) {
            case "appearance": titleView.setText("المظهر والثيمات"); buildAppearance(); break;
            case "typing": titleView.setText("الكتابة"); buildTyping(); break;
            case "suggestions": titleView.setText("الاقتراحات والتصحيح"); buildSuggestions(); break;
            case "sound": titleView.setText("الصوت والاهتزاز"); buildSound(); break;
            case "gestures": titleView.setText("الإيماءات"); buildGestures(); break;
            case "autotext": titleView.setText("الاختصارات (AutoText)"); buildAutoText(); break;
            case "dict": titleView.setText("القاموس المخصص"); buildDict(); break;
            case "smileys": titleView.setText("السمايلات"); buildSmileys(); break;
            case "domains": titleView.setText("النطاقات الشائعة"); buildDomains(); break;
            case "backup": titleView.setText("النسخ الاحتياطي"); buildBackup(); break;
            case "layout": titleView.setText("التخطيط والمقاسات"); buildLayout(); break;
            case "rows": titleView.setText("الصفوف الإضافية"); buildRows(); break;
            case "phrases": titleView.setText("عبارات مزخرفة"); buildPhrases(); break;
            case "phrasecat": titleView.setText(currentPhraseCategory == null
                    ? "عبارات" : currentPhraseCategory); buildPhraseCategory(); break;
            case "converter": titleView.setText("محوّل الزخرفة"); buildConverter(); break;
            case "clipboard": titleView.setText("الحافظة"); buildClipboard(); break;
            case "quickphrases": titleView.setText("صف العبارات السريعة");
                buildStringListEditor("quickphrases", prefs.quickPhrases(),
                        "عبارات تظهر في صف فوق الحروف وتُدرج بضغطة.",
                        "إضافة عبارة", list -> prefs.saveQuickPhrases(list)); break;
            case "quickemoji": titleView.setText("صف الإيموجي السريع");
                buildStringListEditor("quickemoji", prefs.quickEmoji(),
                        "إيموجي يظهر في صف فوق الحروف.",
                        "إضافة إيموجي", list -> prefs.saveQuickEmoji(list)); break;
            case "decorrow": titleView.setText("صف الزخارف");
                buildStringListEditor("decorrow", prefs.decorRow(),
                        "زخارف تزيينية تظهر في صف فوق الحروف.",
                        "إضافة زخرفة", list -> prefs.saveDecorRow(list)); break;
            default: titleView.setText("كيبوردي"); buildHome(); break;
        }
    }

    // ---------- small UI builders ----------

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);
        card.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        content.addView(card, lp);
        return card;
    }

    private TextView label(LinearLayout parent, String text, float size, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(6), 0, dp(6));
        parent.addView(tv);
        return tv;
    }

    private void navRow(LinearLayout parent, String title, String subtitle, String screen) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        label(texts, title, 16, TEXT, false).setPadding(0, 0, 0, 0);
        if (subtitle != null) label(texts, subtitle, 13, MUTED, false).setPadding(0, dp(2), 0, 0);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageView arrow = new ImageView(this);
        arrow.setImageDrawable(new MsIcons(this).sized(
                R.drawable.ic_ms_chevron_left, MUTED, dp(22)));
        arrow.setScaleType(ImageView.ScaleType.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(28), dp(28)));
        row.setOnClickListener(v -> show(screen));
        row.setTag(title + " " + (subtitle == null ? "" : subtitle));
        parent.addView(row);
    }

    private void switchRow(LinearLayout parent, String title, String subtitle,
                           String key, boolean def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        label(texts, title, 16, TEXT, false).setPadding(0, 0, 0, 0);
        if (subtitle != null) label(texts, subtitle, 13, MUTED, false).setPadding(0, dp(2), 0, 0);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBool(key, def));
        sw.setOnCheckedChangeListener((b, checked) -> prefs.putBool(key, checked));
        row.addView(sw);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        parent.addView(row);
    }

    private void sliderRow(LinearLayout parent, String title, String key,
                           int min, int max, int def, String suffix) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(8), 0, dp(8));
        final TextView value = label(box, "", 16, TEXT, false);
        value.setPadding(0, 0, 0, 0);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        int current = Prefs.clamp(prefs.getInt(key, def), min, max);
        bar.setProgress(current - min);
        value.setText(title + ": " + current + suffix);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = min + p;
                value.setText(title + ": " + v + suffix);
                if (fromUser) prefs.putInt(key, v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(bar);
        parent.addView(box);
    }

    private void choiceRow(LinearLayout parent, String title, String key,
                           String[] options, int def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        label(row, title, 16, TEXT, false).setPadding(0, 0, 0, 0);
        TextView value = new TextView(this);
        int current = Prefs.clamp(prefs.getInt(key, def), 0, options.length - 1);
        value.setText(options[current]);
        value.setTextSize(15);
        value.setTextColor(ACCENT);
        value.setGravity(Gravity.END);
        row.addView(value, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(options, (d, which) -> {
                    prefs.putInt(key, which);
                    value.setText(options[which]);
                })
                .show());
        parent.addView(row);
    }

    private Button actionButton(LinearLayout parent, String text, boolean primary,
                                View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(primary ? ACCENT : Color.parseColor("#E8EDF3"));
        b.setBackground(bg);
        b.setTextColor(primary ? Color.WHITE : TEXT);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(6);
        parent.addView(b, lp);
        return b;
    }

    // ---------- home ----------

    private boolean isKeyboardEnabled() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm == null) return false;
        for (InputMethodInfo info : imm.getEnabledInputMethodList())
            if (info.getPackageName().equals(getPackageName())) return true;
        return false;
    }

    private boolean isKeyboardSelected() {
        String current = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        return current != null && current.startsWith(getPackageName());
    }

    private void buildHome() {
        LinearLayout status = card();
        boolean enabled = isKeyboardEnabled();
        boolean selected = isKeyboardSelected();
        label(status, selected ? "كيبوردي هو الكيبورد الحالي ✓"
                : enabled ? "الكيبورد مفعّل، باقي اختياره"
                : "فعّل كيبوردي أولًا", 17, TEXT, true);
        label(status, "١) فعّل الكيبورد من إعدادات النظام\n٢) اختره كطريقة إدخال\n٣) جرّب الكتابة في الحقل بالأسفل",
                14, MUTED, false);
        if (!enabled) {
            actionButton(status, "١) تفعيل الكيبورد من الإعدادات", true, v -> {
                try {
                    startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                } catch (Exception e) {
                    toast("افتح الإعدادات ← النظام ← اللغات والإدخال ← لوحة المفاتيح");
                }
            });
        }
        if (!selected) {
            actionButton(status, enabled ? "٢) اختيار كيبوردي الآن" : "٢) اختيار طريقة الإدخال",
                    enabled, v -> {
                        InputMethodManager imm = (InputMethodManager)
                                getSystemService(INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showInputMethodPicker();
                    });
        }

        LinearLayout test = card();
        label(test, "تجربة الكتابة", 16, TEXT, true);
        final EditText field = new EditText(this);
        field.setHint("اكتب هنا لتجربة الكيبورد…");
        field.setMinLines(2);
        field.setGravity(Gravity.TOP);
        test.addView(field);

        LinearLayout whatsNew = card();
        label(whatsNew, "الجديد في 4.6 — تحسين وترتيب", 16, TEXT, true);
        label(whatsNew, "الإعدادات صارت بمجموعات واضحة مع بحث هنا وقفز سريع "
                + "داخل الكيبورد، واللوحات تفتح أسرع ولا تُبنى من جديد بلا داعٍ، "
                + "وتعلّم الكلمات يُحفظ على دفعات فلا يبطئ الكتابة. الترقيم أذكى: "
                + "النقطة تلتصق بكلمتك، ولا مسافات زائدة، ولا مسافة داخل "
                + "الأرقام العشرية والنطاقات. وكل ما كان يعمل باقٍ كما هو.", 14, MUTED, false);
        actionButton(whatsNew, "جرّب الكتابة الآن", false, v -> {
            field.requestFocus();
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(field,
                    InputMethodManager.SHOW_IMPLICIT);
        });

        // v4.6: settings grouped like the in-keyboard panel, with a
        // search field that filters the rows as you type
        LinearLayout searchCard = card();
        label(searchCard, "ابحث في الإعدادات", 16, TEXT, true);
        final EditText search = new EditText(this);
        search.setHint("مثال: حجم، حافظة، تلميحات…");
        search.setSingleLine(true);
        searchCard.addView(search);
        final List<LinearLayout> groupCards = new ArrayList<>();

        LinearLayout appearance = card(); groupCards.add(appearance);
        label(appearance, "المظهر", 15, ACCENT, true);
        navRow(appearance, "المظهر والثيمات", "ثيمات، ألوان، صورة خلفية", "appearance");
        navRow(appearance, "التخطيط والمقاسات", "ترتيب الحروف، ارتفاع الصف، يد واحدة، مقسم أفقي", "layout");
        navRow(appearance, "الصفوف الإضافية", "صف عبارات وإيموجي وزخارف فوق الحروف", "rows");

        LinearLayout writing = card(); groupCards.add(writing);
        label(writing, "الكتابة والتلميحات", 15, ACCENT, true);
        navRow(writing, "الكتابة", "لغة البدء، صف الأرقام، التسميات", "typing");
        navRow(writing, "الاقتراحات والتصحيح", "إكمال، تصحيح، تعلّم الكلمات، مسافات تلقائية", "suggestions");
        navRow(writing, "القاموس المخصص", "كلماتك الخاصة للاقتراحات", "dict");
        navRow(writing, "الاختصارات (AutoText)", "اختصار يتحول لنص كامل أثناء الكتابة", "autotext");
        navRow(writing, "النطاقات الشائعة", ".com والبريد عند الضغط المطول على @", "domains");

        LinearLayout tools = card(); groupCards.add(tools);
        label(tools, "الأدوات", 15, ACCENT, true);
        navRow(tools, "عبارات مزخرفة ومحوّل زخرفة", "عبارات جاهزة وتحويل نصك لأنماط مزخرفة", "phrases");
        navRow(tools, "السمايلات", "شبكة سمايلات قابلة للتحرير", "smileys");
        navRow(tools, "الصوت والاهتزاز", "صوت الضغط بأنماط مختلفة وقوة الاهتزاز", "sound");
        navRow(tools, "الإيماءات", "سحب بأربعة اتجاهات وتبديل اللغة بسحب المسافة", "gestures");

        LinearLayout data = card(); groupCards.add(data);
        label(data, "الحافظة والبيانات", 15, ACCENT, true);
        navRow(data, "الحافظة", "لصق وسجل محلي لآخر ما نسخته أثناء الكتابة", "clipboard");
        navRow(data, "النسخ الاحتياطي", "تصدير واستيراد كل شيء في ملف واحد", "backup");

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable t) {
                String query = t == null ? "" : t.toString();
                for (LinearLayout group : groupCards) {
                    boolean anyVisible = false;
                    for (int i = 0; i < group.getChildCount(); i++) {
                        View child = group.getChildAt(i);
                        Object tag = child.getTag();
                        if (tag instanceof String) {
                            boolean match = Logic.settingsMatches(query,
                                    (String) tag, "");
                            child.setVisibility(match ? View.VISIBLE : View.GONE);
                            if (match) anyVisible = true;
                        }
                    }
                    group.setVisibility(anyVisible ? View.VISIBLE : View.GONE);
                }
            }
        });

        LinearLayout about = card();
        label(about, "كيبوردي v4.6 — كل شيء يعمل على جهازك محليًا، بدون إنترنت وبدون تتبع. "
                + "أيقونات الواجهة: Material Symbols من Google (Apache-2.0).",
                13, MUTED, false);

        LinearLayout devInfo = card();
        devInfo.addView(DeveloperInfo.build(this, true, TEXT, MUTED,
                Color.parseColor("#F4F6F9"), Color.parseColor("#E2E8F0"),
                ACCENT, "Keyboardy"));
    }

    // ---------- appearance ----------

    private void buildAppearance() {
        LinearLayout themes = card();
        label(themes, "الثيمات الجاهزة", 16, TEXT, true);
        LinearLayout row = null;
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                themes.addView(row);
            }
            final Prefs.Theme theme = Prefs.THEMES[i];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(6), dp(8), dp(6), dp(8));
            // mini preview: background with three key chips
            LinearLayout preview = new LinearLayout(this);
            preview.setOrientation(LinearLayout.HORIZONTAL);
            preview.setGravity(Gravity.CENTER);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setColor(theme.bg);
            pbg.setCornerRadius(dp(10));
            if (theme.id.equals(prefs.theme())) pbg.setStroke(dp(3), ACCENT);
            preview.setBackground(pbg);
            preview.setPadding(dp(6), dp(10), dp(6), dp(10));
            for (int k = 0; k < 3; k++) {
                View chip = new View(this);
                GradientDrawable cbg = new GradientDrawable();
                cbg.setColor(k == 2 ? theme.accent : theme.key);
                cbg.setCornerRadius(dp(5));
                chip.setBackground(cbg);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(20), dp(16));
                clp.setMargins(dp(2), 0, dp(2), 0);
                preview.addView(chip, clp);
            }
            cell.addView(preview, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            TextView name = new TextView(this);
            name.setText(theme.name);
            name.setTextSize(13);
            name.setTextColor(TEXT);
            name.setGravity(Gravity.CENTER);
            cell.addView(name);
            cell.setOnClickListener(v -> {
                prefs.putString(Prefs.THEME, theme.id);
                show("appearance", false);
            });
            row.addView(cell, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }

        LinearLayout colors = card();
        label(colors, "ألوان مخصصة (تتقدّم على الثيم)", 16, TEXT, true);
        Prefs.Theme eff = prefs.effectiveTheme();
        colorRow(colors, "خلفية الكيبورد", Prefs.CUSTOM_BG, eff.bg);
        colorRow(colors, "لون المفاتيح", Prefs.CUSTOM_KEY, eff.key);
        colorRow(colors, "مفاتيح الوظائف", Prefs.CUSTOM_KEY_FUNC, eff.keyFunc);
        colorRow(colors, "لون الخط", Prefs.CUSTOM_TEXT, eff.text);
        colorRow(colors, "التسميات الصغيرة", Prefs.CUSTOM_HINT, eff.hint);
        colorRow(colors, "لون التمييز (Enter)", Prefs.CUSTOM_ACCENT, eff.accent);
        colorRow(colors, "خلفية الاقتراحات", Prefs.CUSTOM_SUGGEST_BG, eff.suggestBg);
        colorRow(colors, "خط الاقتراحات", Prefs.CUSTOM_SUGGEST_TEXT, eff.suggestText);
        actionButton(colors, "إلغاء الألوان المخصصة", false, v -> {
            prefs.clearCustomColors();
            show("appearance", false);
        });

        LinearLayout bgCard = card();
        label(bgCard, "صورة خلفية", 16, TEXT, true);
        label(bgCard, prefs.bgImage().length() > 0
                ? "توجد صورة خلفية مختارة" : "اختر صورة من معرضك لتكون خلفية الكيبورد",
                13, MUTED, false);
        actionButton(bgCard, "اختيار صورة من المعرض", false, v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_BG_IMAGE);
        });
        if (prefs.bgImage().length() > 0) {
            actionButton(bgCard, "إزالة صورة الخلفية", false, v -> {
                new File(getFilesDir(), prefs.bgImage()).delete();
                prefs.putString(Prefs.BG_IMAGE, "");
                show("appearance", false);
            });
        }
        sliderRow(bgCard, "شفافية الصورة", Prefs.BG_OPACITY, 10, 100, 100, "%");
        sliderRow(bgCard, "تعتيم الصورة", Prefs.BG_DIM, 0, 90, 25, "%");

        LinearLayout size = card();
        label(size, "الحجم والشكل", 16, TEXT, true);
        sliderRow(size, "حجم خط الحرف", Prefs.FONT_SCALE, 70, 140, 100, "%");
        sliderRow(size, "حجم التلميحات الصغيرة", Prefs.HINT_SCALE, 60, 160, 100, "%");
        label(size, "ارتفاع الصف والفجوات والحواف في «التخطيط والمقاسات».",
                13, MUTED, false);
    }

    private void colorRow(LinearLayout parent, String title, String key, int current) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        label(row, title, 16, TEXT, false).setPadding(0, 0, 0, 0);
        View swatch = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(current);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), Color.parseColor("#C9CED6"));
        swatch.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(30));
        lp.setMarginStart(dp(12));
        // push swatch to the end
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(swatch, lp);
        row.setOnClickListener(v -> showColorPicker(title, key, current));
        parent.addView(row);
    }

    private void showColorPicker(String title, String key, int current) {
        int[] palette = {
            0xFFFFFFFF, 0xFFF4F6F9, 0xFFECEFF3, 0xFFD5DAE1, 0xFF8A919C, 0xFF45454A,
            0xFF2B2B2E, 0xFF14161A, 0xFF000000, 0xFF1F7AE0, 0xFF4DA3FF, 0xFF0E2A4A,
            0xFF2FD68F, 0xFF1C4A3A, 0xFFE5488C, 0xFFF8C8DC, 0xFFE8B93C, 0xFFF5D98B,
            0xFFB388FF, 0xFF3B2560, 0xFFFF9F0A, 0xFFFF3B30, 0xFF7CD4FC, 0xFF33291A
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(4));
        final int[] chosen = {current};
        final View preview = new View(this);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(current);
        pbg.setCornerRadius(dp(10));
        preview.setBackground(pbg);
        box.addView(preview, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        LinearLayout gridRow = null;
        for (int i = 0; i < palette.length; i++) {
            if (i % 6 == 0) {
                gridRow = new LinearLayout(this);
                gridRow.setOrientation(LinearLayout.HORIZONTAL);
                box.addView(gridRow);
            }
            final int color = palette[i];
            View cell = new View(this);
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(color);
            cbg.setCornerRadius(dp(8));
            cbg.setStroke(dp(1), Color.parseColor("#C9CED6"));
            cell.setBackground(cbg);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            clp.setMargins(dp(3), dp(3), dp(3), dp(3));
            cell.setLayoutParams(clp);
            cell.setOnClickListener(v -> {
                chosen[0] = color;
                pbg.setColor(color);
            });
            gridRow.addView(cell);
        }
        // RGB sliders for any custom color
        String[] channels = {"أحمر", "أخضر", "أزرق"};
        for (int ch = 0; ch < 3; ch++) {
            final int channel = ch;
            TextView lab = new TextView(this);
            lab.setText(channels[ch]);
            lab.setTextColor(TEXT);
            box.addView(lab);
            SeekBar bar = new SeekBar(this);
            bar.setMax(255);
            bar.setProgress(ch == 0 ? Color.red(current)
                    : ch == 1 ? Color.green(current) : Color.blue(current));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    if (!fromUser) return;
                    int r = channel == 0 ? p : Color.red(chosen[0]);
                    int g = channel == 1 ? p : Color.green(chosen[0]);
                    int b = channel == 2 ? p : Color.blue(chosen[0]);
                    chosen[0] = Color.rgb(r, g, b);
                    pbg.setColor(chosen[0]);
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            box.addView(bar);
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    prefs.putInt(key, chosen[0]);
                    show("appearance", false);
                })
                .setNeutralButton("افتراضي الثيم", (d, w) -> {
                    prefs.remove(key);
                    show("appearance", false);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    // ---------- typing / suggestions / sound / gestures ----------

    private void buildTyping() {
        LinearLayout c = card();
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        langRow.setPadding(0, dp(10), 0, dp(10));
        label(langRow, "لغة البدء", 16, TEXT, false).setPadding(0, 0, 0, 0);
        TextView langValue = new TextView(this);
        langValue.setText("en".equals(prefs.language()) ? "English" : "العربية");
        langValue.setTextColor(ACCENT);
        langValue.setTextSize(15);
        langValue.setGravity(Gravity.END);
        langRow.addView(langValue, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        langRow.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("لغة البدء")
                .setItems(new String[]{"العربية", "English"}, (d, which) -> {
                    prefs.putString(Prefs.LANGUAGE, which == 1 ? "en" : "ar");
                    langValue.setText(which == 1 ? "English" : "العربية");
                }).show());
        c.addView(langRow);
        switchRow(c, "شريط التحرير فوق الكيبورد",
                "تحديد ونسخ وقص ولصق وحافظة فوق الحروف، يُبدَّل أيضًا من بلاطته بإعدادات الكيبورد",
                Prefs.EDIT_BAR_ON, false);
        switchRow(c, "الحروف البديلة بالضغط المطول", "أ إ آ والتشكيل والرموز فوق المفاتيح",
                Prefs.POPUP_ALT, true);
        switchRow(c, "التسميات الصغيرة", "أرقام ورموز صغيرة على زاوية المفاتيح",
                Prefs.SHOW_HINTS, true);
        switchRow(c, "أزرار الصوت لنقل المؤشر", "رفع الصوت لليسار وخفضه لليمين أثناء الكتابة",
                Prefs.VOLUME_KEYS_CURSOR, false);
        sliderRow(c, "مدة الضغط المطول للبدائل", Prefs.LONG_PRESS_MS, 200, 600, 320, "ms");
        choiceRow(c, "أسهم المؤشر في الشريط", Prefs.CURSOR_ARROWS,
                Prefs.CURSOR_ARROWS_NAMES, 0);
        switchRow(c, "إنجليزية تلقائيًا في البريد والروابط وكلمات المرور",
                "يعود للعربية في الحقول العادية", Prefs.AUTO_EN_FIELDS, false);
        switchRow(c, "إرسال بحث تلقائي عند اختيار اقتراح",
                "في حقول البحث فقط", Prefs.AUTO_SUBMIT_SEARCH, false);
        LinearLayout spaceRow = new LinearLayout(this);
        spaceRow.setOrientation(LinearLayout.HORIZONTAL);
        spaceRow.setGravity(Gravity.CENTER_VERTICAL);
        spaceRow.setPadding(0, dp(10), 0, dp(10));
        label(spaceRow, "اسم اللغة على المسافة", 16, TEXT, false).setPadding(0, 0, 0, 0);
        TextView spaceValue = new TextView(this);
        spaceValue.setText("العربية / English");
        spaceValue.setTextColor(ACCENT);
        spaceValue.setTextSize(15);
        spaceValue.setGravity(Gravity.END);
        spaceRow.addView(spaceValue, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(spaceRow);
        label(c, "تلميحات: الحرف يُكتب لحظة لمسه، والانزلاق لمفتاح مجاور يبدّله. "
                + "ضغط مطول على الحرف للبدائل والأرقام، وعلى Shift للحروف الكبيرة الدائمة، "
                + "وعلى النقطة للنطاقات، وعلى الحذف لحذف متسارع يتحول لحذف كلمات، "
                + "وعلى المسافة للإدخال الصوتي، وسحبها يمينًا أو يسارًا يبدّل اللغة "
                + "بين العربية وEnglish. التشكيل والزخرفة والحافظة والإعدادات في "
                + "لوحة الأدوات (زر القائمة فوق)، والكيبورد ثابت مكانه لا يتحرك.", 13, MUTED, false);
    }

    private void buildSuggestions() {
        LinearLayout c = card();
        choiceRow(c, "حجم شريط الاقتراحات", Prefs.SUGGEST_SIZE,
                Prefs.SUGGEST_SIZE_NAMES, prefs.suggestSize());
        switchRow(c, "اقتراح الكلمة التالية", "يتعلم من ترتيب كلماتك على جهازك فقط",
                Prefs.BIGRAM_ON, true);
        sliderRow(c, "عدد الاقتراحات", Prefs.SUGGEST_COUNT, 3, 10, 5, "");
        switchRow(c, "تعلّم كلماتي", "الكلمات التي تكتبها تظهر لاحقًا في الاقتراحات",
                Prefs.LEARN_WORDS, true);
        switchRow(c, "تصحيح تلقائي", "استبدال الكلمة الخاطئة عند إنهائها بمسافة",
                Prefs.AUTO_CORRECT, false);
        switchRow(c, "إصلاحات سريعة", "مثل teh ← the و انشاء ← إن شاء",
                Prefs.QUICK_FIXES, true);
        switchRow(c, "الاختصارات أثناء الكتابة", "تفعيل AutoText عند إنهاء الاختصار بمسافة",
                Prefs.AUTO_TEXT_ON, true);
        switchRow(c, "حرف كبير تلقائي", "بداية الجمل في الإنجليزية",
                Prefs.AUTO_CAP, true);
        switchRow(c, "مسافة تلقائية بعد الترقيم", "مسافة قبل الحرف التالي بعد . ، ؟ !",
                Prefs.AUTO_SPACE, true);
        switchRow(c, "مسافتان = نقطة", "ضغط المسافة مرتين يضع نقطة ومسافة",
                Prefs.DOUBLE_SPACE_PERIOD, true);
        actionButton(c, "مسح الكلمات المتعلمة واقتراحات الكلمة التالية", false, v -> {
            prefs.clearLearned();
            prefs.remove(Prefs.DATA_BIGRAM);
            toast("تم المسح");
        });
    }

    private void buildSound() {
        LinearLayout c = card();
        choiceRow(c, "صوت الضغط", Prefs.SOUND_STYLE, Prefs.SOUND_NAMES, 1);
        sliderRow(c, "حجم الصوت", Prefs.SOUND_VOLUME, 0, 100, 60, "%");
        switchRow(c, "الاهتزاز عند الضغط", null, Prefs.VIBRATE, true);
        sliderRow(c, "مدة الاهتزاز (مللي ثانية)", Prefs.VIBRATE_MS, 1, 120, 18, "");
        label(c, "الأصوات مولّدة داخل التطبيق، لا توجد ملفات صوتية خارجية.", 13, MUTED, false);
    }

    private void buildGestures() {
        LinearLayout c = card();
        label(c, "اسحب على الكيبورد نفسه لتنفيذ الإجراء", 14, MUTED, false);
        choiceRow(c, "سحب لليسار", Prefs.GESTURE_LEFT, Prefs.GESTURE_NAMES, 0);
        choiceRow(c, "سحب لليمين", Prefs.GESTURE_RIGHT, Prefs.GESTURE_NAMES, 0);
        choiceRow(c, "سحب للأعلى", Prefs.GESTURE_UP, Prefs.GESTURE_NAMES, 0);
        choiceRow(c, "سحب للأسفل", Prefs.GESTURE_DOWN, Prefs.GESTURE_NAMES, 0);
        sliderRow(c, "حساسية السحب", Prefs.GESTURE_SENSITIVITY, 50, 200, 100, "%");
        label(c, "سحب المسافة يمينًا أو يسارًا يبدّل اللغة بين العربية وEnglish "
                + "(مرة واحدة لكل سحبة، وبلا كتابة مسافة). تحريك المؤشر من "
                + "لوحة الأدوات، والكيبورد ثابت لا يقفز ولا يتجمع.", 13, MUTED, false);
    }

    // ---------- editors ----------

    private void buildAutoText() {
        LinearLayout c = card();
        label(c, "اكتب الاختصار ثم مسافة فيتحول للنص الكامل. مثال: سس ← السلام عليكم…",
                13, MUTED, false);
        Map<String, String> map = prefs.autoText();
        for (Map.Entry<String, String> e : map.entrySet()) {
            final String shortcut = e.getKey();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            label(texts, shortcut, 16, TEXT, true).setPadding(0, 0, 0, 0);
            label(texts, e.getValue(), 13, MUTED, false).setPadding(0, dp(2), 0, 0);
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(v -> editAutoText(shortcut, map.get(shortcut)));
            c.addView(row);
        }
        actionButton(c, "إضافة اختصار جديد", true, v -> editAutoText(null, null));
    }

    private void editAutoText(String shortcut, String expansion) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        EditText shortField = new EditText(this);
        shortField.setHint("الاختصار (بدون مسافات)");
        if (shortcut != null) shortField.setText(shortcut);
        box.addView(shortField);
        EditText textField = new EditText(this);
        textField.setHint("النص الكامل");
        if (expansion != null) textField.setText(expansion);
        box.addView(textField);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(shortcut == null ? "اختصار جديد" : "تحرير الاختصار")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String s = shortField.getText().toString().trim();
                    String t = textField.getText().toString().trim();
                    if (s.length() == 0 || t.length() == 0 || s.contains(" ")) {
                        toast("الاختصار كلمة واحدة بدون مسافات، والنص لا يكون فارغًا");
                        return;
                    }
                    Map<String, String> map = new LinkedHashMap<>(prefs.autoText());
                    if (shortcut != null && !shortcut.equals(s)) map.remove(shortcut);
                    map.put(s, t);
                    prefs.saveAutoText(map);
                    show("autotext", false);
                })
                .setNegativeButton("إلغاء", null);
        if (shortcut != null) {
            builder.setNeutralButton("حذف", (d, w) -> {
                Map<String, String> map = new LinkedHashMap<>(prefs.autoText());
                map.remove(shortcut);
                prefs.saveAutoText(map);
                show("autotext", false);
            });
        }
        builder.show();
    }

    private void buildDict() {
        buildStringListEditor("dict", prefs.customDict(),
                "كلماتك الخاصة تظهر في الاقتراحات قبل القاموس المدمج.",
                "إضافة كلمة", list -> prefs.saveCustomDict(list));
    }

    private void buildDomains() {
        buildStringListEditor("domains", prefs.domains(),
                "تظهر في حقول البريد والروابط، وبالضغط المطول على زر النقطة.",
                "إضافة نطاق", list -> prefs.saveDomains(list));
    }

    private interface ListSaver { void save(List<String> list); }

    private void buildStringListEditor(String screen, List<String> items, String hint,
                                       String addLabel, ListSaver saver) {
        LinearLayout c = card();
        label(c, hint, 13, MUTED, false);
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            label(row, items.get(i), 16, TEXT, false).setPadding(0, 0, 0, 0);
            View spacer = new View(this);
            row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            TextView edit = new TextView(this);
            edit.setText("تحرير");
            edit.setTextColor(ACCENT);
            edit.setTextSize(14);
            row.addView(edit);
            row.setOnClickListener(v -> editListItem(screen, items, index, saver));
            c.addView(row);
        }
        actionButton(c, addLabel, true, v -> editListItem(screen, items, -1, saver));
    }

    private void editListItem(String screen, List<String> items, int index, ListSaver saver) {
        EditText field = new EditText(this);
        field.setHint("النص");
        if (index >= 0) field.setText(items.get(index));
        field.setPadding(dp(16), dp(12), dp(16), dp(12));
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(index < 0 ? "إضافة" : "تحرير")
                .setView(field)
                .setPositiveButton("حفظ", (d, w) -> {
                    String value = field.getText().toString().trim();
                    if (value.length() == 0) return;
                    List<String> list = new ArrayList<>(items);
                    if (index >= 0) list.set(index, value);
                    else list.add(value);
                    saver.save(list);
                    show(screen, false);
                })
                .setNegativeButton("إلغاء", null);
        if (index >= 0) {
            builder.setNeutralButton("حذف", (d, w) -> {
                List<String> list = new ArrayList<>(items);
                list.remove(index);
                saver.save(list);
                show(screen, false);
            });
        }
        builder.show();
    }

    private void buildSmileys() {
        LinearLayout c = card();
        label(c, "هذه شبكتك الخاصة وتظهر أول قسم في لوحة الإيموجي. اضغط أي خانة لتحريرها.",
                13, MUTED, false);
        List<String> smileys = prefs.smileys();
        LinearLayout row = null;
        for (int i = 0; i < smileys.size(); i++) {
            if (i % 6 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                c.addView(row);
            }
            final int index = i;
            Button b = new Button(this);
            b.setText(smileys.get(i));
            b.setTextSize(smileys.get(i).length() > 3 ? 12 : 19);
            b.setAllCaps(false);
            b.setBackgroundColor(Color.parseColor("#EEF2F7"));
            b.setTextColor(TEXT);
            b.setPadding(0, dp(8), 0, dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> editListItem("smileys", smileys, index,
                    list -> prefs.saveSmileys(list)));
            row.addView(b);
        }
        actionButton(c, "إضافة سمايل", true, v -> editListItem("smileys", smileys, -1,
                list -> prefs.saveSmileys(list)));
        actionButton(c, "استعادة الافتراضية", false, v -> {
            prefs.remove(Prefs.DATA_SMILEYS);
            show("smileys", false);
        });
    }


    // ---------- v2.0 screens ----------

    private void buildLayout() {
        LinearLayout c = card();
        label(c, "ترتيب الحروف العربية", 16, TEXT, true);
        choiceRow(c, "التخطيط العربي", Prefs.AR_LAYOUT, Prefs.AR_LAYOUT_NAMES, 2);
        label(c, "الفاخر 11/11/10: ض ص ث ق ف غ ع ه خ ح ج / ش س ي ب ل ا ت ن م ك ط / "
                + "ذ ء ؤ ر ى ة و ز ظ د — وأرقام صغيرة فوق الصف الأول وبدائل بالضغط المطول. "
                + "تخطيط الجوال 10/10/9 والقياسي 101 باقيان كخيارين.",
                13, MUTED, false);
        switchRow(c, "صف أرقام دائم", "فوق الحروف في العربية والإنجليزية",
                Prefs.NUMBER_ROW, false);

        LinearLayout size = card();
        label(size, "مقاسات اللوحة", 16, TEXT, true);
        sliderRow(size, "ارتفاع صف المفاتيح (صغير 48 • متوسط 52 • كبير 56)", Prefs.ROW_HEIGHT_DP, 44, 64,
                prefs.rowHeightDp(), "dp");
        sliderRow(size, "فجوة أفقية", Prefs.GAP_H, 0, 10, prefs.gapHDp(), "");
        sliderRow(size, "فجوة عمودية", Prefs.GAP_V, 0, 12, prefs.gapVDp(), "");
        sliderRow(size, "استدارة الحواف", Prefs.CORNER, 0, 24, 8, "");

        LinearLayout board = card();
        label(board, "عرض اللوحة", 16, TEXT, true);
        choiceRow(board, "وضع العرض", Prefs.BOARD_MODE, Prefs.BOARD_MODE_NAMES, 0);
        sliderRow(board, "عرض وضع اليد الواحدة", Prefs.BOARD_WIDTH_PCT, 65, 100, 82, "%");
        label(board, "في وضع اليد الواحدة يظهر زر التوسيع على الطرف الفارغ للعودة للعرض الكامل.",
                13, MUTED, false);
        switchRow(board, "انكماش تلقائي في الوضع الأفقي",
                "صفوف أقصر حتى لا تغطي الشاشة", Prefs.LANDSCAPE_SHRINK, true);
        switchRow(board, "لوحة مقسمة في الوضع الأفقي",
                "فراغ في المنتصف لراحة الإبهامين", Prefs.LANDSCAPE_SPLIT, false);
    }

    private void buildRows() {
        LinearLayout c = card();
        label(c, "صف إضافي فوق الحروف يُبدَّل من زر الشريط، "
                + "أو اعرض كل الصفوف المفعّلة معًا.", 13, MUTED, false);
        switchRow(c, "صف عبارات سريعة", null, Prefs.ROW_PHRASES, true);
        switchRow(c, "صف إيموجي سريع", null, Prefs.ROW_EMOJI_QUICK, false);
        switchRow(c, "صف زخارف تزيينية", null, Prefs.ROW_DECOR, false);
        switchRow(c, "عرض كل الصفوف المفعّلة معًا",
                "بدل صف واحد قابل للتبديل", Prefs.EXTRA_ROWS_ALL, false);
        navRow(c, "تحرير العبارات السريعة", prefs.quickPhrases().size() + " عبارة",
                "quickphrases");
        navRow(c, "تحرير الإيموجي السريع", prefs.quickEmoji().size() + " إيموجي",
                "quickemoji");
        navRow(c, "تحرير الزخارف", prefs.decorRow().size() + " زخرفة", "decorrow");
    }

    private void buildPhrases() {
        LinearLayout c = card();
        label(c, "عبارات جاهزة تُدرج بضغطة من زر العبارات في الكيبورد، "
                + "وكلها قابلة للتحرير.", 13, MUTED, false);
        for (Map.Entry<String, List<String>> e : prefs.phrases().entrySet()) {
            final String category = e.getKey();
            navRow(c, category, e.getValue().size() + " عبارة", "phrasecat");
            // navRow pushes the screen; remember which category was tapped
            View row = c.getChildAt(c.getChildCount() - 1);
            row.setOnClickListener(v -> {
                currentPhraseCategory = category;
                show("phrasecat");
            });
        }
        actionButton(c, "محوّل الزخرفة", true, v -> show("converter"));
        actionButton(c, "استعادة العبارات الافتراضية", false, v -> {
            prefs.remove(Prefs.DATA_PHRASES);
            show("phrases", false);
        });
    }

    private void buildPhraseCategory() {
        Map<String, List<String>> all = prefs.phrases();
        List<String> items = currentPhraseCategory == null
                ? new ArrayList<String>() : all.get(currentPhraseCategory);
        if (items == null) items = new ArrayList<>();
        final List<String> categoryItems = items;
        buildStringListEditor("phrasecat", categoryItems,
                "اضغط عبارة لتحريرها أو حذفها.",
                "إضافة عبارة", list -> {
                    Map<String, List<String>> map =
                            new LinkedHashMap<>(prefs.phrases());
                    map.put(currentPhraseCategory, list);
                    prefs.savePhrases(map);
                });
    }

    private void buildConverter() {
        LinearLayout c = card();
        label(c, "اكتب نصًا عربيًا أو إنجليزيًا وحوّله لأنماط مزخرفة، "
                + "ثم اضغط النمط لنسخه. ومن الكيبورد: زر الزخرفة يزخرف آخر كلمة "
                + "وكل ضغطة تبدّل النمط.", 13, MUTED, false);
        EditText input = new EditText(this);
        input.setHint("اكتب النص هنا… مثال: السلام عليكم أو Hello");
        input.setMinLines(2);
        input.setGravity(Gravity.TOP);
        c.addView(input);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        c.addView(results);
        actionButton(c, "حوّل", true, v -> {
            String text = input.getText().toString().trim();
            results.removeAllViews();
            if (text.length() == 0) {
                toast("اكتب نصًا أولًا");
                return;
            }
            for (int style : Decorate.stylesFor(text)) {
                final String decorated = Decorate.transform(text, style);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, dp(8), 0, dp(8));
                label(row, Decorate.STYLE_NAMES[style], 12, MUTED, false)
                        .setPadding(0, 0, 0, 0);
                label(row, decorated, 17, TEXT, false).setPadding(0, dp(2), 0, 0);
                row.setOnClickListener(vv -> {
                    ClipboardManager cm = (ClipboardManager)
                            getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("كيبوردي", decorated));
                        toast("تم النسخ: " + decorated);
                    }
                });
                results.addView(row);
            }
        });
    }

    private void buildClipboard() {
        LinearLayout c = card();
        switchRow(c, "سجل الحافظة المحلي",
                "يحفظ آخر ما نسخته أثناء استخدام الكيبورد فقط، على جهازك فقط، "
                        + "ولا يُنسخ احتياطيًا أبدًا. لا يُسجَّل شيء في حقول كلمات المرور.",
                Prefs.CLIP_HISTORY_ON, true);
        List<String> history = prefs.clipHistory();
        if (history.isEmpty()) {
            label(c, "السجل فارغ. انسخ أي نص أثناء الكتابة وسيظهر هنا وفي سجل الحافظة بالكيبورد.",
                    13, MUTED, false);
        } else {
            for (String item : history) {
                final String value = item;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(8), 0, dp(8));
                TextView tv = label(row, item, 15, TEXT, false);
                tv.setPadding(0, 0, 0, 0);
                tv.setMaxLines(2);
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                TextView copy = new TextView(this);
                copy.setText("نسخ");
                copy.setTextColor(ACCENT);
                copy.setTextSize(14);
                row.addView(copy);
                row.setOnClickListener(v -> {
                    ClipboardManager cm = (ClipboardManager)
                            getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("كيبوردي", value));
                        toast("تم النسخ");
                    }
                });
                c.addView(row);
            }
            actionButton(c, "مسح سجل الحافظة", false, v -> {
                prefs.clearClipHistory();
                show("clipboard", false);
                toast("تم مسح السجل");
            });
        }
    }

    // ---------- backup ----------

    private void buildBackup() {
        LinearLayout c = card();
        label(c, "النسخة تشمل كل الإعدادات والاختصارات والقاموس والسمايلات والنطاقات "
                + "والعبارات المزخرفة والصفوف الإضافية والكلمات المتعلمة واقتراحات الكلمة "
                + "التالية في ملف JSON واحد تختار مكانه بنفسك. سجل الحافظة لا يدخل النسخة "
                + "أبدًا حفاظًا على خصوصيتك.", 14, MUTED, false);
        actionButton(c, "تصدير نسخة احتياطية", true, v -> {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "keyboardy-backup.json");
            startActivityForResult(intent, REQ_EXPORT);
        });
        actionButton(c, "استيراد نسخة احتياطية", false, v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_IMPORT);
        });
        actionButton(c, "إعادة تعيين كل شيء", false, v -> new AlertDialog.Builder(this)
                .setTitle("إعادة تعيين؟")
                .setMessage("سيتم حذف كل الإعدادات والاختصارات والقاموس والكلمات المتعلمة "
                        + "والعودة للافتراضي.")
                .setPositiveButton("نعم، إعادة تعيين", (d, w) -> {
                    String bg = prefs.bgImage();
                    if (bg.length() > 0) new File(getFilesDir(), bg).delete();
                    prefs.resetAll();
                    toast("تمت إعادة التعيين");
                    show("home", false);
                })
                .setNegativeButton("إلغاء", null)
                .show());
    }

    // ---------- file results ----------

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (requestCode == REQ_BG_IMAGE) {
                saveBgImage(uri);
                show("appearance", false);
                toast("تم تعيين صورة الخلفية");
            } else if (requestCode == REQ_EXPORT) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(prefs.exportBackup().getBytes(StandardCharsets.UTF_8));
                }
                toast("تم تصدير النسخة الاحتياطية");
            } else if (requestCode == REQ_IMPORT) {
                String json = readAll(uri);
                prefs.importBackup(json);
                toast("تم استيراد النسخة الاحتياطية");
                show("home", false);
            }
        } catch (Exception e) {
            toast("تعذّر إتمام العملية: " + e.getMessage());
        }
    }

    private String readAll(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void saveBgImage(Uri uri) throws Exception {
        Bitmap bitmap;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in);
        }
        if (bitmap == null) throw new Exception("الصورة غير صالحة");
        int maxDim = 1080;
        if (bitmap.getWidth() > maxDim || bitmap.getHeight() > maxDim) {
            float scale = (float) maxDim / Math.max(bitmap.getWidth(), bitmap.getHeight());
            bitmap = Bitmap.createScaledBitmap(bitmap,
                    Math.round(bitmap.getWidth() * scale),
                    Math.round(bitmap.getHeight() * scale), true);
        }
        String name = "bg_image.jpg";
        try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), name))) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
        }
        prefs.putString(Prefs.BG_IMAGE, name);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
