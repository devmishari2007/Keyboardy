package com.defha.keyboard;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.app.AlertDialog;
import android.net.Uri;
import android.view.MotionEvent;
import android.widget.EditText;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.Map;

/** «كيبوردي» input method service: Arabic/English typing, suggestions,
 *  AutoText, themes, gestures, voice input and clipboard tools.
 *  Everything is local; no network, no contacts, no broad storage. */
public final class KeyboardService extends InputMethodService
        implements KeyboardView.Listener {

    private static final int MODE_LETTERS = 0;
    private static final int MODE_SYMBOLS = 1;
    private static final int MODE_SYMBOLS2 = 2;
    private static final int MODE_EMOJI = 3;
    private static final int MODE_NUMERIC = 4;
    private static final int MODE_PHRASES = 5;
    private static final int MODE_TOOLS = 6;
    private static final int MODE_SETTINGS = 7;   // v4.1 settings grid in-keyboard
    private static final int MODE_CLIPBOARD = 8;  // v4.1 clipboard tabs
    private static final int MODE_CALC = 9;       // v4.1 calculator
    private static final int MODE_NUMPAD = 10;    // v4.1 big number pad

    // tools-panel tile ids
    private static final int T_SELECT_ALL = 1, T_COPY = 2, T_CUT = 3,
            T_PASTE = 4, T_SELECT_MODE = 5, T_LEFT = 6, T_RIGHT = 7,
            T_CLIP = 8, T_PHRASES = 9, T_DECORATE = 10, T_FACES = 11,
            T_EMOJI = 12, T_DIACRITICS = 13, T_QUICK_ROW = 14, T_LANG = 15,
            T_SETTINGS = 16, T_HIDE = 17;

    private Prefs prefs;
    private Sounds sounds;
    private LinearLayout root;
    private LinearLayout topBar;
    private ImageButton menuButton;
    private ImageButton emojiButton;
    private ImageButton micButton;
    private LinearLayout stripRow;
    private final java.util.Map<Integer, View> toolTiles =
            new java.util.HashMap<>();
    private KeyboardView keyboardView;
    private LinearLayout emojiPanel;
    private LinearLayout editBarWrap;   // v4.2 edit bar above the letters
    private final java.util.List<ImageButton> editBarButtons =
            new java.util.ArrayList<>();
    private FrameLayout boardWrap;
    private MsIcons icons;
    private Bitmap bgBitmap;
    private String bgLoadedName = null;

    private int mode = MODE_LETTERS;
    private boolean arabic = true;
    private int shiftState = 0;        // 0 off, 1 one-shot, 2 caps lock (English)
    private boolean diacritics = false; // Arabic shift layer
    private boolean emailField = false;
    private boolean uriField = false;
    private boolean searchField = false;
    private boolean autoSwitchedToEnglish = false;
    private boolean passwordField = false;
    private boolean numericField = false;
    private boolean phoneField = false;
    private boolean multiline = false;
    private int enterAction = EditorInfo.IME_ACTION_NONE;
    private String enterLabel = "↵";
    private boolean clipboardOpen = false;
    private boolean selectMode = false;
    private int selStart = -1;
    private int selEnd = -1;
    private int emojiCategory = 1; // legacy category state (kept for data)
    private String emojiKeyword = null; // Arabic keyword chip filter
    private String emojiToneBase = null; // long-pressed emoji awaiting tone
    private int emojiTopTab = 0;       // 0 emoji, 1 kaomoji, 2 greetings
    private int emojiSection = 1;      // current continuous-scroll section
    private int emojiScrollY = 0;      // preserved across panel rebuilds
    private int emojiPendingSection = -1;
    private boolean emojiSearchOpen = false;
    private String settingsPage = null;   // null = settings tile grid
    private int clipTab = 0;              // 0 history,1 used,2 decorated,3 favourites
    private String clipMenuItem = null;   // item with its action row open
    private String calcExpr = "";
    private String calcResult = "";
    private int phrasesCategory = 0;
    private boolean refreshingStrip = false;
    private boolean stripScheduled = false;
    private boolean windowShown = false;
    private boolean pendingShiftOff = false;
    private String prevWord = "";
    private List<String> currentSuggestions = new java.util.ArrayList<>();
    private List<Integer> currentSuggestionActions = new java.util.ArrayList<>();
    // v4.3: suggestion slots are created once and reused every keystroke
    // (no view allocation in the typing path = smoother strip)
    private final Button[] stripSlots = new Button[3];
    private final View[] stripDividers = new View[2];
    private int deleteStreak = 0;
    private long lastDeleteAt = 0;
    // decorate-last-word cycle state
    private String decorOriginal = null;
    private String decorDecorated = null;
    private int decorPos = -1;
    // caches (avoid re-parsing dictionaries on every keystroke)
    private Map<String, Integer> learnedCache;
    private List<String> customCache;
    private Map<String, String> autoTextCache;
    private Map<String, Integer> bigramCache;
    private List<String> clipCache;
    // v4.6: cached density/vibrator, deferred learning persistence,
    // and a built-panel key so unchanged panels are not rebuilt
    private float density = 1f;
    private Vibrator vibrator;
    private VibrationEffect vibEffect;
    private int vibEffectMs = -1;
    private boolean learnedDirty = false;
    private boolean bigramDirty = false;
    private boolean flushingLearned = false;
    private String builtPanelKey = null;
    private String builtEditBarKey = null;
    private int dataVersion = 0;
    private final Runnable saveLearnedRunnable = new Runnable() {
        @Override public void run() { flushLearned(); }
    };

    private final android.os.Handler stripHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable stripRunnable = new Runnable() {
        @Override public void run() { stripScheduled = false; refreshStrip(); }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
                    if (key == null) return;
                    // data we write while typing must not rebuild the
                    // keyboard or throw away the authoritative cache
                    // (v4.6: our own deferred flush is recognised)
                    if (Prefs.DATA_LEARNED.equals(key)) {
                        if (!flushingLearned) learnedCache = null;
                        return;
                    }
                    if (Prefs.DATA_BIGRAM.equals(key)) {
                        if (!flushingLearned) bigramCache = null;
                        return;
                    }
                    if (Prefs.DATA_CLIP.equals(key)) {
                        clipCache = null; dataVersion++; return;
                    }
                    if (Prefs.DATA_RECENT_EMOJI.equals(key)) return;
                    if (Prefs.LANGUAGE.equals(key)
                            || Prefs.EXTRA_ROW_ACTIVE.equals(key)) return;
                    dataVersion++;
                    if (Prefs.DATA_AUTOTEXT.equals(key)) autoTextCache = null;
                    if (Prefs.DATA_DICT.equals(key)) customCache = null;
                    if (root != null) refreshKeyboard();
                }
            };

    private final ClipboardManager.OnPrimaryClipChangedListener clipListener =
            new ClipboardManager.OnPrimaryClipChangedListener() {
                @Override public void onPrimaryClipChanged() {
                    // history only for copies made while this keyboard is up,
                    // never in password fields, and it never leaves the device
                    if (!windowShown || passwordField || !prefs.clipHistoryOn()
                            || prefs.clipLock()) return;
                    String text = clipboardText();
                    if (text == null || text.trim().length() == 0) return;
                    List<String> updated = Logic.clipHistoryAdd(
                            clipHistory(), text, 20);
                    clipCache = updated;
                    builtPanelKey = null;
                    prefs.saveClipHistory(updated);
                    updateToolStates();
                    if (clipboardOpen && mode == MODE_TOOLS)
                        buildToolsPanel(prefs.effectiveTheme());
                    if (mode == MODE_CLIPBOARD)
                        buildClipboardPanel(prefs.effectiveTheme());
                }
            };

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        density = getResources().getDisplayMetrics().density;
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        icons = new MsIcons(this);
        sounds = new Sounds(this);
        arabic = !"en".equals(prefs.language());
        prefs.raw().registerOnSharedPreferenceChangeListener(prefListener);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.addPrimaryClipChangedListener(clipListener);
        VoiceActivity.serviceRef = new java.lang.ref.WeakReference<>(this);
        // warm the suggestion indexes after the keyboard can already
        // show; the first keystroke never pays the dictionary build
        stripHandler.postDelayed(() -> Logic.warmUp(arabic), 350);
        stripHandler.postDelayed(() -> Logic.warmUp(!arabic), 1500);
    }

    @Override public void onDestroy() {
        flushLearned();
        stripHandler.removeCallbacks(saveLearnedRunnable);
        prefs.raw().unregisterOnSharedPreferenceChangeListener(prefListener);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.removePrimaryClipChangedListener(clipListener);
        stripHandler.removeCallbacks(stripRunnable);
        if (sounds != null) sounds.release();
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        // v4.0: ONE top bar (~46dp) like a real keyboard — tools menu,
        // three suggestion slots, emoji, microphone. Everything else
        // lives in the tools panel that replaces the keys on demand.
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        // v4.3 reference strip: gold circular emoji button on the edge,
        // big gold suggestions with thin dividers, menu + mic at the end
        emojiButton = new ImageButton(this);
        emojiButton.setContentDescription("إيموجي");
        emojiButton.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        emojiButton.setOnClickListener(v -> {
            feedback();
            mode = mode == MODE_EMOJI ? MODE_LETTERS : MODE_EMOJI;
            refreshKeyboard();
        });
        LinearLayout.LayoutParams emojiLp = new LinearLayout.LayoutParams(
                dp(38), dp(38));
        emojiLp.setMargins(dp(6), dp(4), dp(2), dp(4));
        emojiLp.gravity = Gravity.CENTER_VERTICAL;
        topBar.addView(emojiButton, emojiLp);
        stripRow = new LinearLayout(this);
        stripRow.setOrientation(LinearLayout.HORIZONTAL);
        stripRow.setGravity(Gravity.CENTER_VERTICAL);
        topBar.addView(stripRow, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        menuButton = new ImageButton(this);
        menuButton.setContentDescription("الإعدادات والأدوات");
        menuButton.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        menuButton.setBackgroundColor(Color.TRANSPARENT);
        menuButton.setOnClickListener(v -> {
            feedback();
            if (mode == MODE_SETTINGS) {
                mode = MODE_LETTERS;
            } else {
                settingsPage = null;
                mode = MODE_SETTINGS;
            }
            refreshKeyboard();
        });
        topBar.addView(menuButton, new LinearLayout.LayoutParams(dp(44),
                LinearLayout.LayoutParams.MATCH_PARENT));
        micButton = new ImageButton(this);
        micButton.setContentDescription("إدخال صوتي");
        micButton.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        micButton.setBackgroundColor(Color.TRANSPARENT);
        micButton.setOnClickListener(v -> startVoice());
        topBar.addView(micButton, new LinearLayout.LayoutParams(dp(46),
                LinearLayout.LayoutParams.MATCH_PARENT));
        root.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // v4.2: the edit toolbar lives here, above the suggestion bar
        // and letters, shown/hidden by its settings tile (saved state).
        editBarWrap = new LinearLayout(this);
        editBarWrap.setOrientation(LinearLayout.VERTICAL);
        editBarWrap.setVisibility(View.GONE);
        root.addView(editBarWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        boardWrap = new FrameLayout(this);
        keyboardView = new KeyboardView(this);
        keyboardView.setListener(this);
        boardWrap.addView(keyboardView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        root.addView(boardWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        emojiPanel = new LinearLayout(this);
        emojiPanel.setOrientation(LinearLayout.VERTICAL);
        emojiPanel.setVisibility(View.GONE);
        root.addView(emojiPanel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(222)));

        refreshKeyboard();
        return root;
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        windowShown = true;
    }

    @Override public void onWindowHidden() {
        windowShown = false;
        flushLearned();
        super.onWindowHidden();
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        flushLearned();
        super.onFinishInputView(finishingInput);
    }

    @Override public void onConfigurationChanged(
            android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        density = getResources().getDisplayMetrics().density;
        builtPanelKey = null; // rotation: rebuild panels at new size
        builtEditBarKey = null;
        if (root != null) refreshKeyboard();
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        readEditorInfo(info);
        clipboardOpen = false;
        selectMode = false;
        selStart = -1;
        selEnd = -1;
        shiftState = 0;
        diacritics = false;
        decorOriginal = null;
        decorDecorated = null;
        prevWord = "";
        // optional: English automatically in email / link / password fields
        boolean latinField = emailField || uriField || passwordField;
        if (prefs.autoEnFields() && latinField && arabic) {
            arabic = false;
            autoSwitchedToEnglish = true;
        } else if (autoSwitchedToEnglish && !latinField) {
            arabic = true;
            autoSwitchedToEnglish = false;
        }
        mode = numericField ? MODE_NUMERIC : MODE_LETTERS;
        if (root != null) refreshKeyboard();
    }

    @Override public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) {
        super.onCurrentInputMethodSubtypeChanged(subtype);
        if (subtype != null) {
            String locale = subtype.getLocale();
            if (locale != null && locale.startsWith("en")) setLanguage(false, false);
            else if (locale != null && locale.startsWith("ar")) setLanguage(true, false);
        }
    }

    private void readEditorInfo(EditorInfo info) {
        emailField = false;
        uriField = false;
        searchField = false;
        passwordField = false;
        numericField = false;
        phoneField = false;
        multiline = false;
        enterAction = EditorInfo.IME_ACTION_NONE;
        enterLabel = "↵";
        if (info == null) return;
        int type = info.inputType;
        int cls = type & InputType.TYPE_MASK_CLASS;
        int variation = type & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_DATETIME) {
            numericField = true;
        } else if (cls == InputType.TYPE_CLASS_PHONE) {
            numericField = true;
            phoneField = true;
        }
        if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS) {
            emailField = true;
        }
        if (variation == InputType.TYPE_TEXT_VARIATION_URI) {
            emailField = true;
            uriField = true;
        }
        searchField = (info.imeOptions & EditorInfo.IME_MASK_ACTION)
                == EditorInfo.IME_ACTION_SEARCH;
        if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                || variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            passwordField = true;
        }
        multiline = (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean noEnterAction = (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        if (!multiline && !noEnterAction) {
            enterAction = action;
            switch (action) {
                case EditorInfo.IME_ACTION_SEARCH: enterLabel = "بحث"; break;
                case EditorInfo.IME_ACTION_SEND: enterLabel = "إرسال"; break;
                case EditorInfo.IME_ACTION_NEXT: enterLabel = "التالي"; break;
                case EditorInfo.IME_ACTION_DONE: enterLabel = "تم"; break;
                case EditorInfo.IME_ACTION_GO: enterLabel = "اذهب"; break;
                case EditorInfo.IME_ACTION_PREVIOUS: enterLabel = "السابق"; break;
                default: enterLabel = "↵"; break;
            }
        }
    }

    // ---------- view refresh ----------

    private int dp(float v) {
        return (int) (v * density + 0.5f);
    }

    private Bitmap loadBgBitmap() {
        String name = prefs.bgImage();
        if (name == null || name.length() == 0) { bgBitmap = null; bgLoadedName = null; return null; }
        if (name.equals(bgLoadedName) && bgBitmap != null) return bgBitmap;
        try {
            File f = new File(getFilesDir(), name);
            if (!f.exists()) { bgBitmap = null; bgLoadedName = null; return null; }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            bgBitmap = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            bgLoadedName = name;
        } catch (Exception e) {
            bgBitmap = null;
            bgLoadedName = null;
        }
        return bgBitmap;
    }

    // ---------- caches ----------
    private Map<String, Integer> learned() {
        if (learnedCache == null) learnedCache = prefs.learned();
        return learnedCache;
    }
    private List<String> customDict() {
        if (customCache == null) customCache = prefs.customDict();
        return customCache;
    }
    private Map<String, String> autoText() {
        if (autoTextCache == null) autoTextCache = prefs.autoText();
        return autoTextCache;
    }
    private Map<String, Integer> bigrams() {
        if (bigramCache == null) bigramCache = prefs.bigrams();
        return bigramCache;
    }
    private List<String> clipHistory() {
        if (clipCache == null) clipCache = prefs.clipHistory();
        return clipCache;
    }

    // v4.6: learning updates the in-memory cache immediately (so
    // suggestions see it at once) but persistence is deferred and
    // batched — previously every finished word sorted up to 600
    // entries and wrote preferences on the typing path.
    private void learnWordCached(String word) {
        if (word == null || word.length() < 2 || word.length() > 30) return;
        Map<String, Integer> map = learned();
        Integer n = map.get(word);
        map.put(word, n == null ? 1 : n + 1);
        learnedDirty = true;
        scheduleLearnedSave();
    }

    private void learnPairCached(String prev, String next) {
        if (!prefs.bigramOn() || prev == null || prev.length() == 0) return;
        Logic.learnBigram(bigrams(), prev, next);
        bigramDirty = true;
        scheduleLearnedSave();
    }

    private void scheduleLearnedSave() {
        stripHandler.removeCallbacks(saveLearnedRunnable);
        stripHandler.postDelayed(saveLearnedRunnable, 2000);
    }

    private void flushLearned() {
        if (!learnedDirty && !bigramDirty) return;
        flushingLearned = true;
        try {
            if (learnedDirty && learnedCache != null)
                prefs.putString(Prefs.DATA_LEARNED,
                        Logic.formatLearned(learnedCache, 600));
            if (bigramDirty && bigramCache != null)
                prefs.saveBigrams(bigramCache);
        } catch (Exception ignored) {
            // learning is best-effort; never crash the keyboard for it
        } finally {
            flushingLearned = false;
            learnedDirty = false;
            bigramDirty = false;
        }
    }

    private void refreshKeyboard() {
        if (root == null || keyboardView == null) return;
        Prefs.Theme theme = prefs.effectiveTheme();
        root.setBackgroundColor(theme.bg);
        topBar.setBackgroundColor(theme.suggestBg);
        menuButton.setImageDrawable(icons.sized(R.drawable.ic_ms_menu,
                mode == MODE_SETTINGS ? theme.accent : theme.suggestText, dp(24)));
        emojiButton.setVisibility(prefs.topEmoji() ? View.VISIBLE : View.GONE);
        micButton.setVisibility(prefs.topMic() ? View.VISIBLE : View.GONE);
        // gold disc with a dark smiley, like the reference strip
        GradientDrawable disc = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#F2D492"), theme.accent,
                        Color.parseColor("#B8860B")});
        disc.setShape(GradientDrawable.OVAL);
        emojiButton.setBackground(disc);
        emojiButton.setImageDrawable(icons.sized(
                R.drawable.ic_ms_sentiment_satisfied,
                Color.parseColor("#2A1D05"), dp(26)));
        micButton.setImageDrawable(icons.sized(R.drawable.ic_ms_mic,
                theme.suggestText, dp(24)));

        String spaceLabel = arabic ? "العربية" : "English";
        Layouts.Layout layout;
        switch (mode) {
            case MODE_SYMBOLS:
                layout = Layouts.symbols(false, arabic, enterLabel, spaceLabel);
                break;
            case MODE_SYMBOLS2:
                layout = Layouts.symbols(true, arabic, enterLabel, spaceLabel);
                break;
            case MODE_NUMERIC:
                layout = Layouts.numeric(phoneField, enterLabel);
                break;
            default:
                if (arabic && prefs.arLayout() == 2) {
                    layout = Layouts.arabicRoyal(prefs.numberRow(), diacritics,
                            emailField, enterLabel, spaceLabel);
                } else {
                    layout = arabic
                            ? Layouts.arabic(prefs.arLayout() == 1, prefs.numberRow(),
                                    diacritics, emailField, enterLabel, spaceLabel)
                            : Layouts.english(prefs.numberRow(), shiftState == 1,
                                    shiftState == 2, emailField, enterLabel, spaceLabel);
                }
                break;
        }
        // optional quick rows above the letters (phrases / emoji / decor)
        if (mode == MODE_LETTERS) addExtraRows(layout);
        // v4.4: dot long-press = diacritics/symbols popup (Layouts);
        // @ long-press = mail domains. Nothing overwrites them here.
        keyboardView.configure(layout, theme, prefs, loadBgBitmap());
        boolean panel = mode == MODE_EMOJI || mode == MODE_PHRASES
                || mode == MODE_TOOLS || mode == MODE_SETTINGS
                || mode == MODE_CLIPBOARD || mode == MODE_CALC
                || mode == MODE_NUMPAD;
        boardWrap.setVisibility(panel ? View.GONE : View.VISIBLE);
        emojiPanel.setVisibility(panel ? View.VISIBLE : View.GONE);
        // v4.2 edit bar above the letters/symbols when its settings
        // tile is on; panels carry their own copy, so no doubling.
        if (Logic.editBarVisible(prefs.editBarOn(), panel)) {
            // rebuild only when something it shows actually changed
            String barKey = theme.id + "|" + prefs.themeBrightness()
                    + "|" + selectMode + "|" + hasSelection()
                    + "|" + (clipboardText() != null
                        && clipboardText().length() > 0);
            if (!barKey.equals(builtEditBarKey)
                    || editBarWrap.getChildCount() == 0) {
                builtEditBarKey = barKey;
                editBarWrap.removeAllViews();
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
                barLp.setMargins(dp(6), dp(4), dp(6), dp(4));
                editBarWrap.addView(editBar(theme, true), barLp);
            }
            editBarWrap.setVisibility(View.VISIBLE);
        } else {
            editBarWrap.setVisibility(View.GONE);
            if (editBarWrap.getChildCount() > 0) editBarWrap.removeAllViews();
            builtEditBarKey = null;
        }
        // the single top bar: 46dp (38 small / 52 large in settings;
        // "hidden" keeps the bar for menu/emoji/mic, suggestions off)
        int stripDp = prefs.suggestStripDp();
        LinearLayout.LayoutParams topLp = (LinearLayout.LayoutParams)
                topBar.getLayoutParams();
        topLp.height = dp(stripDp == 0 ? 46 : stripDp);
        topBar.setLayoutParams(topLp);
        // panels replace the keys at exactly the board's height:
        // 3 letter rows + bottom row (56*3 + 54 = 222dp by default)
        LinearLayout.LayoutParams panelLp = (LinearLayout.LayoutParams)
                emojiPanel.getLayoutParams();
        boolean landscape = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int boardDp = Logic.boardHeightDp(prefs.rowHeightDp());
        if (mode == MODE_SETTINGS || mode == MODE_CLIPBOARD || mode == MODE_CALC)
            panelLp.height = dp(landscape ? 240 : boardDp + 140);
        else if (mode == MODE_NUMPAD)
            panelLp.height = dp(landscape ? 200 : boardDp + 46);
        else if (mode == MODE_EMOJI)
            // v4.5: chips + at least two full emoji rows + category
            // tabs + bottom row, at every keyboard size
            panelLp.height = dp(landscape ? 202 : boardDp + 42);
        else
            panelLp.height = dp(landscape ? 170 : boardDp);
        emojiPanel.setLayoutParams(panelLp);
        if (panel) {
            // v4.6: an unchanged panel (emoji grid, settings tiles,
            // clipboard…) is kept, not rebuilt view-by-view on every
            // refresh — switching back to it is instant and its
            // scroll position survives.
            String panelKey = panelCacheKey(theme, landscape);
            if (!panelKey.equals(builtPanelKey)
                    || emojiPanel.getChildCount() == 0) {
                try {
                    if (mode == MODE_EMOJI) buildEmojiPanel(theme);
                    else if (mode == MODE_PHRASES) buildPhrasesPanel(theme);
                    else if (mode == MODE_TOOLS) buildToolsPanel(theme);
                    else if (mode == MODE_SETTINGS) buildSettingsPanel(theme);
                    else if (mode == MODE_CLIPBOARD) buildClipboardPanel(theme);
                    else if (mode == MODE_CALC) buildCalcPanel(theme);
                    else if (mode == MODE_NUMPAD) buildNumpadPanel(theme);
                    builtPanelKey = panelKey;
                } catch (Exception e) {
                    // a broken panel must never take the keyboard down:
                    // fall back to the letters, which always work
                    builtPanelKey = null;
                    mode = MODE_LETTERS;
                    boardWrap.setVisibility(View.VISIBLE);
                    emojiPanel.setVisibility(View.GONE);
                }
            }
        } else {
            builtPanelKey = null;
        }
        updateToolStates();
        refreshStrip();
    }

    /** Everything a panel's contents depend on, in one key. */
    private String panelCacheKey(Prefs.Theme theme, boolean landscape) {
        StringBuilder k = new StringBuilder(96);
        k.append(mode).append('|').append(settingsPage).append('|')
         .append(clipTab).append('|').append(clipMenuItem).append('|')
         .append(calcExpr).append('|').append(calcResult).append('|')
         .append(emojiTopTab).append('|').append(emojiKeyword).append('|')
         .append(emojiToneBase).append('|').append(emojiSearchOpen).append('|')
         .append(phrasesCategory).append('|').append(theme.id).append('|')
         .append(prefs.themeBrightness()).append('|')
         .append(prefs.rowHeightDp()).append('|').append(landscape).append('|')
         .append(selectMode).append('|').append(arabic).append('|')
         .append(dataVersion).append('|')
         .append(prefs.recentEmoji().hashCode()).append('|')
         .append(clipHistory().hashCode()).append('|')
         .append(prefs.clipPinned().hashCode()).append('|')
         .append(hasSelection());
        return k.toString();
    }

    private void addExtraRows(Layouts.Layout layout) {
        boolean[] enabled = {prefs.rowPhrases(), prefs.rowEmojiQuick(), prefs.rowDecor()};
        List<List<String>> contents = new java.util.ArrayList<>();
        contents.add(prefs.quickPhrases());
        contents.add(prefs.quickEmoji());
        contents.add(prefs.decorRow());
        List<Layouts.Row> extra = new java.util.ArrayList<>();
        if (prefs.extraRowsAll()) {
            for (int i = 0; i < 3; i++)
                if (enabled[i] && !contents.get(i).isEmpty())
                    extra.add(Layouts.extraRow(contents.get(i), 0.78f));
        } else {
            int active = prefs.extraRowActive();
            if (active >= 0 && active < 3 && enabled[active]
                    && !contents.get(active).isEmpty())
                extra.add(Layouts.extraRow(contents.get(active), 0.82f));
        }
        for (int i = extra.size() - 1; i >= 0; i--) layout.rows.add(0, extra.get(i));
    }

    /** Toolbar button cycles: phrases -> emoji -> decor -> hidden. */
    private void cycleExtraRow() {
        boolean[] enabled = {prefs.rowPhrases(), prefs.rowEmojiQuick(), prefs.rowDecor()};
        int current = prefs.extraRowActive();
        for (int step = 1; step <= 4; step++) {
            int next = current + step;
            if (next > 2) next = -1;
            if (next == -1 || enabled[next]) {
                prefs.putInt(Prefs.EXTRA_ROW_ACTIVE, next);
                break;
            }
            if (step == 4) prefs.putInt(Prefs.EXTRA_ROW_ACTIVE, -1);
        }
        refreshKeyboard();
    }

    // ---------- v4.0 tools panel (replaces the keys, Gboard-style) ----------

    private boolean hasSelection() {
        if (selStart >= 0 && selEnd >= 0 && selStart != selEnd) return true;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        CharSequence selected = ic.getSelectedText(0);
        return selected != null && selected.length() > 0;
    }

    /** Enable/disable + active states of the tools tiles, in place. */
    private void updateToolStates() {
        boolean selection = hasSelection();
        String clip = clipboardText();
        boolean hasClip = clip != null && clip.length() > 0;
        // v4.2: edit-bar disabled states (copy/cut need a selection,
        // paste needs clipboard content) update live with selection.
        for (int i = 0; i < editBarButtons.size(); i++) {
            boolean enabled = Logic.editBarEnabled(i, selection, hasClip);
            editBarButtons.get(i).setEnabled(enabled);
            editBarButtons.get(i).setAlpha(enabled ? 1f : 0.35f);
        }
        if (toolTiles.isEmpty()) return;
        setTileState(T_COPY, false, selection);
        setTileState(T_CUT, false, selection);
        setTileState(T_PASTE, false, hasClip);
        setTileState(T_SELECT_MODE, selectMode, true);
        setTileState(T_CLIP, clipboardOpen, true);
        setTileState(T_DIACRITICS, arabic && diacritics, true);
    }

    private void setTileState(int id, boolean active, boolean enabled) {
        View tile = toolTiles.get(id);
        if (tile == null) return;
        tile.setEnabled(enabled);
        tile.setAlpha(enabled ? 1f : 0.35f);
        tile.setTag(active);
        Prefs.Theme theme = prefs.effectiveTheme();
        tile.setBackground(tileBackground(theme, active));
        // re-tint icon + label for the active (gold) state
        if (tile instanceof LinearLayout) {
            LinearLayout ll = (LinearLayout) tile;
            int ink = active ? Color.parseColor("#191204") : theme.suggestText;
            for (int i = 0; i < ll.getChildCount(); i++) {
                View child = ll.getChildAt(i);
                if (child instanceof TextView) ((TextView) child).setTextColor(ink);
                if (child instanceof android.widget.ImageView
                        && child.getTag() instanceof Integer) {
                    ((android.widget.ImageView) child).setImageDrawable(
                            icons.sized((Integer) child.getTag(), ink, dp(24)));
                }
            }
        }
    }

    private GradientDrawable tileBackground(Prefs.Theme theme, boolean active) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(active ? theme.accent : theme.keyFunc);
        bg.setStroke(dp(1), active ? theme.accent : theme.hint);
        return bg;
    }

    /** Cursor move; in select mode the selection is extended instead
     *  (shift + dpad, handled by the editor itself). */
    private void cursorMove(boolean left) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int code = left ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
        int meta = selectMode ? KeyEvent.META_SHIFT_ON : 0;
        long now = android.os.SystemClock.uptimeMillis();
        ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta));
        ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta));
        scheduleStrip();
        updateToolStates();
    }

    private void contextAction(int actionId) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(actionId);
        scheduleStrip();
        updateToolStates();
    }

    private View toolTile(Prefs.Theme theme, int id, int iconRes, String label) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(tileBackground(theme, false));
        tile.setPadding(dp(2), dp(6), dp(2), dp(6));
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setTag(iconRes);
        icon.setImageDrawable(icons.sized(iconRes, theme.suggestText, dp(24)));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(11);
        text.setTextColor(theme.suggestText);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(1);
        tile.addView(text);
        tile.setOnClickListener(v -> { feedback(); onTool(id); });
        toolTiles.put(id, tile);
        return tile;
    }

    /** Tools panel: editing + keyboard tools in one grid, with the
     *  local clipboard history under it when opened. Back returns to
     *  the letters; editing actions stay in the panel like Samsung's. */
    private void buildToolsPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        toolTiles.clear();

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = stripButton("‹ الحروف", theme.accent, true);
        back.setOnClickListener(v -> { mode = MODE_LETTERS; refreshKeyboard(); });
        header.addView(back);
        TextView title = new TextView(this);
        title.setText("الأدوات");
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.suggestText);
        header.addView(title);
        emojiPanel.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(3), dp(3), dp(3), dp(6));

        Object[][] tiles = {
            {T_SELECT_ALL, R.drawable.ic_ms_select_all, "تحديد الكل"},
            {T_COPY, R.drawable.ic_ms_content_copy, "نسخ"},
            {T_CUT, R.drawable.ic_ms_content_cut, "قص"},
            {T_PASTE, R.drawable.ic_ms_library_add, "لصق"},
            {T_SELECT_MODE, R.drawable.ic_ms_edit_note, "وضع التحديد"},
            {T_LEFT, R.drawable.ic_ms_chevron_left, "مؤشر يسار"},
            {T_RIGHT, R.drawable.ic_ms_chevron_right, "مؤشر يمين"},
            {T_CLIP, R.drawable.ic_ms_assignment, "الحافظة"},
            {T_PHRASES, R.drawable.ic_ms_format_quote, "عبارات"},
            {T_DECORATE, R.drawable.ic_ms_auto_awesome, "زخرفة"},
            {T_FACES, R.drawable.ic_ms_sentiment_satisfied, "وجوه"},
            {T_EMOJI, R.drawable.ic_ms_add_reaction, "إيموجي"},
            {T_DIACRITICS, R.drawable.ic_ms_spellcheck, "تشكيل"},
            {T_QUICK_ROW, R.drawable.ic_ms_menu, "صف سريع"},
            {T_LANG, R.drawable.ic_ms_globe, arabic ? "English" : "العربية"},
            {T_SETTINGS, R.drawable.ic_ms_settings, "الإعدادات"},
            {T_HIDE, R.drawable.ic_ms_keyboard_hide, "إخفاء"},
        };
        int perRow = 5;
        for (int i = 0; i < tiles.length; i += perRow) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + perRow, tiles.length); j++) {
                View tile = toolTile(theme, (Integer) tiles[j][0],
                        (Integer) tiles[j][1], (String) tiles[j][2]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(54), 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(tile, lp);
            }
            // pad a short last row so tiles keep their width
            for (int j = Math.min(i + perRow, tiles.length); j < i + perRow; j++) {
                View spacer = new View(this);
                row.addView(spacer, new LinearLayout.LayoutParams(0, dp(58), 1f));
            }
            body.addView(row);
        }

        if (clipboardOpen) {
            TextView clipTitle = new TextView(this);
            clipTitle.setText("سجل الحافظة (محلي على جهازك فقط)");
            clipTitle.setTextSize(13);
            clipTitle.setTypeface(Typeface.DEFAULT_BOLD);
            clipTitle.setTextColor(theme.accent);
            clipTitle.setPadding(dp(6), dp(10), dp(6), dp(4));
            body.addView(clipTitle);
            if (!prefs.clipHistoryOn()) {
                TextView hint = new TextView(this);
                hint.setText("سجل الحافظة متوقف من الإعدادات");
                hint.setTextColor(theme.hint);
                hint.setTextSize(13);
                hint.setPadding(dp(6), dp(4), dp(6), dp(4));
                body.addView(hint);
            } else if (clipHistory().isEmpty()) {
                TextView hint = new TextView(this);
                hint.setText("لا يوجد سجل بعد — انسخ شيئًا أثناء الكتابة");
                hint.setTextColor(theme.hint);
                hint.setTextSize(13);
                hint.setPadding(dp(6), dp(4), dp(6), dp(4));
                body.addView(hint);
            } else {
                for (String item : clipHistory()) {
                    final String value = item;
                    String label = item.length() > 60
                            ? item.substring(0, 60) + "…" : item;
                    Button b = stripButton(label, theme.suggestText, false);
                    b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                    b.setBackground(tileBackground(theme, false));
                    b.setOnClickListener(v -> {
                        feedback();
                        commitRaw(value);
                        mode = MODE_LETTERS;
                        refreshKeyboard();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
                    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                    body.addView(b, lp);
                }
                Button clear = stripButton("مسح السجل", theme.hint, false);
                clear.setOnClickListener(v -> {
                    prefs.clearClipHistory();
                    clipCache = new java.util.ArrayList<>();
                    buildToolsPanel(prefs.effectiveTheme());
                    updateToolStates();
                });
                body.addView(clear);
            }
        }
        scroll.addView(body);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        updateToolStates();
    }

    private void onTool(int id) {
        switch (id) {
            case T_SELECT_ALL:
                contextAction(android.R.id.selectAll);
                break;
            case T_COPY:
                contextAction(android.R.id.copy);
                flashButton(toolTiles.get(T_COPY), prefs.effectiveTheme());
                Toast.makeText(this, "تم النسخ ✓", Toast.LENGTH_SHORT).show();
                break;
            case T_CUT:
                contextAction(android.R.id.cut);
                flashButton(toolTiles.get(T_CUT), prefs.effectiveTheme());
                Toast.makeText(this, "تم القص ✓", Toast.LENGTH_SHORT).show();
                break;
            case T_PASTE:
                pasteClipboard();
                flashButton(toolTiles.get(T_PASTE), prefs.effectiveTheme());
                updateToolStates();
                break;
            case T_LEFT:
                cursorMove(true);
                break;
            case T_RIGHT:
                cursorMove(false);
                break;
            case T_SELECT_MODE:
                selectMode = !selectMode;
                updateToolStates();
                Toast.makeText(this, selectMode
                        ? "وضع التحديد: الأسهم توسّع التحديد"
                        : "وضع التحديد متوقف", Toast.LENGTH_SHORT).show();
                break;
            case T_CLIP:
                clipTab = 0;
                mode = MODE_CLIPBOARD;
                refreshKeyboard();
                break;
            case T_PHRASES:
                mode = MODE_PHRASES;
                refreshKeyboard();
                break;
            case T_DECORATE:
                mode = MODE_LETTERS;
                refreshKeyboard();
                decorateLastWord();
                break;
            case T_FACES:
                // text faces tab (no online GIF: no internet permission)
                emojiCategory = Dict.EMOJI_CATEGORIES.length + 1;
                emojiKeyword = null;
                mode = MODE_EMOJI;
                refreshKeyboard();
                break;
            case T_EMOJI:
                emojiKeyword = null;
                mode = MODE_EMOJI;
                refreshKeyboard();
                break;
            case T_DIACRITICS:
                if (!arabic) {
                    arabic = true;
                    prefs.putString(Prefs.LANGUAGE, "ar");
                    diacritics = true;
                } else {
                    diacritics = !diacritics;
                }
                mode = MODE_LETTERS;
                refreshKeyboard();
                break;
            case T_QUICK_ROW:
                cycleExtraRow();
                mode = MODE_LETTERS;
                refreshKeyboard();
                break;
            case T_LANG:
                setLanguage(!arabic, true);
                break;
            case T_SETTINGS:
                settingsPage = null;
                mode = MODE_SETTINGS;
                refreshKeyboard();
                break;
            case T_HIDE:
                requestHideSelf(0);
                break;
            default:
                break;
        }
    }

    // ---------- suggestion bar (the single top bar) ----------

    private Button stripButton(String label, int textColor, boolean bold) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(textColor);
        b.setTextSize(15);
        if (bold) b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        return b;
    }

    /** Strip button with an imported Material Symbols icon before its text. */
    private Button stripButtonIcon(String label, int iconRes, int color,
                                   boolean bold) {
        Button b = stripButton(label, color, bold);
        b.setCompoundDrawablesRelative(
                icons.sized(iconRes, color, dp(20)), null, null, null);
        b.setCompoundDrawablePadding(dp(6));
        return b;
    }

    /** Icon-only strip/panel button (imported Material Symbols artwork). */
    private ImageButton iconButton(int iconRes, int color, String desc) {
        ImageButton b = new ImageButton(this);
        b.setImageDrawable(icons.sized(iconRes, color, dp(24)));
        b.setContentDescription(desc);
        b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        return b;
    }

    private void scheduleStrip() {
        if (stripScheduled) return;
        stripScheduled = true;
        stripHandler.postDelayed(stripRunnable, 25);
    }

    /** The single top bar's centre (v4.3, reference screenshot): three
     *  big gold suggestions with thin vertical dividers and no boxes,
     *  strongest first and boldest. Arabic reads right-to-left.
     *  A finished trigger word («السلام») offers its phrase completion
     *  («عليكم ورحمة الله وبركاته») which appends in one tap; a partial
     *  word completes/replaces; after a space the next phrase/word is
     *  predicted. Slots are pooled views, updated in place. */
    private void refreshStrip() {
        if (stripRow == null || refreshingStrip) return;
        refreshingStrip = true;
        try {
            Prefs.Theme theme = prefs.effectiveTheme();
            ensureStripSlots(theme);
            currentSuggestions = new java.util.ArrayList<>();

            if (prefs.suggestStripDp() == 0) { // suggestions off
                hideStripSlots();
                return;
            }
            if (passwordField || mode == MODE_NUMERIC || mode == MODE_NUMPAD) {
                stripRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                setStripSlot(0, passwordField ? "وضع كلمة المرور"
                                : mode == MODE_NUMPAD ? "لوحة الأرقام" : "كيبوردي",
                        theme.hint, false, null);
                hideStripSlotsFrom(1);
                fitStripSlots(1);
                return;
            }

            String before = textBefore(120);
            String word = Logic.currentWord(before);
            // labels + actions: 0 append phrase, 1 replace word, 2 insert
            List<String> labels = new java.util.ArrayList<>();
            List<Integer> actions = new java.util.ArrayList<>();
            if (word.length() > 0) {
                boolean wordArabic = Logic.isArabic(word);
                // finished trigger -> phrase completion appends after it
                for (String hit : Logic.phraseCompletions(before, 2))
                    addStripCandidate(labels, actions, hit, 0);
                // partial trigger -> whole phrase replaces the partial
                for (String hit : Logic.phrasePrefixCompletions(word, 2))
                    addStripCandidate(labels, actions, hit, 1);
                for (String hit : Logic.suggestions(word, wordArabic,
                        learned(), customDict(), prefs.suggestCount()))
                    addStripCandidate(labels, actions, hit, 1);
                if (labels.isEmpty()) addStripCandidate(labels, actions, word, 2);
            } else if (emailField) {
                for (String hit : prefs.domains())
                    addStripCandidate(labels, actions, hit, 2);
            } else {
                List<String> hints = prefs.bigramOn()
                        ? Logic.nextHints(before, bigrams(), 5)
                        : Logic.nextHints(before, null, 5);
                for (String hit : hints)
                    addStripCandidate(labels, actions, hit, 2);
                if (labels.isEmpty())
                    for (String hit : recentLearned())
                        addStripCandidate(labels, actions, hit, 2);
            }
            currentSuggestions = new java.util.ArrayList<>(labels);
            currentSuggestionActions = new java.util.ArrayList<>(actions);
            boolean rtl = labels.isEmpty() || Logic.isArabic(labels.get(0));
            stripRow.setLayoutDirection(rtl
                    ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            int shown = Math.min(3, labels.size());
            for (int i = 0; i < shown; i++) {
                final String value = labels.get(i);
                final int action = actions.get(i);
                // strongest (first) is bold gold and a touch larger
                setStripSlot(i, value,
                        i == 0 ? theme.accent : theme.suggestText, i == 0,
                        v -> applyStripSuggestion(value, action));
            }
            if (shown == 0) {
                setStripSlot(0, "كيبوردي", theme.hint, false, null);
                shown = 1;
            }
            hideStripSlotsFrom(shown);
            fitStripSlots(shown);
        } finally {
            refreshingStrip = false;
        }
    }

    private void addStripCandidate(List<String> labels, List<Integer> actions,
                                   String label, int action) {
        if (label == null || label.length() == 0 || labels.size() >= 5) return;
        String norm = Logic.normalize(label);
        for (String existing : labels)
            if (Logic.normalize(existing).equals(norm)) return;
        labels.add(label);
        actions.add(action);
    }

    /** Creates the three pooled slots + dividers once. */
    private void ensureStripSlots(Prefs.Theme theme) {
        if (stripSlots[0] != null) return;
        stripRow.removeAllViews();
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                View divider = new View(this);
                divider.setBackgroundColor(theme.hint);
                divider.setAlpha(0.45f);
                LinearLayout.LayoutParams dlp =
                        new LinearLayout.LayoutParams(dp(1), dp(26));
                dlp.gravity = Gravity.CENTER_VERTICAL;
                stripRow.addView(divider, dlp);
                stripDividers[i - 1] = divider;
            }
            Button b = new Button(this);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setAllCaps(false);
            b.setSingleLine(true);
            b.setEllipsize(null); // v4.5: suggestions never show "co…"
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(4), 0, dp(4), 0);
            b.setIncludeFontPadding(false);
            stripRow.addView(b, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            stripSlots[i] = b;
        }
    }

    private void setStripSlot(int i, String label, int color, boolean strong,
                              View.OnClickListener click) {
        Button b = stripSlots[i];
        b.setVisibility(View.VISIBLE);
        b.setText(label);
        b.setTextColor(color);
        b.setTextSize(strong ? 19 : 17);
        b.setTypeface(strong ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        // Width is redistributed by measured text in fitStripSlots();
        // character count alone starved short strong suggestions
        // («com» rendered as «co…» beside computer/coming).
        b.setOnClickListener(click);
        if (i > 0) stripDividers[i - 1].setVisibility(View.VISIBLE);
    }

    /**
     * v4.5: fit every visible suggestion in full. Slot weights follow
     * the measured text width (not character count), and if the row
     * still overflows the font shrinks uniformly by the exact factor
     * from Logic.suggestionScale. No ellipsize, ever.
     */
    private void fitStripSlots(int shown) {
        if (shown <= 0) return;
        float available = stripRow.getWidth();
        if (available <= 0) {
            available = getResources().getDisplayMetrics().widthPixels
                    - dp(44) // menu
                    - (prefs.topEmoji() ? dp(46) : 0)
                    - (prefs.topMic() ? dp(46) : 0);
        }
        available -= dp(Math.max(0, shown - 1)); // dividers
        float[] required = new float[shown];
        float[] baseSizes = new float[shown];
        for (int i = 0; i < shown; i++) {
            Button b = stripSlots[i];
            baseSizes[i] = i == 0 ? 19f : 17f;
            b.setTextSize(baseSizes[i]);
            required[i] = b.getPaint().measureText(
                    b.getText() == null ? "" : b.getText().toString())
                    + b.getPaddingLeft() + b.getPaddingRight() + dp(2);
        }
        float scale = Logic.suggestionScale(required, available);
        for (int i = 0; i < shown; i++) {
            Button b = stripSlots[i];
            b.setTextSize(Math.max(9f, baseSizes[i] * scale));
            LinearLayout.LayoutParams lp =
                    (LinearLayout.LayoutParams) b.getLayoutParams();
            lp.weight = Math.max(1f, required[i] * scale);
            b.setLayoutParams(lp);
        }
    }

    private void hideStripSlots() { hideStripSlotsFrom(0); }

    private void hideStripSlotsFrom(int from) {
        for (int i = from; i < 3; i++) {
            if (stripSlots[i] != null) stripSlots[i].setVisibility(View.GONE);
            if (i > 0 && stripDividers[i - 1] != null)
                stripDividers[i - 1].setVisibility(View.GONE);
        }
    }

    private List<String> recentLearned() {
        return Logic.topLearned(learned(), prefs.suggestCount());
    }

    /** Inserts a strip suggestion: action 0 appends a phrase after the
     *  finished trigger word, 1 replaces the partial word, 2 inserts
     *  the predicted next word/phrase. A trailing space follows, ready
     *  for the next hint. */
    private void applyStripSuggestion(String suggestion, int action) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        feedback();
        String before = textBefore(120);
        List<String> words = Logic.tokens(before);
        String prev = words.isEmpty() ? "" : words.get(words.size() - 1);
        ic.beginBatchEdit();
        if (action == 1) {
            String word = Logic.currentWord(before);
            if (word.length() > 0) ic.deleteSurroundingText(word.length(), 0);
            ic.commitText(suggestion, 1);
        } else if (action == 0) {
            if (!before.endsWith(" ")) ic.commitText(" ", 1);
            ic.commitText(suggestion, 1);
        } else {
            ic.commitText(suggestion, 1);
        }
        if (!suggestion.startsWith(".") && !suggestion.startsWith("@"))
            ic.commitText(" ", 1);
        ic.endBatchEdit();
        // learn locally: last word of a phrase becomes the new context
        List<String> inserted = Logic.tokens(suggestion);
        if (!inserted.isEmpty()) {
            String first = inserted.get(0);
            String last = inserted.get(inserted.size() - 1);
            if (prefs.learnWords() && !passwordField) {
                for (String w : inserted) learnWordCached(w);
                if (action == 0 || action == 2)
                    learnPairCached(prev, first);
                for (int i = 0; i + 1 < inserted.size(); i++)
                    learnPairCached(inserted.get(i), inserted.get(i + 1));
            }
            prevWord = last;
        }
        if (prefs.autoSubmitSearch() && searchField
                && enterAction == EditorInfo.IME_ACTION_SEARCH) {
            ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH);
        }
        afterEdit();
    }

    // ---------- emoji panel ----------

    /** v4.5 emoji panel, reference layout: top tabs
     *  (إيموجي | وجوه نصية | تحيات مزخرفة), then ONE continuous
     *  vertical scroll — recent, faces & hearts, people/hands/
     *  activities, nature, food, travel, objects & clothes, symbols,
     *  flags (Arab countries first) — no separate pages. The bottom
     *  category icon bar jumps to a section and highlights the section
     *  currently scrolled to. Search chips, delete, back-to-keyboard
     *  and settings are all present. System emoji only: no drawing or
     *  sticker pack is claimed, and no online GIF (no INTERNET). */
    private void buildEmojiPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);

        // ---- top tabs + settings / search / back ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ImageButton back = iconButton(R.drawable.ic_ms_keyboard,
                theme.suggestText, "رجوع للكيبورد");
        back.setOnClickListener(v -> {
            feedback(); mode = MODE_LETTERS; refreshKeyboard();
        });
        top.addView(back, new LinearLayout.LayoutParams(dp(42), dp(44)));
        String[] topNames = {"إيموجي", "وجوه نصية", "تحيات مزخرفة"};
        float[] topWeights = {1f, 1.25f, 1.55f};
        for (int i = 0; i < topNames.length; i++) {
            final int tab = i;
            boolean active = emojiTopTab == i;
            Button b = stripButton(topNames[i],
                    active ? Color.parseColor("#191204") : theme.suggestText,
                    active);
            b.setTextSize(13.5f);
            b.setSingleLine(true);
            b.setEllipsize(null);
            b.setPadding(dp(4), dp(4), dp(4), dp(4));
            if (active) {
                GradientDrawable bg = new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{Color.parseColor("#F2D492"), theme.accent});
                bg.setCornerRadius(dp(12));
                b.setBackground(bg);
            }
            b.setOnClickListener(v -> {
                feedback();
                emojiTopTab = tab;
                emojiScrollY = 0;
                refreshKeyboard();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, dp(40), topWeights[i]);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            top.addView(b, lp);
        }
        ImageButton search = iconButton(R.drawable.ic_ms_search,
                emojiSearchOpen || emojiKeyword != null
                        ? theme.accent : theme.suggestText, "بحث إيموجي");
        search.setOnClickListener(v -> {
            feedback();
            emojiTopTab = 0;
            emojiSearchOpen = !emojiSearchOpen;
            if (!emojiSearchOpen) emojiKeyword = null;
            refreshKeyboard();
        });
        top.addView(search, new LinearLayout.LayoutParams(dp(42), dp(44)));
        ImageButton settings = iconButton(R.drawable.ic_ms_settings,
                theme.suggestText, "الإعدادات");
        settings.setOnClickListener(v -> {
            feedback();
            settingsPage = null;
            mode = MODE_SETTINGS;
            refreshKeyboard();
        });
        top.addView(settings, new LinearLayout.LayoutParams(dp(42), dp(44)));
        emojiPanel.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // ---- Arabic keyword search chips (emoji tab, on demand) ----
        if (emojiTopTab == 0 && (emojiSearchOpen || emojiKeyword != null)) {
            HorizontalScrollView chipsScroll = new HorizontalScrollView(this);
            chipsScroll.setHorizontalScrollBarEnabled(false);
            chipsScroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            chips.setPadding(dp(8), 0, dp(8), 0);
            for (String[] row : Dict.EMOJI_KEYWORDS) {
                final String keyword = row[0];
                boolean active = keyword.equals(emojiKeyword);
                Button chip = stripButtonIcon(keyword, R.drawable.ic_ms_search,
                        active ? theme.accent : theme.hint, active);
                chip.setTextSize(13);
                chip.setSingleLine(true);
                chip.setEllipsize(null);
                chip.setPadding(dp(10), dp(4), dp(10), dp(4));
                chip.setOnClickListener(v -> {
                    emojiKeyword = active ? null : keyword;
                    emojiScrollY = 0;
                    refreshKeyboard();
                });
                LinearLayout.LayoutParams chipLp =
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
                chipLp.setMargins(dp(2), dp(1), dp(2), dp(1));
                chips.addView(chip, chipLp);
            }
            chipsScroll.addView(chips);
            emojiPanel.addView(chipsScroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(38)));
        }

        // ---- skin-tone strip (long-press a person/hand emoji) ----
        if (emojiTopTab == 0 && emojiToneBase != null) {
            LinearLayout tones = new LinearLayout(this);
            tones.setOrientation(LinearLayout.HORIZONTAL);
            tones.setGravity(Gravity.CENTER);
            for (String variant : Logic.skinToneVariants(emojiToneBase)) {
                final String item = variant;
                Button tb = new Button(this);
                tb.setText(item);
                tb.setTextSize(26);
                tb.setBackgroundColor(Color.TRANSPARENT);
                tb.setMinHeight(dp(52));
                tb.setOnClickListener(v -> {
                    feedback();
                    commitRaw(item);
                    prefs.saveRecentEmoji(Logic.recentEmojiAdd(
                            prefs.recentEmoji(), item, 32));
                    emojiToneBase = null;
                    refreshKeyboard();
                });
                tones.addView(tb, new LinearLayout.LayoutParams(0, dp(52), 1f));
            }
            emojiPanel.addView(tones, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
        }

        // ---- continuous scroll ----
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        final java.util.List<View> sectionHeaders = new java.util.ArrayList<>();
        if (emojiTopTab == 1) {
            // kaomoji / text faces
            List<String> items = new java.util.ArrayList<>(
                    java.util.Arrays.asList(Dict.TEXT_FACES));
            items.addAll(prefs.smileys());
            addEmojiSection(content, theme, "وجوه نصية", items, 4, true,
                    sectionHeaders);
        } else if (emojiTopTab == 2) {
            // decorated greetings: our editable phrases, by category
            for (Map.Entry<String, List<String>> e : prefs.phrases().entrySet())
                addPhraseSection(content, theme, e.getKey(), e.getValue(),
                        sectionHeaders);
        } else if (emojiKeyword != null) {
            addEmojiSection(content, theme, "نتائج «" + emojiKeyword + "»",
                    Logic.emojiForKeyword(emojiKeyword), 8, false,
                    sectionHeaders);
        } else {
            for (int section = 0;
                 section < Logic.EMOJI_SECTION_NAMES.length; section++) {
                addEmojiSection(content, theme,
                        Logic.EMOJI_SECTION_NAMES[section],
                        Logic.emojiSectionItems(section, prefs.recentEmoji()),
                        8, false, sectionHeaders);
            }
        }
        scroll.addView(content);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        if (emojiTopTab != 0) {
            emojiPanel.addView(panelBottomRow(theme));
            scroll.post(() -> scroll.scrollTo(0, emojiScrollY));
            return;
        }

        // ---- bottom category icon bar + delete ----
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final Button[] sectionButtons =
                new Button[Logic.EMOJI_SECTION_NAMES.length];
        for (int i = 0; i < Logic.EMOJI_SECTION_NAMES.length; i++) {
            final int section = i;
            Button b = new Button(this);
            b.setText(Logic.EMOJI_SECTION_GLYPHS[i]);
            b.setTextSize(19);
            b.setAllCaps(false);
            b.setContentDescription(Logic.EMOJI_SECTION_NAMES[i]);
            b.setPadding(0, 0, 0, 0);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setOnClickListener(v -> {
                feedback();
                if (emojiKeyword != null) {
                    emojiKeyword = null;
                    emojiPendingSection = section;
                    refreshKeyboard();
                } else if (section < sectionHeaders.size()) {
                    scroll.smoothScrollTo(0,
                            sectionHeaders.get(section).getTop());
                }
            });
            sectionButtons[i] = b;
            bottom.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1f));
        }
        ImageButton del = iconButton(R.drawable.ic_ms_backspace,
                theme.suggestText, "حذف");
        del.setOnClickListener(v -> { feedback(); deleteBefore(); afterEdit(); });
        bottom.addView(del, new LinearLayout.LayoutParams(0, dp(48), 1f));
        emojiPanel.addView(bottom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        final Runnable highlight = () -> {
            for (int i = 0; i < sectionButtons.length; i++) {
                boolean active = emojiKeyword == null && i == emojiSection;
                if (active) {
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(Color.argb(52, 217, 169, 63));
                    bg.setCornerRadius(dp(12));
                    bg.setStroke(dp(1), theme.accent);
                    sectionButtons[i].setBackground(bg);
                } else {
                    sectionButtons[i].setBackgroundColor(Color.TRANSPARENT);
                }
            }
        };
        highlight.run();
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            emojiScrollY = y;
            if (emojiKeyword != null) return;
            int[] tops = new int[sectionHeaders.size()];
            for (int i = 0; i < tops.length; i++)
                tops[i] = sectionHeaders.get(i).getTop();
            int current = Logic.emojiSectionAt(y, tops);
            if (current != emojiSection) {
                emojiSection = current;
                highlight.run();
            }
        });
        scroll.post(() -> {
            if (emojiPendingSection >= 0
                    && emojiPendingSection < sectionHeaders.size()) {
                emojiSection = emojiPendingSection;
                emojiPendingSection = -1;
                scroll.scrollTo(0, sectionHeaders.get(emojiSection).getTop());
                highlight.run();
            } else {
                scroll.scrollTo(0, emojiScrollY);
            }
        });
    }

    /** One section of the continuous emoji scroll: gold header plus an
     *  8-column (4 for kaomoji) grid of large, comfortable cells. */
    private void addEmojiSection(LinearLayout content, Prefs.Theme theme,
                                 String title, List<String> items,
                                 int perRow, boolean textFaces,
                                 java.util.List<View> sectionHeaders) {
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextColor(theme.accent);
        header.setTextSize(13.5f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(2));
        content.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));
        sectionHeaders.add(header);
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("لا شيء هنا بعد");
            empty.setTextColor(theme.hint);
            empty.setTextSize(13);
            empty.setGravity(Gravity.CENTER);
            content.addView(empty, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(40)));
            return;
        }
        for (int i = 0; i < items.size(); i += perRow) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + perRow, items.size()); j++) {
                final String item = items.get(j);
                TextView cell = new TextView(this);
                cell.setText(item);
                cell.setTextSize(textFaces || item.length() > 4 ? 14 : 24);
                cell.setTextColor(theme.text);
                cell.setGravity(Gravity.CENTER);
                cell.setIncludeFontPadding(false);
                cell.setClickable(true);
                cell.setOnClickListener(v -> {
                    feedback();
                    commitRaw(item);
                    if (!textFaces)
                        prefs.saveRecentEmoji(Logic.recentEmojiAdd(
                                prefs.recentEmoji(), item, 32));
                });
                if (!textFaces && Logic.acceptsSkinTone(item)) {
                    cell.setOnLongClickListener(v -> {
                        feedback();
                        emojiToneBase = item;
                        refreshKeyboard();
                        return true;
                    });
                }
                row.addView(cell,
                        new LinearLayout.LayoutParams(0, dp(48), 1f));
            }
            // pad a short last row so cells keep their column width
            for (int j = Math.min(i + perRow, items.size());
                 j < i + perRow; j++)
                row.addView(new View(this),
                        new LinearLayout.LayoutParams(0, dp(48), 1f));
            content.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        }
    }

    /** One decorated-greetings section: two phrase buttons per row. */
    private void addPhraseSection(LinearLayout content, Prefs.Theme theme,
                                  String title, List<String> items,
                                  java.util.List<View> sectionHeaders) {
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextColor(theme.accent);
        header.setTextSize(13.5f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(2));
        content.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));
        sectionHeaders.add(header);
        if (items == null) return;
        for (int i = 0; i < items.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            for (int j = i; j < Math.min(i + 2, items.size()); j++) {
                final String item = items.get(j);
                Button b = new Button(this);
                b.setText(item);
                b.setTextSize(14);
                b.setTextColor(theme.text);
                b.setBackgroundColor(Color.TRANSPARENT);
                b.setAllCaps(false);
                b.setMaxLines(2);
                b.setPadding(dp(6), dp(4), dp(6), dp(4));
                b.setOnClickListener(v -> { feedback(); commitRaw(item); });
                row.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1f));
            }
            content.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
        }
    }

    private Layouts.Key spaceKey() {
        Layouts.Key k = new Layouts.Key(" ");
        k.action = Layouts.A_SPACE;
        return k;
    }

    private Layouts.Key enterKey() {
        Layouts.Key k = new Layouts.Key(enterLabel);
        k.action = Layouts.A_ENTER;
        return k;
    }


    // ---------- decorated phrases panel ----------

    private void buildPhrasesPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        Map<String, List<String>> phrases = prefs.phrases();
        List<String> categories = new java.util.ArrayList<>(phrases.keySet());
        if (phrasesCategory >= categories.size()) phrasesCategory = 0;

        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < categories.size(); i++) {
            Button tab = stripButton(categories.get(i),
                    i == phrasesCategory ? theme.accent : theme.suggestText,
                    i == phrasesCategory);
            final int idx = i;
            tab.setOnClickListener(v -> { phrasesCategory = idx; refreshKeyboard(); });
            tabs.addView(tab);
        }
        Button convert = stripButtonIcon("زخرفة آخر كلمة",
                R.drawable.ic_ms_auto_awesome, theme.accent, true);
        convert.setOnClickListener(v -> decorateLastWord());
        tabs.addView(convert);
        tabsScroll.addView(tabs);
        emojiPanel.addView(tabsScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));
        // (tabs themselves are 42dp inside, with margins — no overlap)

        ScrollView scroll = new ScrollView(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        List<String> items = categories.isEmpty()
                ? new java.util.ArrayList<String>()
                : phrases.get(categories.get(phrasesCategory));
        int perRow = 2;
        for (int i = 0; i < items.size(); i += perRow) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + perRow, items.size()); j++) {
                final String item = items.get(j);
                Button b = new Button(this);
                b.setText(item);
                b.setTextSize(15);
                b.setTextColor(theme.text);
                b.setBackgroundColor(Color.TRANSPARENT);
                b.setAllCaps(false);
                b.setPadding(dp(6), dp(10), dp(6), dp(10));
                b.setOnClickListener(v -> {
                    feedback();
                    commitRaw(item);
                });
                row.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1f));
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        }
        scroll.addView(grid);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        emojiPanel.addView(panelBottomRow(theme));
    }

    private LinearLayout panelBottomRow(Prefs.Theme theme) {
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        Button back = stripButton(arabic ? "أبجد" : "ABC", theme.suggestText, true);
        back.setOnClickListener(v -> { mode = MODE_LETTERS; refreshKeyboard(); });
        bottom.addView(back, new LinearLayout.LayoutParams(0, dp(54), 1.4f));
        Button space = stripButton(arabic ? "العربية" : "English",
                theme.suggestText, false);
        space.setOnClickListener(v -> onKey(spaceKey()));
        bottom.addView(space, new LinearLayout.LayoutParams(0, dp(54), 3f));
        ImageButton del = iconButton(R.drawable.ic_ms_backspace,
                theme.suggestText, "حذف");
        del.setOnClickListener(v -> { feedback(); deleteBefore(); afterEdit(); });
        bottom.addView(del, new LinearLayout.LayoutParams(0, dp(54), 1.2f));
        if ("↵".equals(enterLabel)) {
            ImageButton enter = iconButton(R.drawable.ic_ms_keyboard_return,
                    theme.accent, "إدخال");
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(54), 1.4f));
        } else {
            Button enter = stripButton(enterLabel, theme.accent, true);
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(54), 1.4f));
        }
        return bottom;
    }

    // ---------- clipboard & decoration ----------

    private String clipboardText() {
        try {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return null;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            CharSequence text = clip.getItemAt(0).coerceToText(this);
            return text == null ? null : text.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private void pasteClipboard() {
        feedback();
        String text = clipboardText();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (text != null && text.length() > 0) {
            ic.commitText(text, 1);
            afterEdit();
        } else {
            ic.performContextMenuAction(android.R.id.paste);
            afterEdit();
        }
    }

    /** Decorate the selected text, or the last word; each press cycles
     *  to the next style. */
    private void decorateLastWord() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || passwordField) return;
        feedback();
        String before = textBefore(200);
        CharSequence selected = ic.getSelectedText(0);
        String original;
        boolean replacingDecorated = decorOriginal != null && decorDecorated != null
                && before.endsWith(decorDecorated);
        if (selected != null && selected.length() > 0
                && !selected.toString().equals(decorDecorated)) {
            original = selected.toString().trim();
            decorPos = -1;
            decorDecorated = null;
        } else if (replacingDecorated) {
            original = decorOriginal;
        } else {
            original = Logic.currentWord(before);
            decorPos = -1;
            if (original.length() == 0) {
                Toast.makeText(this, "اكتب كلمة أولًا ثم اضغط زر الزخرفة",
                        Toast.LENGTH_SHORT).show();
                return;
            }
        }
        List<Integer> styles = Decorate.stylesFor(original);
        if (styles.isEmpty()) return;
        decorPos = (decorPos + 1) % styles.size();
        String decorated = Decorate.transform(original, styles.get(decorPos));
        ic.beginBatchEdit();
        if (selected != null && selected.length() > 0
                && !replacingDecorated) {
            ic.commitText(decorated, 1);
        } else if (replacingDecorated) {
            ic.deleteSurroundingText(decorDecorated.length(), 0);
            ic.commitText(decorated, 1);
        } else {
            ic.deleteSurroundingText(original.length(), 0);
            ic.commitText(decorated, 1);
        }
        ic.endBatchEdit();
        decorOriginal = original;
        decorDecorated = decorated;
        afterEdit();
    }

    // ---------- input helpers ----------

    private String textBefore(int max) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence cs = ic.getTextBeforeCursor(max, 0);
        return cs == null ? "" : cs.toString();
    }

    private void commitRaw(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
        afterEdit();
    }

    private void deleteBefore() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence selected = ic.getSelectedText(0);
        if (selected != null && selected.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        String before = textBefore(4);
        if (before.length() == 0) return;
        int len = Character.charCount(before.codePointBefore(before.length()));
        // combining marks / diacritics go with their base letter in one press
        ic.deleteSurroundingText(len, 0);
    }

    private void sendDpad(int keyCode) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
        ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
        scheduleStrip();
    }

    private void afterEdit() {
        // strip updates are coalesced; layout rebuilds wait for key-up
        scheduleStrip();
    }

    @Override public void onKeyUp(Layouts.Key key) {
        boolean rebuild = false;
        if (pendingShiftOff) {
            pendingShiftOff = false;
            if (shiftState == 1) { shiftState = 0; rebuild = true; }
        }
        if (!arabic && prefs.autoCap() && shiftState == 0 && mode == MODE_LETTERS
                && Logic.shouldCapitalize(textBefore(80))) {
            shiftState = 1;
            rebuild = true;
        }
        if (rebuild) refreshKeyboard();
        else scheduleStrip();
    }

    @Override public void onCancelCommitted(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || text == null) return;
        ic.deleteSurroundingText(text.length(), 0);
        scheduleStrip();
    }

    @Override public void onSlideReplace(String oldText, Layouts.Key newKey) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String text = newKey.text != null ? newKey.text : newKey.label;
        ic.beginBatchEdit();
        ic.deleteSurroundingText(oldText.length(), 0);
        ic.commitText(text, 1);
        ic.endBatchEdit();
        scheduleStrip();
    }

    /** Swipe left/right on the space bar: switch Arabic <-> English,
     *  once per swipe, writing no space (KeyboardView guarantees both). */
    @Override public void onSpaceSwipeLanguage() {
        feedback();
        setLanguage(!arabic, true);
    }

    private void feedback() {
        if (prefs.vibrate()) {
            try {
                if (vibrator != null && vibrator.hasVibrator()) {
                    int ms = prefs.vibrateMs();
                    if (Build.VERSION.SDK_INT >= 26) {
                        if (vibEffect == null || vibEffectMs != ms) {
                            vibEffectMs = ms;
                            vibEffect = VibrationEffect.createOneShot(ms,
                                    VibrationEffect.DEFAULT_AMPLITUDE);
                        }
                        vibrator.vibrate(vibEffect);
                    } else {
                        vibrator.vibrate(ms);
                    }
                }
            } catch (Exception ignored) { }
        }
        sounds.play(prefs.soundStyle(), prefs.soundVolume());
    }

    @Override public void onPressFeedback() { feedback(); }

    // ---------- key handling ----------

    @Override public void onKey(Layouts.Key key) {
        try {
            onKeyInternal(key);
        } catch (Exception e) {
            // one bad key/panel state must never crash the keyboard
            scheduleStrip();
        }
    }

    private void onKeyInternal(Layouts.Key key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        switch (key.action) {
            case Layouts.A_DELETE: {
                long now = System.currentTimeMillis();
                deleteStreak = (now - lastDeleteAt < 160) ? deleteStreak + 1 : 0;
                lastDeleteAt = now;
                if (deleteStreak > 28 && deleteStreak % 4 == 0) {
                    deleteWord();   // long hold accelerates into word delete
                } else {
                    deleteBefore();
                    afterEdit();
                }
                break;
            }
            case Layouts.A_SHIFT:
                if (arabic) {
                    diacritics = !diacritics;
                } else {
                    shiftState = shiftState == 0 ? 1 : 0;
                }
                refreshKeyboard();
                break;
            case Layouts.A_LANG:
                setLanguage(!arabic, true);
                break;
            case Layouts.A_SYMBOLS:
                mode = MODE_SYMBOLS;
                refreshKeyboard();
                break;
            case Layouts.A_SYMBOLS2:
                mode = MODE_SYMBOLS2;
                refreshKeyboard();
                break;
            case Layouts.A_LETTERS:
                mode = MODE_LETTERS;
                refreshKeyboard();
                break;
            case Layouts.A_EMOJI:
                mode = MODE_EMOJI;
                refreshKeyboard();
                break;
            case Layouts.A_PHRASES:
                mode = MODE_PHRASES;
                refreshKeyboard();
                break;
            case Layouts.A_SETTINGS:
                settingsPage = null;
                mode = MODE_SETTINGS;
                refreshKeyboard();
                break;
            case Layouts.A_NUMPAD:
                mode = MODE_NUMPAD;
                refreshKeyboard();
                break;
            case Layouts.A_MIC:
                startVoice();
                break;
            case Layouts.A_LEFT:
                cursorMove(true);
                break;
            case Layouts.A_RIGHT:
                cursorMove(false);
                break;
            case Layouts.A_ENTER:
                handleEnter();
                break;
            case Layouts.A_SPACE:
                handleSpace();
                break;
            case Layouts.A_DOT:
                commitPunctuation(".");
                break;
            default: { // A_CHAR
                String text = key.text;
                if (text == null) text = key.label;
                if (text.length() == 1 && !Character.isLetterOrDigit(text.charAt(0))
                        && ".,!?؟،؛:;".contains(text)) {
                    commitPunctuation(text);
                } else {
                    if (prefs.autoSpace() && text.length() > 0
                            && Character.isLetter(text.charAt(0))
                            && Logic.needsAutoSpace(textBefore(8), text)) {
                        ic.commitText(" ", 1);
                    }
                    ic.commitText(text, 1);
                    if (!arabic && shiftState == 1) pendingShiftOff = true;
                    afterEdit();
                }
                break;
            }
        }
    }

    @Override public void onAlternate(String text, boolean replaceCommitted) {
        if ("\u0001caps".equals(text)) {
            if (!arabic) {
                shiftState = shiftState == 2 ? 0 : 2;
                refreshKeyboard();
            }
            return;
        }
        if ("الإعدادات".equals(text)) {
            settingsPage = null;
            mode = MODE_SETTINGS;
            refreshKeyboard();
            return;
        }
        if ("\u0001numpad".equals(text)) {
            feedback();
            mode = MODE_NUMPAD;
            refreshKeyboard();
            return;
        }
        if ("\u0001voice".equals(text)) {
            startVoice();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        feedback();
        ic.beginBatchEdit();
        if (replaceCommitted) ic.deleteSurroundingText(1, 0);
        ic.commitText(text, 1);
        ic.endBatchEdit();
        if (!arabic && shiftState == 1) pendingShiftOff = true;
        afterEdit();
    }

    /** Sentence punctuation hugs the previous word: «word .» typed
     *  with a space becomes «word.», and the finished word still gets
     *  its AutoText/correction/learning pass. */
    private void commitPunctuation(String punct) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int spaces = passwordField ? 0
                : Logic.spacesBeforePunctuation(textBefore(12), punct);
        ic.beginBatchEdit();
        if (spaces > 0) ic.deleteSurroundingText(spaces, 0);
        ic.endBatchEdit();
        finishWord();
        commitRaw(punct);
    }

    private void handleSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String before = textBefore(80);
        int action = passwordField ? 1
                : Logic.spaceAction(before, prefs.doubleSpacePeriod());
        if (action == 0) return; // leading / duplicate space: ignore
        if (action == 2) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(1, 0);
            ic.commitText(". ", 1);
            ic.endBatchEdit();
            afterEdit();
            return;
        }
        finishWord();
        ic.commitText(" ", 1);
        afterEdit();
    }

    /** Runs AutoText expansion / quick fixes / auto-correct / learning
     *  for the word just finished (before space or punctuation is added). */
    private void finishWord() {
        if (passwordField) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String word = Logic.currentWord(textBefore(80));
        if (word.length() == 0) return;

        String beforeWord = Logic.previousWord(textBefore(120), word);
        if (prefs.autoTextOn()) {
            String expansion = Logic.autoTextExpansion(word, autoText());
            if (expansion != null) {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(word.length(), 0);
                ic.commitText(expansion, 1);
                ic.endBatchEdit();
                prevWord = Logic.currentWord(expansion);
                return;
            }
        }
        String replacement = null;
        if (prefs.quickFixes()) {
            String fix = Logic.quickFix(word);
            if (fix != null) replacement = Logic.matchCase(word, fix);
        }
        if (replacement == null && prefs.autoCorrect()) {
            replacement = Logic.correction(word, Logic.isArabic(word),
                    learned(), customDict());
        }
        if (replacement != null && !replacement.equals(word)) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(word.length(), 0);
            ic.commitText(replacement, 1);
            ic.endBatchEdit();
            if (prefs.learnWords() && !passwordField) {
                learnWordCached(replacement);
                learnPairCached(beforeWord, replacement);
            }
            prevWord = replacement;
        } else {
            if (prefs.learnWords() && word.length() >= 2 && !passwordField) {
                learnWordCached(word);
                learnPairCached(beforeWord, word);
            }
            prevWord = word;
        }
    }

    private void handleEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        finishWord();
        if (enterAction != EditorInfo.IME_ACTION_NONE
                && enterAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(enterAction);
        } else {
            ic.commitText("\n", 1);
        }
        afterEdit();
    }

    private void setLanguage(boolean toArabic, boolean save) {
        if (save) autoSwitchedToEnglish = false; // manual choice wins
        arabic = toArabic;
        shiftState = 0;
        diacritics = false;
        if (mode != MODE_NUMERIC) mode = MODE_LETTERS;
        if (save) prefs.putString(Prefs.LANGUAGE, arabic ? "ar" : "en");
        refreshKeyboard();
    }

    private void openSettings() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void startVoice() {
        feedback();
        Intent intent = new Intent(this, VoiceActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(VoiceActivity.EXTRA_ARABIC, arabic);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "الإدخال الصوتي غير متوفر على هذا الجهاز",
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Called by VoiceActivity with the recognized text. */
    public void commitVoiceText(String text) {
        if (text == null || text.trim().length() == 0) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String before = textBefore(4);
        String insert = text.trim();
        if (before.length() > 0 && !before.endsWith(" ") && !before.endsWith("\n"))
            insert = " " + insert;
        ic.commitText(insert + " ", 1);
        afterEdit();
    }

    @Override public void onGesture(int direction) {
        int action;
        switch (direction) {
            case 0: action = prefs.getInt(Prefs.GESTURE_LEFT, 0); break;
            case 1: action = prefs.getInt(Prefs.GESTURE_RIGHT, 0); break;
            case 2: action = prefs.getInt(Prefs.GESTURE_UP, 0); break;
            default: action = prefs.getInt(Prefs.GESTURE_DOWN, 0); break;
        }
        feedback();
        switch (action) {
            case Logic.G_LANG: setLanguage(!arabic, true); break;
            case Logic.G_DELETE_WORD: deleteWord(); break;
            case Logic.G_HIDE: requestHideSelf(0); break;
            case Logic.G_SYMBOLS:
                mode = mode == MODE_SYMBOLS ? MODE_LETTERS : MODE_SYMBOLS;
                refreshKeyboard();
                break;
            case Logic.G_EMOJI:
                mode = MODE_EMOJI;
                refreshKeyboard();
                break;
            case Logic.G_SETTINGS:
                settingsPage = null;
                mode = MODE_SETTINGS;
                refreshKeyboard();
                break;
            case Logic.G_PASTE: pasteClipboard(); break;
            case Logic.G_FIRST_SUGGESTION:
                if (!currentSuggestions.isEmpty()) {
                    int act = currentSuggestionActions.isEmpty()
                            ? 2 : currentSuggestionActions.get(0);
                    applyStripSuggestion(currentSuggestions.get(0), act);
                }
                break;
            case Logic.G_CAPS:
                if (arabic) diacritics = !diacritics;
                else shiftState = shiftState == 2 ? 0 : 2;
                refreshKeyboard();
                break;
            case Logic.G_PHRASES:
                mode = MODE_PHRASES;
                refreshKeyboard();
                break;
            case Logic.G_DECORATE: decorateLastWord(); break;
            case Logic.G_CLIPBOARD:
                clipTab = 0;
                mode = MODE_CLIPBOARD;
                refreshKeyboard();
                break;
            default: break;
        }
    }

    private void deleteWord() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String before = textBefore(120);
        if (before.length() == 0) return;
        int i = before.length();
        while (i > 0 && before.charAt(i - 1) == ' ') i--;
        while (i > 0 && Logic.isWordChar(before.charAt(i - 1))) i--;
        int count = before.length() - i;
        if (count > 0) ic.deleteSurroundingText(count, 0);
        afterEdit();
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (prefs.getBool(Prefs.VOLUME_KEYS_CURSOR, false)) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                sendDpad(KeyEvent.KEYCODE_DPAD_LEFT);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                sendDpad(KeyEvent.KEYCODE_DPAD_RIGHT);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public void onUpdateSelection(int oldSelStart, int oldSelEnd,
                                            int newSelStart, int newSelEnd,
                                            int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        selStart = newSelStart;
        selEnd = newSelEnd;
        updateToolStates();
        if (root != null && mode == MODE_LETTERS) scheduleStrip();
    }
    // ---------- v4.1 panels: edit bar, settings grid, clipboard,
    // calculator and the big number pad. All inside the keyboard area,
    // like the reference; the letters screen keeps its single top bar.

    /** Gold tile background (settings grid / numpad gold column). */
    private GradientDrawable goldTileBg(Prefs.Theme theme) {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#F4D27E"),
                        Color.parseColor("#DFAF45"),
                        Color.parseColor("#B0822A")});
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#8A6825"));
        return bg;
    }

    private GradientDrawable darkTileBg(Prefs.Theme theme) {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#29231A"),
                        Color.parseColor("#171410"),
                        Color.parseColor("#0C0B09")});
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), theme.accent);
        return bg;
    }

    /** v4.2 design system (one set of sizes everywhere): side padding
     *  6dp, gaps 3dp, bar/header height 46dp, bar icons 24dp, tile
     *  icons 32dp in 72dp tiles, tile corner 12dp, edit-bar pill
     *  corner 23dp, row height 52dp. */

    /** The reference edit toolbar (user screenshot): black pill with a
     *  thin gold frame and rounded corners, evenly spaced gold icons —
     *  close, select all, copy, cut, cursor left/right, paste,
     *  clipboard, select mode. Shown above the letters when its
     *  settings tile is on, and inside the settings/clipboard/
     *  calculator panels. The clipboard button OPENS the clipboard
     *  panel and never pastes; only the paste button pastes. */
    /** Material Symbols resource for an icon name from Logic. */
    private int iconRes(String name) {
        switch (name) {
            case "cancel": return R.drawable.ic_ms_cancel;
            case "select_all": return R.drawable.ic_ms_select_all;
            case "content_copy": return R.drawable.ic_ms_content_copy;
            case "content_cut": return R.drawable.ic_ms_content_cut;
            case "chevron_left": return R.drawable.ic_ms_chevron_left;
            case "chevron_right": return R.drawable.ic_ms_chevron_right;
            case "library_add": return R.drawable.ic_ms_library_add;
            case "assignment": return R.drawable.ic_ms_assignment;
            case "edit_note": return R.drawable.ic_ms_edit_note;
            default: return R.drawable.ic_ms_settings;
        }
    }

    /** Brief gold flash so copy/cut/paste visibly confirm in one tap. */
    private void flashButton(final View view, Prefs.Theme theme) {
        if (view == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(theme.accent);
        bg.setAlpha(90);
        view.setBackground(bg);
        final android.graphics.drawable.Drawable oldBg = view.getBackground();
        view.postDelayed(() -> view.setBackground(oldBg), 320);
    }

    private LinearLayout editBar(Prefs.Theme theme, boolean overLetters) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bar.setPadding(dp(6), 0, dp(6), 0);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#29231A"),
                        Color.parseColor("#171410"),
                        Color.parseColor("#0C0B09")});
        bg.setCornerRadius(dp(23));
        bg.setStroke(dp(1), theme.accent);
        bar.setBackground(bg);
        // v4.3 distinct icons (Logic.EDIT_BAR_ICONS): X-in-circle,
        // dashed select, two squares copy, scissors, chevrons,
        // squares-with-+ paste, board-with-list clipboard, pencil edit
        String[] labels = {
            overLetters ? "إخفاء شريط التحرير" : "رجوع للحروف",
            "تحديد الكل", "نسخ", "قص", "مؤشر يسار", "مؤشر يمين",
            "لصق", "الحافظة", "وضع التحديد"
        };
        boolean hasClip = clipboardText() != null
                && clipboardText().length() > 0;
        editBarButtons.clear();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            ImageButton b = new ImageButton(this);
            b.setImageDrawable(icons.sized(iconRes(Logic.editBarIcon(idx)),
                    idx == 8 && selectMode ? theme.accent : theme.suggestText,
                    dp(26)));
            b.setContentDescription(labels[i]);
            b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setPadding(0, 0, 0, 0);
            boolean enabled = Logic.editBarEnabled(idx, hasSelection(),
                    hasClip);
            b.setEnabled(enabled);
            b.setAlpha(enabled ? 1f : 0.35f);
            b.setOnClickListener(v -> {
                feedback();
                switch (Logic.editBarAction(idx)) {
                    case "close":
                        if (overLetters) {
                            // X hides the bar itself (saved state off)
                            prefs.putBool(Prefs.EDIT_BAR_ON, false);
                        } else {
                            mode = MODE_LETTERS;
                        }
                        refreshKeyboard();
                        break;
                    case "selectAll":
                        contextAction(android.R.id.selectAll);
                        break;
                    case "copy":
                        contextAction(android.R.id.copy);
                        flashButton(v, theme);
                        Toast.makeText(this, "تم النسخ ✓",
                                Toast.LENGTH_SHORT).show();
                        break;
                    case "cut":
                        contextAction(android.R.id.cut);
                        flashButton(v, theme);
                        Toast.makeText(this, "تم القص ✓",
                                Toast.LENGTH_SHORT).show();
                        break;
                    case "left":
                        cursorMove(true);
                        break;
                    case "right":
                        cursorMove(false);
                        break;
                    case "paste":
                        pasteClipboard();
                        flashButton(v, theme);
                        break;
                    case "clipboard":
                        // opens the clipboard panel — never pastes
                        clipTab = 0;
                        mode = MODE_CLIPBOARD;
                        refreshKeyboard();
                        break;
                    default: // selectMode
                        selectMode = !selectMode;
                        Toast.makeText(this, selectMode
                                ? "وضع التحديد: الأسهم توسّع التحديد"
                                : "وضع التحديد متوقف", Toast.LENGTH_SHORT).show();
                        refreshKeyboard();
                        break;
                }
            });
            editBarButtons.add(b);
            bar.addView(b, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        return bar;
    }

    /** Adds the edit bar to a panel with the shared side padding. */
    private void addPanelEditBar(Prefs.Theme theme) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        lp.setMargins(dp(6), dp(4), dp(6), dp(4));
        emojiPanel.addView(editBar(theme, false), lp);
    }

    private TextView panelTitle(Prefs.Theme theme, String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(theme.accent);
        t.setPadding(dp(6), dp(8), dp(6), dp(4));
        return t;
    }

    // ---------- settings grid (inside the keyboard) ----------

    private View settingsTile(Prefs.Theme theme, int iconRes, String label,
                              String page) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(goldTileBg(theme));
        tile.setPadding(dp(2), dp(8), dp(2), dp(8));
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageDrawable(icons.sized(iconRes,
                Color.parseColor("#191204"), dp(32)));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(12);
        text.setTextColor(theme.suggestText);
        text.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        text.setMaxLines(2);
        text.setMinHeight(dp(34));
        text.setPadding(dp(2), dp(4), dp(2), 0);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.addView(tile, new LinearLayout.LayoutParams(dp(72), dp(72)));
        wrap.addView(text, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        wrap.setOnClickListener(v -> { feedback(); onSettingsTile(page); });
        return wrap;
    }

    private void buildSettingsPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        addPanelEditBar(theme);
        if (settingsPage != null) {
            buildSettingsPage(theme, settingsPage);
            return;
        }
        // v4.6: tiles grouped (Logic.SETTINGS_GROUPS) with a jump
        // chip per group, instead of one flat 27-tile wall. The
        // most-used settings are the first group, one tap away.
        java.util.Map<String, Object[]> byPage = new java.util.HashMap<>();
        Object[][] tiles = {
            {R.drawable.ic_ms_palette, "شكل لوحة المفاتيح", "shape"},
            {R.drawable.ic_ms_font_download, "الخط", "font"},
            {R.drawable.ic_ms_height, "حجم لوحة المفاتيح", "size"},
            {R.drawable.ic_ms_format_size, "حجم الخط", "fontsize"},
            {R.drawable.ic_ms_volume_up, "صوت لوحة المفاتيح", "sound"},
            {R.drawable.ic_ms_light_mode, "إضاءة لوحة المفاتيح", "light"},
            {R.drawable.ic_ms_language, "اللغات ولوحة المفاتيح", "langs"},
            {R.drawable.ic_ms_numbers, "صف الأرقام", "numrow"},
            {R.drawable.ic_ms_calculate, "لوحة الأرقام الكبيرة", "numpad"},
            {R.drawable.ic_ms_text_select_start, "مؤشر الكتابة", "cursor"},
            {R.drawable.ic_ms_tune, "تخصيص شريط الأدوات", "toolbar"},
            {R.drawable.ic_ms_edit_note,
                    prefs.editBarOn() ? "شريط التحرير ✓" : "شريط التحرير",
                    "editbar"},
            {R.drawable.ic_ms_spellcheck, "التصحيح والاقتراحات", "correct"},
            {R.drawable.ic_ms_auto_awesome, "زخرفة", "decor"},
            {R.drawable.ic_ms_keyboard_capslock, "الكتابة بحرف كبير", "caps"},
            {R.drawable.ic_ms_gesture, "الكتابة بالتمرير", "swipe"},
            {R.drawable.ic_ms_translate, "مشاركة للترجمة", "translate"},
            {R.drawable.ic_ms_calculate, "حاسبة", "calc"},
            {R.drawable.ic_ms_assignment, "الحافظة", "clip"},
            {R.drawable.ic_ms_format_quote, "الجمل المستخدمة", "used"},
            {R.drawable.ic_ms_keyboard, "طريقة اليد الواحدة", "onehand"},
            {R.drawable.ic_ms_help, "الأسئلة الشائعة", "faq"},
            {R.drawable.ic_ms_star, "قيّمنا على GitHub", "rate"},
            {R.drawable.ic_ms_favorite, "تابعنا", "follow"},
            {R.drawable.ic_ms_share, "مشاركة", "share"},
            {R.drawable.ic_ms_bug_report, "تقرير الأخطاء", "bug"},
            {R.drawable.ic_ms_settings, "المزيد من الإعدادات", "more"},
        };
        for (Object[] tile : tiles) byPage.put((String) tile[2], tile);

        final ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(3), dp(3), dp(3), dp(6));
        final java.util.List<View> groupHeaders = new java.util.ArrayList<>();

        // group jump chips (fast access without scrolling the wall)
        android.widget.HorizontalScrollView chipsScroll =
                new android.widget.HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        chips.setPadding(dp(6), dp(2), dp(6), dp(2));
        for (int g = 0; g < Logic.SETTINGS_GROUPS.length; g++) {
            final int groupIndex = g;
            Button chip = stripButton(Logic.SETTINGS_GROUPS[g][0],
                    theme.suggestText, g == 0);
            chip.setTextSize(13);
            chip.setBackground(tileBackground(theme, g == 0));
            chip.setPadding(dp(12), dp(4), dp(12), dp(4));
            chip.setOnClickListener(v -> {
                feedback();
                if (groupIndex < groupHeaders.size()) {
                    View header = groupHeaders.get(groupIndex);
                    scroll.post(() -> scroll.smoothScrollTo(0,
                            Math.max(0, header.getTop() - dp(4))));
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
            clp.setMargins(dp(3), 0, dp(3), 0);
            chips.addView(chip, clp);
        }
        chipsScroll.addView(chips);
        emojiPanel.addView(chipsScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        int perRow = 4;
        for (String[] group : Logic.SETTINGS_GROUPS) {
            TextView header = panelTitle(theme, group[0]);
            header.setTextSize(14);
            header.setPadding(dp(8), dp(10), dp(8), dp(2));
            body.addView(header);
            groupHeaders.add(header);
            for (int i = 1; i < group.length; i += perRow) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                int rowEnd = Math.min(i + perRow, group.length);
                for (int j = i; j < rowEnd; j++) {
                    Object[] tile = byPage.get(group[j]);
                    if (tile == null) continue;
                    View tileView = settingsTile(theme, (Integer) tile[0],
                            (String) tile[1], (String) tile[2]);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                    row.addView(tileView, lp);
                }
                for (int j = rowEnd; j < i + perRow; j++)
                    row.addView(new View(this),
                            new LinearLayout.LayoutParams(0, dp(10), 1f));
                body.addView(row);
            }
        }
        scroll.addView(body);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void onSettingsTile(String page) {
        switch (page) {
            case "numpad":
                mode = MODE_NUMPAD;
                break;
            case "calc":
                mode = MODE_CALC;
                break;
            case "clip":
                clipTab = 0;
                mode = MODE_CLIPBOARD;
                break;
            case "used":
                clipTab = 1;
                mode = MODE_CLIPBOARD;
                break;
            case "decor":
                clipTab = 2;
                mode = MODE_CLIPBOARD;
                break;
            case "editbar": {
                // v4.2: toggle the edit toolbar above the letters;
                // turning it on goes straight to the letters to use it
                boolean on = Logic.toggleEditBar(prefs.editBarOn());
                prefs.putBool(Prefs.EDIT_BAR_ON, on);
                Toast.makeText(this, on
                        ? "شريط التحرير ظاهر فوق الكيبورد"
                        : "شريط التحرير مخفي", Toast.LENGTH_SHORT).show();
                if (on) mode = MODE_LETTERS;
                break;
            }
            case "more":
                openSettings();
                return;
            case "translate":
                shareForTranslate();
                return;
            case "rate":
                openUrl("https://github.com/devmishari2007/Keyboardy",
                        "GitHub");
                return;
            case "follow":
                openUrl("https://t.me/TheLoneSpiderDev", "قناة تيليغرام");
                return;
            case "share":
                shareText("كيبوردي — لوحة مفاتيح عربية/إنجليزية خفيفة "
                        + "بلا إنترنت، من Dev Mishari:\n"
                        + "https://github.com/devmishari2007/Keyboardy",
                        "مشاركة كيبوردي");
                return;
            case "bug":
                shareText("تقرير خطأ — كيبوردي v4.6\nالجهاز: \n"
                        + "المشكلة: \nخطوات إعادة المشكلة: ",
                        "تقرير الأخطاء");
                return;
            default:
                settingsPage = page;
                break;
        }
        refreshKeyboard();
    }

    private void openUrl(String url, String label) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "ما لقينا تطبيقًا يفتح " + label
                    + " على هاتفك الآن.", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareText(String text, String title) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(intent, title);
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(chooser);
        } catch (Exception e) {
            Toast.makeText(this, "المشاركة غير متوفرة على هذا الجهاز",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** No internet in this keyboard, so translation is an honest hand-off:
     *  the selected (or clipboard) text is shared to a translation app
     *  the user picks. Nothing is sent anywhere by us. */
    private void shareForTranslate() {
        InputConnection ic = getCurrentInputConnection();
        String text = null;
        if (ic != null) {
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0)
                text = selected.toString();
        }
        if (text == null) text = clipboardText();
        if (text == null || text.trim().length() == 0) {
            Toast.makeText(this, "حدّد نصًا أو انسخه أولًا، وبعدها شاركه "
                    + "لتطبيق ترجمة تختاره", Toast.LENGTH_LONG).show();
            return;
        }
        shareText(text, "مشاركة للترجمة");
    }

    // settings sub-pages: rows that adjust the real preference in place

    private LinearLayout settingsBody(Prefs.Theme theme, String title) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = stripButton("‹ الإعدادات", theme.accent, true);
        back.setOnClickListener(v -> {
            settingsPage = null;
            refreshKeyboard();
        });
        header.addView(back);
        header.addView(panelTitle(theme, title));
        emojiPanel.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(6), dp(3), dp(6), dp(8));
        scroll.addView(body);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return body;
    }

    private void settingRow(LinearLayout body, Prefs.Theme theme, String label,
                            String value, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(value == null ? label : label + "   •   " + value);
        b.setTextColor(theme.suggestText);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setBackground(tileBackground(theme, false));
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        if (click != null) b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.setMargins(0, dp(3), 0, dp(3));
        body.addView(b, lp);
    }

    private void toggleRow(LinearLayout body, Prefs.Theme theme, String label,
                           String key, boolean def) {
        boolean on = prefs.getBool(key, def);
        settingRow(body, theme, label, on ? "مفعّل ✓" : "متوقف", v -> {
            feedback();
            prefs.putBool(key, !prefs.getBool(key, def));
            refreshKeyboard();
        });
    }

    private void stepperRow(LinearLayout body, Prefs.Theme theme, String label,
                            String key, int def, int lo, int hi, int step,
                            String unit) {
        int value = Prefs.clamp(prefs.getInt(key, def), lo, hi);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(tileBackground(theme, false));
        TextView text = new TextView(this);
        text.setText(label + "   •   " + value + unit);
        text.setTextColor(theme.suggestText);
        text.setTextSize(15);
        text.setPadding(dp(12), 0, dp(6), 0);
        row.addView(text, new LinearLayout.LayoutParams(0, dp(52), 1f));
        Button minus = stripButton("−", theme.accent, true);
        minus.setTextSize(20);
        minus.setOnClickListener(v -> {
            feedback();
            prefs.putInt(key, Prefs.clamp(
                    prefs.getInt(key, def) - step, lo, hi));
            refreshKeyboard();
        });
        row.addView(minus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        Button plus = stripButton("+", theme.accent, true);
        plus.setTextSize(20);
        plus.setOnClickListener(v -> {
            feedback();
            prefs.putInt(key, Prefs.clamp(
                    prefs.getInt(key, def) + step, lo, hi));
            refreshKeyboard();
        });
        row.addView(plus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.setMargins(0, dp(3), 0, dp(3));
        body.addView(row, lp);
    }

    private void noteRow(LinearLayout body, Prefs.Theme theme, String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(theme.hint);
        t.setTextSize(13);
        t.setPadding(dp(6), dp(6), dp(6), dp(6));
        body.addView(t);
    }

    private void buildSettingsPage(Prefs.Theme theme, String page) {
        LinearLayout body;
        switch (page) {
            case "shape": {
                body = settingsBody(theme, "شكل لوحة المفاتيح");
                for (Prefs.Theme t : Prefs.THEMES) {
                    final String id = t.id;
                    settingRow(body, theme, t.name,
                            id.equals(prefs.theme()) ? "الحالي ✓" : null, v -> {
                                feedback();
                                prefs.putString(Prefs.THEME, id);
                                refreshKeyboard();
                            });
                }
                break;
            }
            case "font": {
                body = settingsBody(theme, "الخط");
                String[] names = {"الافتراضي", "كلاسيكي (Serif)",
                        "أحادي (Mono)", "عريض"};
                for (int i = 0; i < names.length; i++) {
                    final int idx = i;
                    settingRow(body, theme, names[i],
                            prefs.fontStyle() == idx ? "الحالي ✓" : null, v -> {
                                feedback();
                                prefs.putInt(Prefs.FONT_STYLE, idx);
                                refreshKeyboard();
                            });
                }
                break;
            }
            case "size": {
                body = settingsBody(theme, "حجم لوحة المفاتيح");
                for (int i = 0; i < Logic.SIZE_PRESETS.length; i++) {
                    final int preset = Logic.SIZE_PRESETS[i];
                    settingRow(body, theme,
                            Logic.SIZE_PRESET_NAMES[i] + "  •  " + preset + "dp",
                            prefs.rowHeightDp() == preset ? "الحالي ✓" : null,
                            v -> {
                                feedback();
                                prefs.putInt(Prefs.ROW_HEIGHT_DP, preset);
                                refreshKeyboard();
                            });
                }
                stepperRow(body, theme, "ضبط دقيق لارتفاع الصف",
                        Prefs.ROW_HEIGHT_DP, 52, 44, 64, 1, "dp");
                stepperRow(body, theme, "فجوات أفقية", Prefs.GAP_H,
                        4, 0, 10, 1, "dp");
                stepperRow(body, theme, "فجوات عمودية", Prefs.GAP_V,
                        4, 0, 12, 1, "dp");
                stepperRow(body, theme, "استدارة الزوايا", Prefs.CORNER,
                        8, 0, 24, 2, "dp");
                break;
            }
            case "fontsize": {
                body = settingsBody(theme, "حجم الخط");
                stepperRow(body, theme, "حجم حروف المفاتيح",
                        Prefs.FONT_SCALE, 100, 70, 140, 5, "%");
                stepperRow(body, theme, "حجم التلميحات الصغيرة",
                        Prefs.HINT_SCALE, 100, 60, 160, 10, "%");
                toggleRow(body, theme, "إظهار التلميحات",
                        Prefs.SHOW_HINTS, true);
                break;
            }
            case "sound": {
                body = settingsBody(theme, "صوت لوحة المفاتيح");
                settingRow(body, theme, "نوع الصوت",
                        Prefs.SOUND_NAMES[prefs.soundStyle()], v -> {
                            feedback();
                            prefs.putInt(Prefs.SOUND_STYLE,
                                    (prefs.soundStyle() + 1) % Prefs.SOUND_NAMES.length);
                            refreshKeyboard();
                        });
                stepperRow(body, theme, "مستوى الصوت", Prefs.SOUND_VOLUME,
                        60, 0, 100, 10, "%");
                toggleRow(body, theme, "الاهتزاز عند الضغط",
                        Prefs.VIBRATE, true);
                stepperRow(body, theme, "قوة الاهتزاز", Prefs.VIBRATE_MS,
                        18, 1, 120, 4, "ms");
                break;
            }
            case "light": {
                body = settingsBody(theme, "إضاءة لوحة المفاتيح");
                stepperRow(body, theme, "السطوع", Prefs.THEME_BRIGHTNESS,
                        0, -60, 60, 10, "%");
                noteRow(body, theme, "يفتّح أو يغمّق ألوان الثيم الحالي "
                        + "مباشرة داخل الكيبورد.");
                break;
            }
            case "langs": {
                body = settingsBody(theme, "اللغات ولوحة المفاتيح");
                settingRow(body, theme, "اللغة الحالية",
                        arabic ? "العربية" : "English", v -> {
                            feedback();
                            setLanguage(!arabic, true);
                            settingsPage = "langs";
                            mode = MODE_SETTINGS;
                            refreshKeyboard();
                        });
                for (int i = 0; i < Prefs.AR_LAYOUT_NAMES.length; i++) {
                    final int idx = i;
                    settingRow(body, theme, Prefs.AR_LAYOUT_NAMES[i],
                            prefs.arLayout() == idx ? "الحالي ✓" : null, v -> {
                                feedback();
                                prefs.putInt(Prefs.AR_LAYOUT, idx);
                                refreshKeyboard();
                            });
                }
                toggleRow(body, theme, "إنجليزي تلقائيًا في البريد والروابط",
                        Prefs.AUTO_EN_FIELDS, false);
                noteRow(body, theme, "اسحب المسافة يمينًا أو يسارًا لتبديل "
                        + "اللغة بسرعة.");
                break;
            }
            case "numrow": {
                body = settingsBody(theme, "صف الأرقام");
                toggleRow(body, theme, "صف أرقام فوق الحروف",
                        Prefs.NUMBER_ROW, false);
                settingRow(body, theme, "فتح لوحة الأرقام الكبيرة", null,
                        v -> { mode = MODE_NUMPAD; refreshKeyboard(); });
                noteRow(body, theme, "أو اضغط مفتاح 123 بالصف السفلي مباشرة.");
                break;
            }
            case "cursor": {
                body = settingsBody(theme, "أداة المؤشر");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                Button left = stripButton("‹ يسار", theme.suggestText, true);
                left.setBackground(tileBackground(theme, false));
                left.setOnClickListener(v -> { feedback(); cursorMove(true); });
                row.addView(left, new LinearLayout.LayoutParams(0, dp(56), 1f));
                Button right = stripButton("يمين ›", theme.suggestText, true);
                right.setBackground(tileBackground(theme, false));
                right.setOnClickListener(v -> { feedback(); cursorMove(false); });
                row.addView(right, new LinearLayout.LayoutParams(0, dp(56), 1f));
                body.addView(row);
                settingRow(body, theme, "وضع التحديد",
                        selectMode ? "مفعّل ✓" : "متوقف", v -> {
                            feedback();
                            selectMode = !selectMode;
                            refreshKeyboard();
                        });
                settingRow(body, theme, "تحديد الكل", null,
                        v -> contextAction(android.R.id.selectAll));
                settingRow(body, theme, "نسخ", null,
                        v -> contextAction(android.R.id.copy));
                settingRow(body, theme, "قص", null,
                        v -> contextAction(android.R.id.cut));
                settingRow(body, theme, "لصق", null, v -> pasteClipboard());
                toggleRow(body, theme, "أزرار الصوت تحرك المؤشر",
                        Prefs.VOLUME_KEYS_CURSOR, false);
                break;
            }
            case "toolbar": {
                body = settingsBody(theme, "تخصيص شريط الأدوات");
                settingRow(body, theme, "حجم شريط الاقتراحات",
                        Prefs.SUGGEST_SIZE_NAMES[prefs.suggestSize()], v -> {
                            feedback();
                            prefs.putInt(Prefs.SUGGEST_SIZE,
                                    (prefs.suggestSize() + 1) % 4);
                            refreshKeyboard();
                        });
                toggleRow(body, theme, "شريط التحرير فوق الكيبورد",
                        Prefs.EDIT_BAR_ON, false);
                toggleRow(body, theme, "زر الإيموجي بالشريط العلوي",
                        Prefs.TOP_EMOJI, true);
                toggleRow(body, theme, "زر الميكروفون بالشريط العلوي",
                        Prefs.TOP_MIC, true);
                toggleRow(body, theme, "صف العبارات السريعة",
                        Prefs.ROW_PHRASES, true);
                toggleRow(body, theme, "صف الإيموجي السريع",
                        Prefs.ROW_EMOJI_QUICK, false);
                toggleRow(body, theme, "صف الزخرفة", Prefs.ROW_DECOR, false);
                break;
            }
            case "correct": {
                body = settingsBody(theme, "التصحيح والاقتراحات");
                toggleRow(body, theme, "الاقتراحات", Prefs.SHOW_SUGGESTIONS, true);
                toggleRow(body, theme, "التصحيح التلقائي",
                        Prefs.AUTO_CORRECT, false);
                toggleRow(body, theme, "إصلاحات سريعة", Prefs.QUICK_FIXES, true);
                toggleRow(body, theme, "تعلّم كلماتي", Prefs.LEARN_WORDS, true);
                toggleRow(body, theme, "تنبؤ الكلمة التالية",
                        Prefs.BIGRAM_ON, true);
                toggleRow(body, theme, "مسافة تلقائية بعد علامات الترقيم",
                        Prefs.AUTO_SPACE, true);
                toggleRow(body, theme, "مسافتان = نقطة",
                        Prefs.DOUBLE_SPACE_PERIOD, true);
                toggleRow(body, theme, "حرف كبير تلقائيًا (إنجليزي)",
                        Prefs.AUTO_CAP, true);
                break;
            }
            case "caps": {
                body = settingsBody(theme, "الكتابة بحرف كبير");
                settingRow(body, theme, "تفعيل الحروف الكبيرة الآن",
                        !arabic && shiftState == 2 ? "مفعّل ✓" : "متوقف", v -> {
                            feedback();
                            arabic = false;
                            prefs.putString(Prefs.LANGUAGE, "en");
                            shiftState = shiftState == 2 ? 0 : 2;
                            mode = MODE_LETTERS;
                            refreshKeyboard();
                        });
                toggleRow(body, theme, "حرف كبير في بداية الجملة",
                        Prefs.AUTO_CAP, true);
                break;
            }
            case "swipe": {
                body = settingsBody(theme, "الكتابة بالتمرير");
                toggleRow(body, theme, "الانزلاق بين الحروف يبدّل الحرف",
                        Prefs.SLIDE_REPLACE, true);
                stepperRow(body, theme, "حساسية إيماءات السحب",
                        Prefs.GESTURE_SENSITIVITY, 100, 50, 200, 25, "%");
                noteRow(body, theme, "بصدق: الانزلاق هنا يبدّل الحرف أثناء "
                        + "التمرير، وسحب المسافة يبدّل اللغة. كتابة كلمة "
                        + "كاملة بسحبة واحدة (glide) ليست موجودة بعد.");
                break;
            }
            case "onehand": {
                body = settingsBody(theme, "طريقة اليد الواحدة");
                for (int i = 0; i < Prefs.BOARD_MODE_NAMES.length; i++) {
                    final int idx = i;
                    settingRow(body, theme, Prefs.BOARD_MODE_NAMES[i],
                            prefs.boardMode() == idx ? "الحالي ✓" : null, v -> {
                                feedback();
                                prefs.putInt(Prefs.BOARD_MODE, idx);
                                refreshKeyboard();
                            });
                }
                stepperRow(body, theme, "عرض اللوحة", Prefs.BOARD_WIDTH_PCT,
                        82, 65, 100, 3, "%");
                noteRow(body, theme, "مطفأة افتراضيًا، ولا تتحرك اللوحة إلا "
                        + "باختيارك من هنا.");
                break;
            }
            case "faq": {
                body = settingsBody(theme, "الأسئلة الشائعة");
                noteRow(body, theme, "• تبديل اللغة: اسحب المسافة يمينًا "
                        + "أو يسارًا، أو زر الكرة الأرضية.");
                noteRow(body, theme, "• لوحة الأرقام الكبيرة: اضغط مفتاح "
                        + "123 بالصف السفلي مباشرة، والرموز من @؟!.");
                noteRow(body, theme, "• شريط التحرير: بلاطته في الإعدادات "
                        + "تظهره فوق الكيبورد وتخفيه، وزر الحافظة فيه يفتح "
                        + "الحافظة ولا يلصق — اللصق بزر اللصق وحده.");
                noteRow(body, theme, "• الحافظة محلية على جهازك فقط، "
                        + "وتتوقف في حقول كلمة المرور، والقفل يوقف حفظها.");
                noteRow(body, theme, "• التلميحات تكمّل الجملة: اكتب "
                        + "«السلام» فيظهر «عليكم ورحمة الله وبركاته» "
                        + "بضغطة واحدة، وتتعلم من كتابتك على جهازك فقط.");
                noteRow(body, theme, "• أيقونات شريط التحرير مميزة: "
                        + "النسخ مربعان، واللصق مربعان عليهما +، "
                        + "والحافظة لوح بقائمة يفتح اللوحة ولا يلصق.");
                noteRow(body, theme, "• الإيموجي مصنفة مع الأخيرة "
                        + "وبحث بكلمات عربية (حب/ضحك/نار)، وكلها داخل "
                        + "الجهاز — لا GIF أونلاين بلا إنترنت.");
                noteRow(body, theme, "• لا إنترنت في الكيبورد: الترجمة "
                        + "مشاركة نص لتطبيق تختاره، وGIF أونلاين غير موجود.");
                noteRow(body, theme, "• الزخرفة: من تبويب «جمل مزخرفة» "
                        + "بالحافظة، أو زخرف آخر كلمة من الأدوات.");
                break;
            }
            default: {
                settingsPage = null;
                buildSettingsPanel(theme);
                break;
            }
        }
    }

    // ---------- clipboard with tabs ----------

    private List<String> usedSentences() {
        List<String> out = new java.util.ArrayList<>(prefs.quickPhrases());
        for (List<String> list : prefs.phrases().values())
            for (String s : list) if (!out.contains(s)) out.add(s);
        return out;
    }

    private List<String> decoratedSentences() {
        List<String> out = new java.util.ArrayList<>();
        for (List<String> list : prefs.phrases().values())
            for (String s : list) if (!out.contains(s)) out.add(s);
        for (String s : prefs.decorRow()) if (!out.contains(s)) out.add(s);
        return out;
    }

    private void buildClipboardPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        addPanelEditBar(theme);

        String[] tabs = {"الحافظة", "الجمل المستخدمة", "جمل مزخرفة 🔥",
                "المفضلة"};
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            Button tab = stripButton(tabs[i],
                    i == clipTab ? theme.accent : theme.suggestText,
                    i == clipTab);
            tab.setTextSize(14);
            tab.setOnClickListener(v -> {
                feedback();
                clipTab = idx;
                clipMenuItem = null;
                refreshKeyboard();
            });
            tabRow.addView(tab, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        emojiPanel.addView(tabRow);

        List<String> pinned = prefs.clipPinned();
        List<String> items = Logic.clipTabItems(clipTab, clipHistory(), pinned,
                usedSentences(), decoratedSentences());
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(3), dp(3), dp(3), dp(6));
        if (passwordField) {
            noteRow(body, theme, "الحافظة متوقفة في حقول كلمة المرور.");
        } else if (clipTab == 0 && !prefs.clipHistoryOn()) {
            noteRow(body, theme, "سجل الحافظة متوقف من الإعدادات.");
        } else if (items.isEmpty()) {
            noteRow(body, theme, clipTab == 3
                    ? "لا مفضلة بعد — ثبّت عنصرًا بدبوسه."
                    : "لا عناصر بعد — انسخ شيئًا أثناء الكتابة.");
        }
        for (String item : items) {
            final String value = item;
            boolean isPinned = pinned.contains(value);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            // v4.2: a pinned row is visibly different at a glance —
            // warmer fill and a clear gold frame, not just the pin
            if (isPinned) {
                GradientDrawable pinnedBg = new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{Color.parseColor("#3A2C14"),
                                Color.parseColor("#241B0D")});
                pinnedBg.setCornerRadius(dp(12));
                pinnedBg.setStroke(dp(2), theme.accent);
                row.setBackground(pinnedBg);
            } else {
                row.setBackground(tileBackground(theme, false));
            }
            ImageButton more = new ImageButton(this);
            more.setImageDrawable(icons.sized(R.drawable.ic_ms_more_vert,
                    theme.hint, dp(24)));
            more.setContentDescription("خيارات العنصر");
            more.setBackgroundColor(Color.TRANSPARENT);
            more.setOnClickListener(v -> {
                feedback();
                clipMenuItem = value.equals(clipMenuItem) ? null : value;
                refreshKeyboard();
            });
            row.addView(more, new LinearLayout.LayoutParams(dp(44), dp(52)));
            ImageButton pin = new ImageButton(this);
            // v4.2: pinned = filled dark-gold pin, unpinned = hollow
            // faded outline, so the state reads instantly
            pin.setImageDrawable(icons.sized(
                    isPinned ? R.drawable.ic_ms_push_pin_filled
                            : R.drawable.ic_ms_push_pin,
                    isPinned ? theme.accent : theme.hint, dp(24)));
            pin.setAlpha(isPinned ? 1f : 0.55f);
            pin.setContentDescription(isPinned ? "مثبت — إلغاء التثبيت" : "تثبيت");
            pin.setBackgroundColor(Color.TRANSPARENT);
            pin.setOnClickListener(v -> {
                feedback();
                prefs.saveClipPinned(Logic.togglePin(prefs.clipPinned(), value));
                refreshKeyboard();
            });
            row.addView(pin, new LinearLayout.LayoutParams(dp(44), dp(52)));
            TextView text = new TextView(this);
            text.setText(value);
            text.setTextColor(theme.suggestText);
            text.setTextSize(15);
            text.setSingleLine(true);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            text.setGravity(Gravity.CENTER_VERTICAL);
            text.setPadding(dp(6), 0, dp(6), 0);
            text.setOnClickListener(v -> {
                feedback();
                commitRaw(value);
                mode = MODE_LETTERS;
                refreshKeyboard();
            });
            row.addView(text, new LinearLayout.LayoutParams(0, dp(52), 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            body.addView(row, lp);
            if (value.equals(clipMenuItem)) {
                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                Button paste = stripButton("لصق", theme.accent, true);
                paste.setOnClickListener(v -> {
                    feedback();
                    commitRaw(value);
                    clipMenuItem = null;
                    mode = MODE_LETTERS;
                    refreshKeyboard();
                });
                actions.addView(paste,
                        new LinearLayout.LayoutParams(0, dp(44), 1f));
                Button edit = stripButton("تعديل", theme.suggestText, false);
                edit.setOnClickListener(v -> editClipItem(value));
                actions.addView(edit,
                        new LinearLayout.LayoutParams(0, dp(44), 1f));
                Button delete = stripButton("حذف", theme.suggestText, false);
                delete.setOnClickListener(v -> {
                    feedback();
                    deleteClipItem(value);
                });
                actions.addView(delete,
                        new LinearLayout.LayoutParams(0, dp(44), 1f));
                body.addView(actions);
            }
        }
        scroll.addView(body);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // bottom bar: delete all / settings / lock / add / back to keys
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bottom.setBackground(darkTileBg(theme));
        Object[][] buttons = {
            {R.drawable.ic_ms_delete, "حذف الكل"},
            {R.drawable.ic_ms_settings, "الإعدادات"},
            {prefs.clipLock() ? R.drawable.ic_ms_lock
                    : R.drawable.ic_ms_lock_open,
                    prefs.clipLock() ? "الحفظ مقفل" : "قفل الحفظ"},
            {R.drawable.ic_ms_add, "إضافة جملة"},
            {R.drawable.ic_ms_keyboard, "رجوع للكيبورد"},
        };
        for (int i = 0; i < buttons.length; i++) {
            final int idx = i;
            ImageButton b = new ImageButton(this);
            b.setImageDrawable(icons.sized((Integer) buttons[i][0],
                    idx == 2 && prefs.clipLock() ? theme.accent
                            : theme.suggestText, dp(24)));
            b.setContentDescription((String) buttons[i][1]);
            b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setOnClickListener(v -> {
                feedback();
                switch (idx) {
                    case 0: confirmClearClip(); break;
                    case 1:
                        settingsPage = null;
                        mode = MODE_SETTINGS;
                        refreshKeyboard();
                        break;
                    case 2:
                        prefs.putBool(Prefs.CLIP_LOCK, !prefs.clipLock());
                        Toast.makeText(this, prefs.clipLock()
                                ? "قفل الحافظة: توقف حفظ النسخ الجديد"
                                : "فتح الحافظة: رجع حفظ النسخ",
                                Toast.LENGTH_SHORT).show();
                        refreshKeyboard();
                        break;
                    case 3: addClipSentence(); break;
                    default:
                        mode = MODE_LETTERS;
                        refreshKeyboard();
                        break;
                }
            });
            bottom.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1f));
        }
        emojiPanel.addView(bottom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
    }

    private void deleteClipItem(String value) {
        List<String> history = new java.util.ArrayList<>(clipHistory());
        history.remove(value);
        clipCache = history;
        prefs.saveClipHistory(history);
        List<String> pinned = new java.util.ArrayList<>(prefs.clipPinned());
        if (pinned.remove(value)) prefs.saveClipPinned(pinned);
        List<String> quick = new java.util.ArrayList<>(prefs.quickPhrases());
        if (quick.remove(value)) prefs.saveQuickPhrases(quick);
        clipMenuItem = null;
        refreshKeyboard();
    }

    private AlertDialog.Builder imeDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        return builder;
    }

    private void showImeDialog(AlertDialog dialog) {
        try {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(
                        android.view.WindowManager.LayoutParams
                                .TYPE_APPLICATION_ATTACHED_DIALOG);
                android.os.IBinder token = null;
                if (getWindow() != null && getWindow().getWindow() != null)
                    token = getWindow().getWindow().getAttributes().token;
                if (token != null)
                    dialog.getWindow().getAttributes().token = token;
            }
            dialog.show();
        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح النافذة هنا",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmClearClip() {
        AlertDialog dialog = imeDialog()
                .setTitle("حذف كل الحافظة؟")
                .setMessage("تُحذف العناصر غير المثبتة، والمثبتة "
                        + "(المفضلة) تبقى.")
                .setPositiveButton("حذف", (d, w) -> {
                    List<String> kept = Logic.clearUnpinned(
                            clipHistory(), prefs.clipPinned());
                    clipCache = kept;
                    prefs.saveClipHistory(kept);
                    clipMenuItem = null;
                    refreshKeyboard();
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showImeDialog(dialog);
    }

    private void addClipSentence() {
        EditText input = new EditText(this);
        input.setHint("اكتب الجملة");
        AlertDialog dialog = imeDialog()
                .setTitle("إضافة جملة")
                .setView(input)
                .setPositiveButton("حفظ", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (text.length() == 0) return;
                    List<String> quick = new java.util.ArrayList<>(
                            prefs.quickPhrases());
                    if (!quick.contains(text)) {
                        quick.add(0, text);
                        prefs.saveQuickPhrases(quick);
                    }
                    clipTab = 1;
                    refreshKeyboard();
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showImeDialog(dialog);
    }

    private void editClipItem(String value) {
        EditText input = new EditText(this);
        input.setText(value);
        input.setSelection(value.length());
        AlertDialog dialog = imeDialog()
                .setTitle("تعديل العنصر")
                .setView(input)
                .setPositiveButton("حفظ", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (text.length() == 0 || text.equals(value)) return;
                    List<String> history = new java.util.ArrayList<>();
                    for (String s : clipHistory())
                        history.add(s.equals(value) ? text : s);
                    clipCache = history;
                    prefs.saveClipHistory(history);
                    List<String> pinned = new java.util.ArrayList<>();
                    for (String s : prefs.clipPinned())
                        pinned.add(s.equals(value) ? text : s);
                    prefs.saveClipPinned(pinned);
                    List<String> quick = new java.util.ArrayList<>();
                    for (String s : prefs.quickPhrases())
                        quick.add(s.equals(value) ? text : s);
                    prefs.saveQuickPhrases(quick);
                    clipMenuItem = null;
                    refreshKeyboard();
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showImeDialog(dialog);
    }

    // ---------- calculator (inside the keyboard) ----------

    private void buildCalcPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        addPanelEditBar(theme);
        TextView display = new TextView(this);
        display.setText(calcExpr.length() == 0 ? "0" : calcExpr);
        display.setTextSize(30);
        display.setTypeface(Typeface.DEFAULT_BOLD);
        display.setTextColor(theme.suggestText);
        display.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        display.setSingleLine(true);
        display.setEllipsize(android.text.TextUtils.TruncateAt.START);
        display.setPadding(dp(12), dp(2), dp(12), 0);
        emojiPanel.addView(display, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));
        TextView result = new TextView(this);
        result.setText(calcResult);
        result.setTextSize(19);
        result.setTextColor(theme.accent);
        result.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        result.setPadding(dp(12), 0, dp(12), dp(2));
        emojiPanel.addView(result, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(30)));

        String[][] rows = {
            {"C", "⌫", "%", "÷"},
            {"7", "8", "9", "×"},
            {"4", "5", "6", "-"},
            {"1", "2", "3", "+"},
            {"0", ".", "=", "إدراج"},
        };
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(3), dp(3), dp(3), dp(6));
        for (String[] rowKeys : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (String key : rowKeys) {
                final String k = key;
                boolean gold = "÷×-+=إدراج".contains(k) || "C".equals(k);
                Button b = new Button(this);
                b.setText(k);
                b.setTextSize(21);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                b.setAllCaps(false);
                b.setTextColor(gold ? Color.parseColor("#191204")
                        : theme.suggestText);
                b.setBackground(gold ? goldTileBg(theme) : darkTileBg(theme));
                b.setOnClickListener(v -> { feedback(); onCalcKey(k); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(42), 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(b, lp);
            }
            grid.addView(row);
        }
        emojiPanel.addView(grid, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void onCalcKey(String key) {
        if ("C".equals(key)) {
            calcExpr = "";
            calcResult = "";
        } else if ("⌫".equals(key)) {
            if (calcExpr.length() > 0)
                calcExpr = calcExpr.substring(0, calcExpr.length() - 1);
            updateCalcResult();
        } else if ("=".equals(key)) {
            double v = Logic.calculate(calcExpr);
            calcResult = Double.isNaN(v) ? "خطأ في العملية"
                    : "= " + Logic.formatCalcResult(v);
        } else if ("إدراج".equals(key)) {
            double v = Logic.calculate(calcExpr);
            if (Double.isNaN(v)) {
                Toast.makeText(this, "اكتب عملية صحيحة أولًا",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            commitRaw(Logic.formatCalcResult(v));
            mode = MODE_LETTERS;
        } else {
            calcExpr += key;
            updateCalcResult();
        }
        refreshKeyboard();
    }

    private void updateCalcResult() {
        double v = Logic.calculate(calcExpr);
        calcResult = Double.isNaN(v) || calcExpr.length() == 0 ? ""
                : "= " + Logic.formatCalcResult(v);
    }

    // ---------- big number pad (like the reference) ----------

    private final android.os.Handler numpadHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable numpadRepeat;

    private void buildNumpadPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);
        final FrameLayout wrap = new FrameLayout(this);
        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.HORIZONTAL);
        main.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        main.setPadding(dp(3), dp(3), dp(3), dp(3));

        // scrollable symbol column on the side
        ScrollView sideScroll = new ScrollView(this);
        sideScroll.setVerticalScrollBarEnabled(false);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        String[] symbols = {".", ",", "+", "×", "/", ")", "(", "%", "٪",
                "-", "$", ":", ";", "!", "؟", "*", "#", "@", "="};
        for (String sym : symbols) {
            final String s = sym;
            Button b = new Button(this);
            b.setText(s);
            b.setTextSize(18);
            b.setTextColor(theme.suggestText);
            b.setAllCaps(false);
            b.setBackground(darkTileBg(theme));
            b.setOnClickListener(v -> { feedback(); commitRaw(s); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(54), dp(48));
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            side.addView(b, lp);
        }
        Button letters = new Button(this);
        letters.setText(arabic ? "ابج" : "ABC");
        letters.setTextSize(15);
        letters.setTypeface(Typeface.DEFAULT_BOLD);
        letters.setTextColor(Color.parseColor("#191204"));
        letters.setAllCaps(false);
        letters.setBackground(goldTileBg(theme));
        letters.setOnClickListener(v -> {
            feedback();
            mode = MODE_LETTERS;
            refreshKeyboard();
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                dp(54), dp(48));
        llp.setMargins(dp(3), dp(3), dp(3), dp(3));
        side.addView(letters, llp);
        sideScroll.addView(side);
        main.addView(sideScroll, new LinearLayout.LayoutParams(
                dp(60), LinearLayout.LayoutParams.MATCH_PARENT));

        // big digits
        boolean arabicDigits = prefs.numpadArabic();
        LinearLayout digits = new LinearLayout(this);
        digits.setOrientation(LinearLayout.VERTICAL);
        String[][] digitRows = {
            {"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"},
            {"", "0", ""},
        };
        for (String[] rowKeys : digitRows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (String key : rowKeys) {
                if (key.length() == 0) {
                    // bottom-left: back to letters; bottom-right: symbols
                    boolean leftCell = row.getChildCount() == 0;
                    Button b = new Button(this);
                    b.setText(leftCell ? (arabic ? "ابج" : "ABC") : ".");
                    b.setTextSize(16);
                    b.setTypeface(Typeface.DEFAULT_BOLD);
                    b.setAllCaps(false);
                    b.setTextColor(Color.parseColor("#191204"));
                    b.setBackground(goldTileBg(theme));
                    b.setOnClickListener(v -> {
                        feedback();
                        if (leftCell) { mode = MODE_LETTERS; refreshKeyboard(); } else commitRaw(".");
                        refreshKeyboard();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, dp(54), 1f);
                    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                    row.addView(b, lp);
                    continue;
                }
                final String digit = arabicDigits
                        ? Logic.toArabicDigits(key) : key;
                Button b = new Button(this);
                b.setText(digit);
                b.setTextSize(26);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                b.setAllCaps(false);
                b.setTextColor(theme.suggestText);
                b.setBackground(darkTileBg(theme));
                b.setOnClickListener(v -> { feedback(); commitRaw(digit); });
                b.setOnTouchListener((v, event) -> {
                    if (event.getAction() == MotionEvent.ACTION_DOWN)
                        showNumpadBubble(wrap, theme, digit, v);
                    else if (event.getAction() == MotionEvent.ACTION_UP
                            || event.getAction() == MotionEvent.ACTION_CANCEL)
                        hideNumpadBubble(wrap);
                    return false;
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(54), 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(b, lp);
            }
            digits.addView(row);
        }
        main.addView(digits, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        // gold action column: delete / digit-script toggle / space /
        // symbols / editor action (search, send, enter…)
        LinearLayout gold = new LinearLayout(this);
        gold.setOrientation(LinearLayout.VERTICAL);
        ImageButton delete = new ImageButton(this);
        delete.setImageDrawable(icons.sized(R.drawable.ic_ms_backspace,
                Color.parseColor("#191204"), dp(24)));
        delete.setContentDescription("حذف");
        delete.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        delete.setBackground(goldTileBg(theme));
        delete.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                feedback();
                deleteBefore();
                afterEdit();
                numpadRepeat = new Runnable() {
                    @Override public void run() {
                        deleteBefore();
                        afterEdit();
                        numpadHandler.postDelayed(this, 70);
                    }
                };
                numpadHandler.postDelayed(numpadRepeat, 380);
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP
                    || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (numpadRepeat != null)
                    numpadHandler.removeCallbacks(numpadRepeat);
                numpadRepeat = null;
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                dp(74), 0, 1f);
        dlp.setMargins(dp(3), dp(3), dp(3), dp(3));
        gold.addView(delete, dlp);

        Button toggle = new Button(this);
        toggle.setText(arabicDigits ? "1234" : "١٢٣٤");
        toggle.setTextSize(17);
        toggle.setTypeface(Typeface.DEFAULT_BOLD);
        toggle.setAllCaps(false);
        toggle.setTextColor(Color.parseColor("#191204"));
        toggle.setBackground(goldTileBg(theme));
        toggle.setOnClickListener(v -> {
            feedback();
            prefs.putBool(Prefs.NUMPAD_ARABIC, !prefs.numpadArabic());
            refreshKeyboard();
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                dp(74), 0, 1f);
        tlp.setMargins(dp(3), dp(3), dp(3), dp(3));
        gold.addView(toggle, tlp);

        Button space = new Button(this);
        space.setText("␣");
        space.setTextSize(20);
        space.setAllCaps(false);
        space.setTextColor(Color.parseColor("#191204"));
        space.setBackground(goldTileBg(theme));
        space.setOnClickListener(v -> { feedback(); commitRaw(" "); });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                dp(74), 0, 1f);
        slp.setMargins(dp(3), dp(3), dp(3), dp(3));
        gold.addView(space, slp);

        Button sym = new Button(this);
        sym.setText("@؟!");
        sym.setTextSize(16);
        sym.setTypeface(Typeface.DEFAULT_BOLD);
        sym.setAllCaps(false);
        sym.setTextColor(Color.parseColor("#191204"));
        sym.setBackground(goldTileBg(theme));
        sym.setOnClickListener(v -> {
            feedback();
            mode = MODE_SYMBOLS;
            refreshKeyboard();
        });
        LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                dp(74), 0, 1f);
        ylp.setMargins(dp(3), dp(3), dp(3), dp(3));
        gold.addView(sym, ylp);

        // editor action: search icon in search fields, else enter/send
        if (enterAction == EditorInfo.IME_ACTION_SEARCH) {
            ImageButton action = new ImageButton(this);
            action.setImageDrawable(icons.sized(R.drawable.ic_ms_search,
                    Color.parseColor("#191204"), dp(24)));
            action.setContentDescription("بحث");
            action.setScaleType(android.widget.ImageView.ScaleType.CENTER);
            action.setBackground(goldTileBg(theme));
            action.setOnClickListener(v -> { feedback(); handleEnter(); });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    dp(74), 0, 1f);
            alp.setMargins(dp(3), dp(3), dp(3), dp(3));
            gold.addView(action, alp);
        } else {
            Button action = new Button(this);
            action.setText("↵".equals(enterLabel) ? "إدخال" : enterLabel);
            action.setTextSize(16);
            action.setTypeface(Typeface.DEFAULT_BOLD);
            action.setAllCaps(false);
            action.setTextColor(Color.parseColor("#191204"));
            action.setBackground(goldTileBg(theme));
            action.setOnClickListener(v -> { feedback(); handleEnter(); });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    dp(74), 0, 1f);
            alp.setMargins(dp(3), dp(3), dp(3), dp(3));
            gold.addView(action, alp);
        }
        main.addView(gold, new LinearLayout.LayoutParams(
                dp(80), LinearLayout.LayoutParams.MATCH_PARENT));

        wrap.addView(main, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        emojiPanel.addView(wrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));
    }

    private TextView numpadBubble;

    private void showNumpadBubble(FrameLayout wrap, Prefs.Theme theme,
                                  String digit, View anchor) {
        hideNumpadBubble(wrap);
        numpadBubble = new TextView(this);
        numpadBubble.setText(digit);
        numpadBubble.setTextSize(30);
        numpadBubble.setTypeface(Typeface.DEFAULT_BOLD);
        numpadBubble.setTextColor(theme.text);
        numpadBubble.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#171410"));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(2), theme.accent);
        numpadBubble.setBackground(bg);
        int[] loc = new int[2];
        int[] wrapLoc = new int[2];
        anchor.getLocationOnScreen(loc);
        wrap.getLocationOnScreen(wrapLoc);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(62), dp(62));
        lp.leftMargin = Math.max(dp(2), Math.min(
                loc[0] - wrapLoc[0] + anchor.getWidth() / 2 - dp(31),
                wrap.getWidth() - dp(64)));
        lp.topMargin = Math.max(dp(2),
                loc[1] - wrapLoc[1] - dp(68));
        wrap.addView(numpadBubble, lp);
    }

    private void hideNumpadBubble(FrameLayout wrap) {
        if (numpadBubble != null && numpadBubble.getParent() == wrap)
            wrap.removeView(numpadBubble);
        numpadBubble = null;
    }

}
