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
        implements KeyboardView.Listener, ToolbarView.Listener {

    private static final int MODE_LETTERS = 0;
    private static final int MODE_SYMBOLS = 1;
    private static final int MODE_SYMBOLS2 = 2;
    private static final int MODE_EMOJI = 3;
    private static final int MODE_NUMERIC = 4;
    private static final int MODE_PHRASES = 5;

    private Prefs prefs;
    private Sounds sounds;
    private LinearLayout root;
    private ToolbarView editToolbar;
    private ToolbarView toolsToolbar;
    private LinearLayout stripRow;
    private HorizontalScrollView stripScroll;
    private KeyboardView keyboardView;
    private LinearLayout emojiPanel;
    private FrameLayout boardWrap;
    private ImageButton expandButton;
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
    private int emojiCategory = 0;
    private int phrasesCategory = 0;
    private boolean refreshingStrip = false;
    private boolean stripScheduled = false;
    private boolean windowShown = false;
    private boolean spaceDragActive = false;
    private boolean pendingShiftOff = false;
    private String prevWord = "";
    private List<String> currentSuggestions = new java.util.ArrayList<>();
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

    private final android.os.Handler stripHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable stripRunnable = new Runnable() {
        @Override public void run() { stripScheduled = false; refreshStrip(); }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
                    if (key == null) return;
                    // data we write while typing must not rebuild the keyboard
                    if (Prefs.DATA_LEARNED.equals(key)) { learnedCache = null; return; }
                    if (Prefs.DATA_BIGRAM.equals(key)) { bigramCache = null; return; }
                    if (Prefs.DATA_CLIP.equals(key)) { clipCache = null; return; }
                    if (Prefs.LANGUAGE.equals(key)
                            || Prefs.EXTRA_ROW_ACTIVE.equals(key)) return;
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
                    if (!windowShown || passwordField || !prefs.clipHistoryOn()) return;
                    String text = clipboardText();
                    if (text == null || text.trim().length() == 0) return;
                    List<String> updated = Logic.clipHistoryAdd(
                            clipHistory(), text, 20);
                    clipCache = updated;
                    prefs.saveClipHistory(updated);
                    updateToolbarState();
                    if (clipboardOpen) scheduleStrip();
                }
            };

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        icons = new MsIcons(this);
        sounds = new Sounds(this);
        arabic = !"en".equals(prefs.language());
        prefs.raw().registerOnSharedPreferenceChangeListener(prefListener);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.addPrimaryClipChangedListener(clipListener);
        VoiceActivity.serviceRef = new java.lang.ref.WeakReference<>(this);
    }

    @Override public void onDestroy() {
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

        editToolbar = new ToolbarView(this, true);
        editToolbar.setListener(this);
        root.addView(editToolbar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        toolsToolbar = new ToolbarView(this, false);
        toolsToolbar.setListener(this);
        root.addView(toolsToolbar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        stripScroll = new HorizontalScrollView(this);
        stripScroll.setHorizontalScrollBarEnabled(false);
        stripRow = new LinearLayout(this);
        stripRow.setOrientation(LinearLayout.HORIZONTAL);
        stripRow.setGravity(Gravity.CENTER_VERTICAL);
        stripScroll.addView(stripRow);
        root.addView(stripScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        boardWrap = new FrameLayout(this);
        keyboardView = new KeyboardView(this);
        keyboardView.setListener(this);
        boardWrap.addView(keyboardView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        expandButton = new ImageButton(this);
        expandButton.setContentDescription("العرض الكامل");
        expandButton.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        expandButton.setBackgroundColor(Color.TRANSPARENT);
        expandButton.setVisibility(View.GONE);
        expandButton.setOnClickListener(v -> {
            prefs.putInt(Prefs.BOARD_MODE, 0);
            refreshKeyboard();
        });
        boardWrap.addView(expandButton, new FrameLayout.LayoutParams(dp(44), dp(44)));
        root.addView(boardWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        emojiPanel = new LinearLayout(this);
        emojiPanel.setOrientation(LinearLayout.VERTICAL);
        emojiPanel.setVisibility(View.GONE);
        root.addView(emojiPanel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(264)));

        refreshKeyboard();
        return root;
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        windowShown = true;
    }

    @Override public void onWindowHidden() {
        windowShown = false;
        super.onWindowHidden();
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
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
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

    private void learnWordCached(String word) {
        if (word == null || word.length() < 2 || word.length() > 30) return;
        Map<String, Integer> map = learned();
        Integer n = map.get(word);
        map.put(word, n == null ? 1 : n + 1);
        prefs.putString(Prefs.DATA_LEARNED, Logic.formatLearned(map, 600));
    }

    private void learnPairCached(String prev, String next) {
        if (!prefs.bigramOn() || prev == null || prev.length() == 0) return;
        Map<String, Integer> map = bigrams();
        Logic.learnBigram(map, prev, next);
        prefs.saveBigrams(map);
    }

    private void refreshKeyboard() {
        if (root == null || keyboardView == null) return;
        Prefs.Theme theme = prefs.effectiveTheme();
        root.setBackgroundColor(theme.bg);
        stripScroll.setBackgroundColor(theme.suggestBg);
        if (editToolbar != null) editToolbar.configure(theme);
        if (toolsToolbar != null) toolsToolbar.configure(theme);

        String spaceLabel = prefs.spaceLabel();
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
        // long-press on '.' offers the editable common domains
        List<String> domains = prefs.domains();
        if (!domains.isEmpty()) {
            for (Layouts.Row row : layout.rows)
                for (Layouts.Key k : row.keys)
                    if (k.action == Layouts.A_DOT)
                        k.alternates = domains.toArray(new String[0]);
        }
        keyboardView.configure(layout, theme, prefs, loadBgBitmap());
        boolean panel = mode == MODE_EMOJI || mode == MODE_PHRASES;
        boardWrap.setVisibility(panel ? View.GONE : View.VISIBLE);
        emojiPanel.setVisibility(panel ? View.VISIBLE : View.GONE);
        // one-hand expand button on the empty side
        boolean oneHand = prefs.boardMode() != 0
                && getResources().getConfiguration().orientation
                        != android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        expandButton.setVisibility(oneHand && !panel ? View.VISIBLE : View.GONE);
        if (oneHand) {
            expandButton.setImageDrawable(icons.sized(
                    R.drawable.ic_ms_open_in_full, theme.suggestText, dp(22)));
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)
                    expandButton.getLayoutParams();
            lp.gravity = prefs.boardMode() == 1
                    ? (Gravity.TOP | Gravity.LEFT) : (Gravity.TOP | Gravity.RIGHT);
            expandButton.setLayoutParams(lp);
        }
        // suggestion strip size (small / medium / large / hidden);
        // the clipboard history strip shows even when suggestions hide
        int stripDp = prefs.suggestStripDp();
        stripScroll.setVisibility(stripDp == 0 && !clipboardOpen
                ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams stripLp = (LinearLayout.LayoutParams)
                stripScroll.getLayoutParams();
        stripLp.height = dp(stripDp == 0 ? 44 : stripDp);
        stripScroll.setLayoutParams(stripLp);
        LinearLayout.LayoutParams panelLp = (LinearLayout.LayoutParams)
                emojiPanel.getLayoutParams();
        panelLp.height = dp(getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 170 : 224);
        emojiPanel.setLayoutParams(panelLp);
        if (mode == MODE_EMOJI) buildEmojiPanel(theme);
        if (mode == MODE_PHRASES) buildPhrasesPanel(theme);
        updateToolbarState();
        refreshStrip();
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

    private int extraRowIconRes() {
        switch (prefs.extraRowActive()) {
            case 0: return R.drawable.ic_ms_format_quote;
            case 1: return R.drawable.ic_ms_sentiment_satisfied;
            case 2: return R.drawable.ic_ms_auto_awesome;
            default: return R.drawable.ic_ms_menu;
        }
    }

    // ---------- v3.0 toolbars ----------

    @Override public void onToolbarFeedback() { feedback(); }

    private boolean hasSelection() {
        if (selStart >= 0 && selEnd >= 0 && selStart != selEnd) return true;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        CharSequence selected = ic.getSelectedText(0);
        return selected != null && selected.length() > 0;
    }

    private void updateToolbarState() {
        if (editToolbar == null || toolsToolbar == null) return;
        boolean selection = hasSelection();
        String clip = clipboardText();
        boolean hasClip = clip != null && clip.length() > 0;
        editToolbar.setState(ToolbarView.ID_COPY, false, selection);
        editToolbar.setState(ToolbarView.ID_CUT, false, selection);
        editToolbar.setState(ToolbarView.ID_PASTE, false, hasClip);
        editToolbar.setState(ToolbarView.ID_CLIP_HISTORY, clipboardOpen, true);
        editToolbar.setState(ToolbarView.ID_SELECT_MODE, selectMode, true);
        toolsToolbar.setState(ToolbarView.ID_FACES,
                mode == MODE_EMOJI && emojiCategory == 0, true);
        toolsToolbar.setState(ToolbarView.ID_EMOJI,
                mode == MODE_EMOJI && emojiCategory != 0, true);
        toolsToolbar.setState(ToolbarView.ID_DIACRITICS,
                arabic && diacritics && mode == MODE_LETTERS, true);
        toolsToolbar.setState(ToolbarView.ID_CLIPBOARD, clipboardOpen, true);
        toolsToolbar.setState(ToolbarView.ID_LANG_EN, !arabic, true);
        toolsToolbar.setState(ToolbarView.ID_LANG_AR, arabic, true);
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
        updateToolbarState();
    }

    private void contextAction(int actionId) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(actionId);
        scheduleStrip();
        updateToolbarState();
    }

    @Override public void onToolbarItem(int id, boolean longPress) {
        switch (id) {
            case ToolbarView.ID_HIDE:
                requestHideSelf(0);
                break;
            case ToolbarView.ID_SELECT_ALL:
                contextAction(android.R.id.selectAll);
                break;
            case ToolbarView.ID_COPY:
                contextAction(android.R.id.copy);
                break;
            case ToolbarView.ID_CUT:
                contextAction(android.R.id.cut);
                break;
            case ToolbarView.ID_CURSOR_LEFT:
                cursorMove(true);
                break;
            case ToolbarView.ID_CURSOR_RIGHT:
                cursorMove(false);
                break;
            case ToolbarView.ID_PASTE:
                pasteClipboard();
                updateToolbarState();
                break;
            case ToolbarView.ID_CLIP_HISTORY:
            case ToolbarView.ID_CLIPBOARD:
                clipboardOpen = !clipboardOpen;
                refreshKeyboard();
                break;
            case ToolbarView.ID_SELECT_MODE:
                selectMode = !selectMode;
                updateToolbarState();
                Toast.makeText(this, selectMode
                        ? "وضع التحديد: الأسهم توسّع التحديد"
                        : "وضع التحديد متوقف", Toast.LENGTH_SHORT).show();
                break;
            case ToolbarView.ID_SETTINGS:
                openSettings();
                break;
            case ToolbarView.ID_FACES:
                // built-in faces/smileys panel (no online GIF: no internet)
                emojiCategory = 0;
                mode = mode == MODE_EMOJI ? MODE_LETTERS : MODE_EMOJI;
                refreshKeyboard();
                break;
            case ToolbarView.ID_EMOJI:
                if (emojiCategory == 0) emojiCategory = 1;
                mode = mode == MODE_EMOJI ? MODE_LETTERS : MODE_EMOJI;
                refreshKeyboard();
                break;
            case ToolbarView.ID_DIACRITICS:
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
            case ToolbarView.ID_DECORATE:
                if (longPress) {
                    mode = mode == MODE_PHRASES ? MODE_LETTERS : MODE_PHRASES;
                    refreshKeyboard();
                } else {
                    decorateLastWord();
                }
                break;
            case ToolbarView.ID_GLOBE:
                setLanguage(!arabic, true);
                break;
            case ToolbarView.ID_LANG_EN:
                if (arabic) setLanguage(false, true);
                break;
            case ToolbarView.ID_LANG_AR:
                if (!arabic) setLanguage(true, true);
                break;
            default:
                break;
        }
    }

    // ---------- suggestion strip / toolbar ----------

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
        b.setPadding(dp(12), dp(4), dp(12), dp(4));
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
        b.setImageDrawable(icons.sized(iconRes, color, dp(23)));
        b.setContentDescription(desc);
        b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        return b;
    }

    private void scheduleStrip() {
        if (stripScheduled) return;
        stripScheduled = true;
        stripHandler.postDelayed(stripRunnable, 25);
    }

    private void refreshStrip() {
        if (stripRow == null || refreshingStrip) return;
        if (prefs.suggestStripDp() == 0 && !clipboardOpen) return;
        refreshingStrip = true;
        try {
            Prefs.Theme theme = prefs.effectiveTheme();
            stripRow.removeAllViews();
            currentSuggestions = new java.util.ArrayList<>();

            // v3.0: mic / clipboard / decorate / settings / cursor arrows
            // live in the two toolbars above; the strip keeps phrases,
            // the optional quick-row cycler, and the suggestions.
            Button phrases = stripButtonIcon("عبارات",
                    R.drawable.ic_ms_format_quote, theme.suggestText, false);
            phrases.setOnClickListener(v -> {
                mode = mode == MODE_PHRASES ? MODE_LETTERS : MODE_PHRASES;
                refreshKeyboard();
            });
            stripRow.addView(phrases);

            if (prefs.rowPhrases() || prefs.rowEmojiQuick() || prefs.rowDecor()) {
                ImageButton extra = iconButton(extraRowIconRes(),
                        theme.suggestText, "الصف الإضافي");
                extra.setOnClickListener(v -> cycleExtraRow());
                stripRow.addView(extra);
            }

            if (clipboardOpen) {
                // select-all / copy / cut / paste live in the edit toolbar;
                // this strip is the local clipboard history
                Button close = stripButtonIcon("إغلاق السجل",
                        R.drawable.ic_ms_close, theme.accent, true);
                close.setOnClickListener(v -> {
                    clipboardOpen = false;
                    refreshKeyboard();
                });
                stripRow.addView(close);
                if (prefs.clipHistoryOn()) {
                    for (String item : clipHistory()) {
                        final String value = item;
                        String label = item.length() > 24
                                ? item.substring(0, 24) + "…" : item;
                        Button b = stripButton(label, theme.suggestText, false);
                        b.setOnClickListener(v -> {
                            feedback();
                            commitRaw(value);
                        });
                        stripRow.addView(b);
                    }
                    if (clipHistory().isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("لا يوجد سجل بعد — انسخ شيئًا أثناء الكتابة");
                        empty.setTextColor(theme.hint);
                        empty.setTextSize(13);
                        empty.setPadding(dp(8), 0, dp(8), 0);
                        stripRow.addView(empty);
                    }
                    if (!clipHistory().isEmpty()) {
                        Button clear = stripButton("مسح السجل", theme.hint, false);
                        clear.setOnClickListener(v -> {
                            prefs.clearClipHistory();
                            clipCache = new java.util.ArrayList<>();
                            refreshStrip();
                        });
                        stripRow.addView(clear);
                    }
                } else {
                    TextView hint = new TextView(this);
                    hint.setText("سجل الحافظة متوقف (من الإعدادات)");
                    hint.setTextColor(theme.hint);
                    hint.setTextSize(13);
                    hint.setPadding(dp(8), 0, dp(8), 0);
                    stripRow.addView(hint);
                }
                return;
            }

            if (passwordField || mode == MODE_NUMERIC) {
                TextView hint = new TextView(this);
                hint.setText(passwordField ? "وضع كلمة المرور" : "كيبوردي");
                hint.setTextColor(theme.hint);
                hint.setTextSize(13);
                hint.setPadding(dp(8), 0, dp(8), 0);
                stripRow.addView(hint);
                return;
            }

            String before = textBefore(80);
            String word = Logic.currentWord(before);
            List<String> suggestions;
            boolean replaceWord = word.length() > 0;
            if (replaceWord) {
                boolean wordArabic = Logic.isArabic(word);
                suggestions = Logic.suggestions(word, wordArabic, learned(),
                        customDict(), prefs.suggestCount());
                Button typed = stripButton(word, theme.accent, true);
                typed.setOnClickListener(v -> applySuggestion(word, false));
                stripRow.addView(typed);
            } else if (emailField) {
                suggestions = prefs.domains();
            } else if (prefs.bigramOn() && prevWord.length() > 0
                    && before.endsWith(" ")) {
                // next-word prediction from the user's own writing
                suggestions = Logic.nextWords(prevWord, bigrams(), prefs.suggestCount());
                if (suggestions.isEmpty()) suggestions = recentLearned();
            } else {
                suggestions = recentLearned();
            }
            currentSuggestions = new java.util.ArrayList<>(suggestions);
            for (String sug : suggestions) {
                Button b = stripButton(sug, theme.suggestText, false);
                final String value = sug;
                b.setOnClickListener(v -> applySuggestion(value, replaceWord));
                stripRow.addView(b);
                View divider = new View(this);
                divider.setBackgroundColor(theme.hint);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(22));
                lp.gravity = Gravity.CENTER_VERTICAL;
                stripRow.addView(divider, lp);
            }
        } finally {
            refreshingStrip = false;
        }
    }

    private List<String> recentLearned() {
        List<String> out = new java.util.ArrayList<>();
        List<Map.Entry<String, Integer>> entries =
                new java.util.ArrayList<>(learned().entrySet());
        java.util.Collections.sort(entries, (a, b) ->
                Integer.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Integer> e : entries) {
            if (out.size() >= prefs.suggestCount()) break;
            out.add(e.getKey());
        }
        return out;
    }

    private void applySuggestion(String suggestion, boolean replaceWord) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        feedback();
        ic.beginBatchEdit();
        if (replaceWord) {
            String word = Logic.currentWord(textBefore(80));
            if (word.length() > 0) ic.deleteSurroundingText(word.length(), 0);
        }
        ic.commitText(suggestion, 1);
        if (!suggestion.startsWith(".") && !suggestion.startsWith("@"))
            ic.commitText(" ", 1);
        ic.endBatchEdit();
        if (prefs.learnWords() && !passwordField) {
            learnWordCached(suggestion.trim());
            learnPairCached(prevWord, suggestion.trim());
        }
        prevWord = suggestion.trim();
        if (prefs.autoSubmitSearch() && searchField
                && enterAction == EditorInfo.IME_ACTION_SEARCH) {
            ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH);
        }
        afterEdit();
    }

    // ---------- emoji panel ----------

    private void buildEmojiPanel(Prefs.Theme theme) {
        emojiPanel.removeAllViews();
        emojiPanel.setBackgroundColor(theme.bg);

        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = new String[Dict.EMOJI_CATEGORIES.length + 1];
        names[0] = "سمايلاتي";
        System.arraycopy(Dict.EMOJI_CATEGORIES, 0, names, 1, Dict.EMOJI_CATEGORIES.length);
        for (int i = 0; i < names.length; i++) {
            Button tab = stripButton(names[i],
                    i == emojiCategory ? theme.accent : theme.suggestText, i == emojiCategory);
            final int idx = i;
            tab.setOnClickListener(v -> { emojiCategory = idx; refreshKeyboard(); });
            tabs.addView(tab);
        }
        tabsScroll.addView(tabs);
        emojiPanel.addView(tabsScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        List<String> items = emojiCategory == 0
                ? prefs.smileys()
                : java.util.Arrays.asList(Dict.EMOJI[emojiCategory - 1]);
        int perRow = 8;
        for (int i = 0; i < items.size(); i += perRow) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + perRow, items.size()); j++) {
                final String item = items.get(j);
                Button b = new Button(this);
                b.setText(item);
                b.setTextSize(item.length() > 3 ? 13 : 21);
                b.setTextColor(theme.text);
                b.setBackgroundColor(Color.TRANSPARENT);
                b.setAllCaps(false);
                b.setPadding(0, dp(6), 0, dp(6));
                b.setOnClickListener(v -> {
                    feedback();
                    commitRaw(item);
                });
                row.addView(b, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            grid.addView(row);
        }
        scroll.addView(grid);
        emojiPanel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        Button back = stripButton(arabic ? "أبجد" : "ABC", theme.suggestText, true);
        back.setOnClickListener(v -> { mode = MODE_LETTERS; refreshKeyboard(); });
        bottom.addView(back, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
        Button space = stripButton(prefs.spaceLabel(), theme.suggestText, false);
        space.setOnClickListener(v -> onKey(spaceKey()));
        bottom.addView(space, new LinearLayout.LayoutParams(0, dp(46), 3f));
        ImageButton del = iconButton(R.drawable.ic_ms_backspace,
                theme.suggestText, "حذف");
        del.setOnClickListener(v -> { feedback(); deleteBefore(); afterEdit(); });
        bottom.addView(del, new LinearLayout.LayoutParams(0, dp(46), 1.2f));
        if ("↵".equals(enterLabel)) {
            ImageButton enter = iconButton(R.drawable.ic_ms_keyboard_return,
                    theme.accent, "إدخال");
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
        } else {
            Button enter = stripButton(enterLabel, theme.accent, true);
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
        }
        emojiPanel.addView(bottom);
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
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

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
                row.addView(b, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            grid.addView(row);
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
        bottom.addView(back, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
        Button space = stripButton(prefs.spaceLabel(), theme.suggestText, false);
        space.setOnClickListener(v -> onKey(spaceKey()));
        bottom.addView(space, new LinearLayout.LayoutParams(0, dp(46), 3f));
        ImageButton del = iconButton(R.drawable.ic_ms_backspace,
                theme.suggestText, "حذف");
        del.setOnClickListener(v -> { feedback(); deleteBefore(); afterEdit(); });
        bottom.addView(del, new LinearLayout.LayoutParams(0, dp(46), 1.2f));
        if ("↵".equals(enterLabel)) {
            ImageButton enter = iconButton(R.drawable.ic_ms_keyboard_return,
                    theme.accent, "إدخال");
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
        } else {
            Button enter = stripButton(enterLabel, theme.accent, true);
            enter.setOnClickListener(v -> onKey(enterKey()));
            bottom.addView(enter, new LinearLayout.LayoutParams(0, dp(46), 1.4f));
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

    @Override public void onSpaceDragState(boolean dragging) {
        spaceDragActive = dragging;
        if (prefs.cursorArrows() == 1) refreshStrip();
    }

    private void feedback() {
        if (prefs.vibrate()) {
            try {
                Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (vibrator != null && vibrator.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= 26) {
                        vibrator.vibrate(VibrationEffect.createOneShot(
                                prefs.vibrateMs(), VibrationEffect.DEFAULT_AMPLITUDE));
                    } else {
                        vibrator.vibrate(prefs.vibrateMs());
                    }
                }
            } catch (Exception ignored) { }
        }
        sounds.play(prefs.soundStyle(), prefs.soundVolume());
    }

    @Override public void onPressFeedback() { feedback(); }

    // ---------- key handling ----------

    @Override public void onKey(Layouts.Key key) {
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
                openSettings();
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
                finishWord();
                commitRaw(".");
                break;
            default: { // A_CHAR
                String text = key.text;
                if (text == null) text = key.label;
                if (text.length() == 1 && !Character.isLetterOrDigit(text.charAt(0))
                        && ".,!?؟،؛:;".contains(text)) {
                    finishWord();
                    commitRaw(text);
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
            openSettings();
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

    private void handleSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String before = textBefore(80);
        if (prefs.doubleSpacePeriod() && Logic.isDoubleSpacePeriod(before)
                && !passwordField) {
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
            case 0: action = prefs.getInt(Prefs.GESTURE_LEFT, 1); break;
            case 1: action = prefs.getInt(Prefs.GESTURE_RIGHT, 2); break;
            case 2: action = prefs.getInt(Prefs.GESTURE_UP, 4); break;
            default: action = prefs.getInt(Prefs.GESTURE_DOWN, 3); break;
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
            case Logic.G_SETTINGS: openSettings(); break;
            case Logic.G_PASTE: pasteClipboard(); break;
            case Logic.G_FIRST_SUGGESTION:
                if (!currentSuggestions.isEmpty()) {
                    String word = Logic.currentWord(textBefore(80));
                    applySuggestion(currentSuggestions.get(0), word.length() > 0);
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
                clipboardOpen = true;
                refreshStrip();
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

    @Override public void onSpaceCursor(int steps) {
        int code = steps > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
        for (int i = 0; i < Math.abs(steps); i++) sendDpad(code);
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
        updateToolbarState();
        if (root != null && mode != MODE_EMOJI && mode != MODE_PHRASES) scheduleStrip();
    }
}
