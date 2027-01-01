package com.defha.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All settings + user data, stored locally in SharedPreferences.
 *  Every setting lives in exactly one place here; the IME and the settings
 *  app both read through this class so changes apply immediately. */
public final class Prefs {
    public static final String FILE = "keyboard_prefs";

    // appearance
    public static final String THEME = "theme";
    public static final String CUSTOM_BG = "custom_bg";
    public static final String CUSTOM_KEY = "custom_key";
    public static final String CUSTOM_KEY_FUNC = "custom_key_func";
    public static final String CUSTOM_TEXT = "custom_text";
    public static final String CUSTOM_HINT = "custom_hint";
    public static final String CUSTOM_ACCENT = "custom_accent";
    public static final String CUSTOM_SUGGEST_BG = "custom_suggest_bg";
    public static final String CUSTOM_SUGGEST_TEXT = "custom_suggest_text";
    public static final String BG_IMAGE = "bg_image";           // file name in filesDir or ""
    public static final String BG_OPACITY = "bg_opacity";       // 0..100
    public static final String BG_DIM = "bg_dim";               // 0..100
    public static final String KEY_HEIGHT = "key_height";       // percent 70..140
    public static final String FONT_SCALE = "font_scale";       // percent 70..140
    public static final String CORNER = "corner";               // dp 0..24
    public static final String KEY_GAP = "key_gap";             // dp 0..10
    public static final String SHOW_HINTS = "show_hints";
    // v2.0 layout & sizing
    public static final String AR_LAYOUT = "ar_layout";         // 0 phone 10/10/9, 1 Arabic-101, 2 v3.0 11/11/10
    public static final String V3_MIGRATED = "v3_migrated";     // one-time v3.0 defaults
    public static final String V4_MIGRATED = "v4_migrated";     // one-time v4.0 proportions
    public static final String V44_MIGRATED = "v44_migrated";   // one-time v4.4 size/gestures
    public static final String V45_MIGRATED = "v45_migrated";   // one-time v4.5 preview off
    public static final String ROW_HEIGHT_DP = "row_height_dp"; // 44..68
    public static final String GAP_H = "gap_h";                 // dp 0..10
    public static final String GAP_V = "gap_v";                 // dp 0..12
    public static final String HINT_SCALE = "hint_scale";       // percent 60..160
    public static final String SUGGEST_SIZE = "suggest_size";   // 0 hide,1 small,2 medium,3 large
    public static final String BOARD_MODE = "board_mode";       // 0 full,1 one-hand right,2 one-hand left
    public static final String BOARD_WIDTH_PCT = "board_width_pct"; // 65..100
    public static final String LANDSCAPE_SPLIT = "landscape_split";
    public static final String LANDSCAPE_SHRINK = "landscape_shrink";
    public static final String SPACE_LABEL = "space_label";     // signature on space bar
    public static final String LONG_PRESS_MS = "long_press_ms"; // 200..600
    public static final String CURSOR_ARROWS = "cursor_arrows"; // 0 always,1 while dragging,2 never
    public static final String AUTO_EN_FIELDS = "auto_en_fields";
    public static final String AUTO_SUBMIT_SEARCH = "auto_submit_search";
    public static final String BIGRAM_ON = "bigram_on";
    // v2.0 extra rows
    public static final String ROW_PHRASES = "row_phrases";
    public static final String ROW_EMOJI_QUICK = "row_emoji_quick";
    public static final String ROW_DECOR = "row_decor";
    public static final String EXTRA_ROWS_ALL = "extra_rows_all";
    public static final String EXTRA_ROW_ACTIVE = "extra_row_active"; // -1 none,0 phrases,1 emoji,2 decor
    public static final String CLIP_HISTORY_ON = "clip_history_on";
    public static final String NUMBER_ROW = "number_row";
    public static final String PREVIEW = "preview";
    public static final String POPUP_ALT = "popup_alt";
    // typing
    public static final String LANGUAGE = "language";           // "ar" | "en"
    public static final String AUTO_CAP = "auto_cap";
    public static final String AUTO_SPACE = "auto_space";
    public static final String DOUBLE_SPACE_PERIOD = "double_space_period";
    public static final String QUICK_FIXES = "quick_fixes";
    public static final String AUTO_CORRECT = "auto_correct";
    public static final String LEARN_WORDS = "learn_words";
    public static final String SHOW_SUGGESTIONS = "show_suggestions";
    public static final String SUGGEST_COUNT = "suggest_count";
    public static final String AUTO_TEXT_ON = "auto_text_on";
    public static final String VOLUME_KEYS_CURSOR = "volume_keys_cursor";
    // sound & vibration
    public static final String VIBRATE = "vibrate";
    public static final String VIBRATE_MS = "vibrate_ms";
    public static final String SOUND_STYLE = "sound_style";     // 0 none,1 click,2 soft,3 deep,4 wood,5 system
    public static final String SOUND_VOLUME = "sound_volume";   // 0..100
    // gestures: 0 none,1 language,2 delete word,3 hide,4 symbols,5 emoji,6 settings
    public static final String GESTURE_LEFT = "gesture_left";
    public static final String GESTURE_RIGHT = "gesture_right";
    public static final String GESTURE_UP = "gesture_up";
    public static final String GESTURE_DOWN = "gesture_down";
    public static final String GESTURE_SENSITIVITY = "gesture_sensitivity"; // 50..200
    public static final String SPACE_CURSOR = "space_cursor";
    // user data (JSON strings)
    public static final String DATA_AUTOTEXT = "data_autotext";
    public static final String DATA_DICT = "data_dict";
    public static final String DATA_SMILEYS = "data_smileys";
    public static final String DATA_DOMAINS = "data_domains";
    public static final String DATA_LEARNED = "data_learned";
    public static final String DATA_PHRASES = "data_phrases";
    public static final String DATA_QUICK_PHRASES = "data_quick_phrases";
    public static final String DATA_QUICK_EMOJI = "data_quick_emoji";
    public static final String DATA_DECOR = "data_decor";
    public static final String DATA_BIGRAM = "data_bigram";
    public static final String DATA_CLIP = "data_clip";
    // v4.1: in-keyboard settings grid, clipboard tabs, big number pad
    public static final String DATA_CLIP_PINNED = "data_clip_pinned";
    public static final String CLIP_LOCK = "clip_lock";         // pause clip saving
    public static final String FONT_STYLE = "font_style";       // 0 default,1 serif,2 mono,3 bold
    public static final String THEME_BRIGHTNESS = "theme_brightness"; // -60..60
    public static final String SLIDE_REPLACE = "slide_replace"; // slide between letters
    public static final String TOP_EMOJI = "top_emoji";         // top-bar emoji button
    public static final String TOP_MIC = "top_mic";             // top-bar mic button
    public static final String NUMPAD_ARABIC = "numpad_arabic"; // Arabic-Indic digits
    // v4.2: edit toolbar shown above the letters (settings tile toggle)
    public static final String EDIT_BAR_ON = "edit_bar_on";
    // v4.3: recently used emoji (local only)
    public static final String DATA_RECENT_EMOJI = "data_recent_emoji";

    public static final String[] GESTURE_NAMES = Logic.GESTURE_NAMES;
    public static final String[] AR_LAYOUT_NAMES = {
        "جوال 10/10/9 (مثل Gboard وسامسونج)", "قياسي 101 (كمبيوتر)",
        "فاخر 11/11/10"
    };
    public static final String[] SUGGEST_SIZE_NAMES = {
        "مخفي", "صغير", "متوسط", "كبير"
    };
    public static final String[] BOARD_MODE_NAMES = {
        "عرض كامل", "يد واحدة — يمين", "يد واحدة — يسار"
    };
    public static final String[] CURSOR_ARROWS_NAMES = {
        "دائمًا", "أثناء سحب المسافة فقط", "أبدًا"
    };
    public static final String[] SOUND_NAMES = {
        "بدون صوت", "نقرة", "ناعم", "عميق", "خشبي", "صوت النظام"
    };

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        migrateV3();
        migrateV4();
        migrateV44();
        migrateV45();
    }

    /** One-time v4.5 correction: the user does not want the key
     *  preview bubble / pop effect. Turn the stored setting off once;
     *  preview() also stays false so an old backup cannot revive it.
     *  Press feedback is a static colour highlight only. */
    private void migrateV45() {
        if (sp.getBoolean(V45_MIGRATED, false)) return;
        sp.edit()
                .putBoolean(PREVIEW, false)
                .putBoolean(V45_MIGRATED, true)
                .apply();
    }

    /** One-time v4.0 proportions on update: a real keyboard is one top
     *  bar over tall keys, so letter rows go to 56dp, gaps to 4dp, the
     *  suggestion bar to medium (46dp) and the optional quick row off.
     *  Everything stays adjustable in settings afterwards; user data,
     *  theme choice and every other setting are untouched. */
    private void migrateV4() {
        if (sp.getBoolean(V4_MIGRATED, false)) return;
        sp.edit()
                .putInt(ROW_HEIGHT_DP, 56)
                .putInt(GAP_H, 4)
                .putInt(GAP_V, 4)
                .putInt(SUGGEST_SIZE, 2)
                .putInt(EXTRA_ROW_ACTIVE, -1)
                .putBoolean(EXTRA_ROWS_ALL, false)
                .putInt(BOARD_MODE, 0)
                .putBoolean(SPACE_CURSOR, false)
                .putBoolean(V4_MIGRATED, true)
                .apply();
    }

    /** One-time v4.4 corrections on update: the keyboard was a bit
     *  big and swipe gestures moved things strangely. Default row
     *  height drops 56 -> 52dp (only if still at the old default),
     *  every swipe gesture turns off, the board returns to full
     *  width, and space-cursor/arrows are off. Space swipe still
     *  switches language; one-handed stays an explicit settings
     *  choice the user can turn back on. User data untouched. */
    private void migrateV44() {
        if (sp.getBoolean(V44_MIGRATED, false)) return;
        SharedPreferences.Editor e = sp.edit();
        if (sp.getInt(ROW_HEIGHT_DP, 56) == 56) e.putInt(ROW_HEIGHT_DP, 52);
        e.putInt(GESTURE_LEFT, 0).putInt(GESTURE_RIGHT, 0)
                .putInt(GESTURE_UP, 0).putInt(GESTURE_DOWN, 0)
                .putInt(BOARD_MODE, 0)
                .putBoolean(SPACE_CURSOR, false)
                .putInt(CURSOR_ARROWS, 2)
                .putBoolean(V44_MIGRATED, true)
                .apply();
    }

    /** One-time v3.0 defaults on update: royal black/gold theme and the
     *  11/11/10 Arabic layout become the default, and the optional quick
     *  row starts hidden so the new toolbars are not crowded. All old
     *  themes/layouts/rows stay available in settings; user data and
     *  every other setting are untouched. */
    private void migrateV3() {
        if (sp.getBoolean(V3_MIGRATED, false)) return;
        sp.edit()
                .putString(THEME, "royal")
                .putInt(AR_LAYOUT, 2)
                .putInt(EXTRA_ROW_ACTIVE, -1)
                .putBoolean(V3_MIGRATED, true)
                .apply();
    }

    public SharedPreferences raw() { return sp; }

    public boolean getBool(String key, boolean def) { return sp.getBoolean(key, def); }
    public int getInt(String key, int def) { return sp.getInt(key, def); }
    public String getString(String key, String def) { return sp.getString(key, def); }
    public void putBool(String key, boolean v) { sp.edit().putBoolean(key, v).apply(); }
    public void putInt(String key, int v) { sp.edit().putInt(key, v).apply(); }
    public void putString(String key, String v) { sp.edit().putString(key, v).apply(); }
    public void remove(String key) { sp.edit().remove(key).apply(); }

    // typed shortcuts with defaults
    public String theme() { return getString(THEME, "royal"); }
    public int keyHeightPct() { return clamp(getInt(KEY_HEIGHT, 100), 70, 140); }
    public int fontScalePct() { return clamp(getInt(FONT_SCALE, 100), 70, 140); }
    public int cornerDp() { return clamp(getInt(CORNER, 8), 0, 24); }
    public int gapDp() { return clamp(getInt(KEY_GAP, 3), 0, 10); }
    public boolean showHints() { return getBool(SHOW_HINTS, true); }
    public boolean numberRow() { return getBool(NUMBER_ROW, false); }
    /** v4.5: preview bubble removed at the user's request. */
    public boolean preview() { return Logic.keyPreviewBubbleEnabled(); }
    public String language() { return getString(LANGUAGE, "ar"); }
    public boolean autoCap() { return getBool(AUTO_CAP, true); }
    public boolean autoSpace() { return getBool(AUTO_SPACE, true); }
    public boolean doubleSpacePeriod() { return getBool(DOUBLE_SPACE_PERIOD, true); }
    public boolean quickFixes() { return getBool(QUICK_FIXES, true); }
    public boolean autoCorrect() { return getBool(AUTO_CORRECT, false); }
    public boolean learnWords() { return getBool(LEARN_WORDS, true); }
    public boolean showSuggestions() { return getBool(SHOW_SUGGESTIONS, true); }
    public int suggestCount() { return clamp(getInt(SUGGEST_COUNT, 5), 3, 10); }
    public boolean autoTextOn() { return getBool(AUTO_TEXT_ON, true); }
    public boolean vibrate() { return getBool(VIBRATE, true); }
    public int vibrateMs() { return clamp(getInt(VIBRATE_MS, 18), 1, 120); }
    public int soundStyle() { return clamp(getInt(SOUND_STYLE, 1), 0, 5); }
    public int soundVolume() { return clamp(getInt(SOUND_VOLUME, 60), 0, 100); }
    public int gestureSensitivity() { return clamp(getInt(GESTURE_SENSITIVITY, 100), 50, 200); }
    public boolean spaceCursor() { return getBool(SPACE_CURSOR, false); }
    public String bgImage() { return getString(BG_IMAGE, ""); }
    public int bgOpacity() { return clamp(getInt(BG_OPACITY, 100), 0, 100); }
    public int bgDim() { return clamp(getInt(BG_DIM, 25), 0, 100); }

    // ---- v2.0 typed getters (with migration from v1.0 keys) ----
    public int arLayout() { return clamp(getInt(AR_LAYOUT, 2), 0, 2); }
    public int rowHeightDp() {
        if (sp.contains(ROW_HEIGHT_DP))
            return Logic.clampRowHeight(getInt(ROW_HEIGHT_DP, 52));
        // migrate v1.0 percent-of-54dp
        return Logic.clampRowHeight(Math.round(52f * keyHeightPct() / 100f));
    }
    public int gapHDp() {
        return clamp(sp.contains(GAP_H) ? getInt(GAP_H, 3) : gapDp(), 0, 10);
    }
    public int gapVDp() {
        return clamp(sp.contains(GAP_V) ? getInt(GAP_V, 5) : gapDp() + 2, 0, 12);
    }
    public int hintScalePct() { return clamp(getInt(HINT_SCALE, 100), 60, 160); }
    public int suggestSize() {
        if (sp.contains(SUGGEST_SIZE)) return clamp(getInt(SUGGEST_SIZE, 2), 0, 3);
        return showSuggestions() ? 2 : 0;
    }
    public int suggestStripDp() {
        switch (suggestSize()) {
            case 0: return 0;
            case 1: return 38;
            case 3: return 52;
            default: return 46;
        }
    }
    public int boardMode() { return clamp(getInt(BOARD_MODE, 0), 0, 2); }
    public int boardWidthPct() { return clamp(getInt(BOARD_WIDTH_PCT, 82), 65, 100); }
    public boolean landscapeSplit() { return getBool(LANDSCAPE_SPLIT, false); }
    public boolean landscapeShrink() { return getBool(LANDSCAPE_SHRINK, true); }
    public String spaceLabel() { return getString(SPACE_LABEL, "كيبوردي"); }
    public int longPressMs() { return clamp(getInt(LONG_PRESS_MS, 320), 200, 600); }
    public int cursorArrows() { return clamp(getInt(CURSOR_ARROWS, 0), 0, 2); }
    public boolean autoEnFields() { return getBool(AUTO_EN_FIELDS, false); }
    public boolean autoSubmitSearch() { return getBool(AUTO_SUBMIT_SEARCH, false); }
    public boolean bigramOn() { return getBool(BIGRAM_ON, true); }
    public boolean rowPhrases() { return getBool(ROW_PHRASES, true); }
    public boolean rowEmojiQuick() { return getBool(ROW_EMOJI_QUICK, false); }
    public boolean rowDecor() { return getBool(ROW_DECOR, false); }
    public boolean extraRowsAll() { return getBool(EXTRA_ROWS_ALL, false); }
    public int extraRowActive() { return clamp(getInt(EXTRA_ROW_ACTIVE, 0), -1, 2); }
    public boolean clipHistoryOn() { return getBool(CLIP_HISTORY_ON, true); }
    public boolean clipLock() { return getBool(CLIP_LOCK, false); }
    public int fontStyle() { return clamp(getInt(FONT_STYLE, 0), 0, 3); }
    public int themeBrightness() { return clamp(getInt(THEME_BRIGHTNESS, 0), -60, 60); }
    public boolean slideReplace() { return getBool(SLIDE_REPLACE, true); }
    public boolean topEmoji() { return getBool(TOP_EMOJI, true); }
    public boolean topMic() { return getBool(TOP_MIC, true); }
    public boolean numpadArabic() { return getBool(NUMPAD_ARABIC, false); }
    public boolean editBarOn() { return getBool(EDIT_BAR_ON, false); }

    public static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    // ---------- themes ----------

    public static final class Theme {
        public final String id, name;
        public final int bg, key, keyFunc, text, hint, accent, suggestBg, suggestText, pressed;
        Theme(String id, String name, int bg, int key, int keyFunc, int text, int hint,
              int accent, int suggestBg, int suggestText, int pressed) {
            this.id = id; this.name = name; this.bg = bg; this.key = key; this.keyFunc = keyFunc;
            this.text = text; this.hint = hint; this.accent = accent;
            this.suggestBg = suggestBg; this.suggestText = suggestText; this.pressed = pressed;
        }
    }

    private static int c(String hex) { return Color.parseColor(hex); }

    public static final Theme[] THEMES = {
        // v4.0: richer gold again (v3.1 read washed-out), black/gold
        new Theme("royal", "أسود ذهبي فاخر", c("#0A0906"), c("#171410"), c("#1E1A13"),
                c("#F0D48C"), c("#C9A24E"), c("#D9A93F"), c("#0D0B08"),
                c("#F0D48C"), c("#45351A")),
        new Theme("light", "فاتح", c("#ECEFF3"), c("#FFFFFF"), c("#D5DAE1"), c("#1C1E21"),
                c("#8A919C"), c("#1F7AE0"), c("#ECEFF3"), c("#1C1E21"), c("#C9D6E8")),
        new Theme("night", "ليلي", c("#14161A"), c("#2A2E35"), c("#1E2126"), c("#F2F3F5"),
                c("#8A919C"), c("#4DA3FF"), c("#14161A"), c("#F2F3F5"), c("#3D4654")),
        new Theme("glass", "زجاجي", c("#20242E"), c("#3A4152"), c("#2A2F3D"), c("#FFFFFF"),
                c("#A9B4C6"), c("#7CD4FC"), c("#20242E"), c("#FFFFFF"), c("#55617A")),
        new Theme("ios", "أبيض أنيق", c("#D1D5DB"), c("#FFFFFF"), c("#ADB5C0"), c("#111111"),
                c("#7A828E"), c("#007AFF"), c("#D1D5DB"), c("#111111"), c("#B9C9DE")),
        new Theme("blue", "أزرق", c("#0E2A4A"), c("#1B4F82"), c("#123A63"), c("#FFFFFF"),
                c("#9CC4E8"), c("#FFC94D"), c("#0E2A4A"), c("#FFFFFF"), c("#2E6CA8")),
        new Theme("pink", "وردي", c("#FDE7F1"), c("#FFFFFF"), c("#F8C8DC"), c("#5C2139"),
                c("#C47B9B"), c("#E5488C"), c("#FDE7F1"), c("#5C2139"), c("#F5A9C9")),
        new Theme("gold", "ذهبي", c("#1D180E"), c("#33291A"), c("#241D12"), c("#F5D98B"),
                c("#A98F57"), c("#E8B93C"), c("#1D180E"), c("#F5D98B"), c("#4A3B20")),
        new Theme("green", "أخضر", c("#0F2B22"), c("#1C4A3A"), c("#14362A"), c("#E9FFF5"),
                c("#8FC7AE"), c("#2FD68F"), c("#0F2B22"), c("#E9FFF5"), c("#286550")),
        new Theme("purple", "بنفسجي", c("#221336"), c("#3B2560"), c("#2C1B49"), c("#F3EAFF"),
                c("#B49CD9"), c("#B388FF"), c("#221336"), c("#F3EAFF"), c("#51357E")),
        new Theme("contrast", "تباين عالٍ", c("#000000"), c("#FFFFFF"), c("#FFD400"), c("#000000"),
                c("#444444"), c("#FF3B30"), c("#000000"), c("#FFFFFF"), c("#FFE873")),
        new Theme("gray", "رمادي داكن", c("#2B2B2E"), c("#45454A"), c("#353539"), c("#FFFFFF"),
                c("#A7A7AD"), c("#FF9F0A"), c("#2B2B2E"), c("#FFFFFF"), c("#5C5C63")),
        new Theme("sand", "صحراوي", c("#EFE3D0"), c("#FFF9EF"), c("#DEC9A8"), c("#4A3520"),
                c("#A98A63"), c("#B46A1B"), c("#EFE3D0"), c("#4A3520"), c("#EAD3AC")),
    };

    public Theme baseTheme() {
        String id = theme();
        for (Theme t : THEMES) if (t.id.equals(id)) return t;
        return THEMES[0];
    }

    /** Theme with the user's custom color overrides and the in-keyboard
     *  "keyboard light" brightness adjustment applied. */
    public Theme effectiveTheme() {
        Theme b = baseTheme();
        int br = themeBrightness();
        return new Theme(b.id, b.name,
                bright(custom(CUSTOM_BG, b.bg), br),
                bright(custom(CUSTOM_KEY, b.key), br),
                bright(custom(CUSTOM_KEY_FUNC, b.keyFunc), br),
                bright(custom(CUSTOM_TEXT, b.text), br),
                bright(custom(CUSTOM_HINT, b.hint), br),
                bright(custom(CUSTOM_ACCENT, b.accent), br),
                bright(custom(CUSTOM_SUGGEST_BG, b.suggestBg), br),
                bright(custom(CUSTOM_SUGGEST_TEXT, b.suggestText), br),
                bright(b.pressed, br));
    }

    private static int bright(int color, int pct) {
        if (pct == 0) return color;
        int r = Color.red(color), g = Color.green(color), bl = Color.blue(color);
        if (pct > 0) {
            float f = pct / 100f;
            r += (int) ((255 - r) * f);
            g += (int) ((255 - g) * f);
            bl += (int) ((255 - bl) * f);
        } else {
            float f = 1f + pct / 100f;
            r = (int) (r * f); g = (int) (g * f); bl = (int) (bl * f);
        }
        return Color.rgb(clamp(r, 0, 255), clamp(g, 0, 255), clamp(bl, 0, 255));
    }

    private int custom(String key, int fallback) {
        int v = getInt(key, 0);
        return v == 0 ? fallback : v;
    }

    public void clearCustomColors() {
        sp.edit().remove(CUSTOM_BG).remove(CUSTOM_KEY).remove(CUSTOM_KEY_FUNC)
                .remove(CUSTOM_TEXT).remove(CUSTOM_HINT).remove(CUSTOM_ACCENT)
                .remove(CUSTOM_SUGGEST_BG).remove(CUSTOM_SUGGEST_TEXT).apply();
    }

    // ---------- user data ----------

    public Map<String, String> autoText() {
        String stored = getString(DATA_AUTOTEXT, null);
        Map<String, String> map = new LinkedHashMap<>();
        if (stored == null) {
            for (String[] pair : Dict.DEFAULT_AUTOTEXT) map.put(pair[0], pair[1]);
            return map;
        }
        try {
            for (Map.Entry<String, Object> e : MiniJson.parseObject(stored).entrySet())
                if (e.getValue() != null) map.put(e.getKey(), String.valueOf(e.getValue()));
        } catch (Exception ignored) { }
        return map;
    }

    public void saveAutoText(Map<String, String> map) {
        putString(DATA_AUTOTEXT, MiniJson.write(new LinkedHashMap<>(map)));
    }

    public List<String> customDict() { return stringList(DATA_DICT, new ArrayList<String>()); }
    public void saveCustomDict(List<String> list) { saveStringList(DATA_DICT, list); }

    public List<String> smileys() {
        return stringList(DATA_SMILEYS, new ArrayList<>(Arrays.asList(Dict.DEFAULT_SMILEYS)));
    }
    public void saveSmileys(List<String> list) { saveStringList(DATA_SMILEYS, list); }

    public List<String> domains() {
        return stringList(DATA_DOMAINS, new ArrayList<>(Arrays.asList(Dict.DEFAULT_DOMAINS)));
    }
    public void saveDomains(List<String> list) { saveStringList(DATA_DOMAINS, list); }

    @SuppressWarnings("unchecked")
    private List<String> stringList(String key, List<String> def) {
        String stored = getString(key, null);
        if (stored == null) return def;
        List<String> out = new ArrayList<>();
        try {
            Object v = MiniJson.parse(stored);
            if (v instanceof List)
                for (Object o : (List<Object>) v) if (o != null) out.add(String.valueOf(o));
        } catch (Exception ignored) { return def; }
        return out;
    }

    private void saveStringList(String key, List<String> list) {
        putString(key, MiniJson.write(new ArrayList<>(list)));
    }

    public Map<String, Integer> learned() {
        return Logic.parseLearned(getString(DATA_LEARNED, ""));
    }

    public void learnWord(String word) {
        if (word == null || word.length() < 2 || word.length() > 30) return;
        Map<String, Integer> map = learned();
        Integer n = map.get(word);
        map.put(word, n == null ? 1 : n + 1);
        putString(DATA_LEARNED, Logic.formatLearned(map, 600));
    }

    public void clearLearned() { remove(DATA_LEARNED); }

    // ---- v2.0 user data ----

    public List<String> quickPhrases() {
        return stringList(DATA_QUICK_PHRASES,
                new ArrayList<>(Arrays.asList(Dict.DEFAULT_QUICK_PHRASES)));
    }
    public void saveQuickPhrases(List<String> list) { saveStringList(DATA_QUICK_PHRASES, list); }

    public List<String> quickEmoji() {
        return stringList(DATA_QUICK_EMOJI,
                new ArrayList<>(Arrays.asList(Dict.DEFAULT_QUICK_EMOJI)));
    }
    public void saveQuickEmoji(List<String> list) { saveStringList(DATA_QUICK_EMOJI, list); }

    public List<String> decorRow() {
        return stringList(DATA_DECOR, new ArrayList<>(Arrays.asList(Dict.DEFAULT_DECOR)));
    }
    public void saveDecorRow(List<String> list) { saveStringList(DATA_DECOR, list); }

    /** Decorated phrases by category, editable; defaults written for this app. */
    @SuppressWarnings("unchecked")
    public Map<String, List<String>> phrases() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        String stored = getString(DATA_PHRASES, null);
        if (stored != null) {
            try {
                Object v = MiniJson.parse(stored);
                if (v instanceof Map) {
                    for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                        List<String> list = new ArrayList<>();
                        if (e.getValue() instanceof List)
                            for (Object o : (List<Object>) e.getValue())
                                if (o != null) list.add(String.valueOf(o));
                        out.put(e.getKey(), list);
                    }
                    if (!out.isEmpty()) return out;
                }
            } catch (Exception ignored) { }
        }
        for (int i = 0; i < Dict.PHRASE_CATEGORIES.length; i++)
            out.put(Dict.PHRASE_CATEGORIES[i],
                    new ArrayList<>(Arrays.asList(Dict.DEFAULT_PHRASES[i])));
        return out;
    }

    public void savePhrases(Map<String, List<String>> map) {
        Map<String, Object> obj = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : map.entrySet())
            obj.put(e.getKey(), new ArrayList<>(e.getValue()));
        putString(DATA_PHRASES, MiniJson.write(obj));
    }

    public Map<String, Integer> bigrams() {
        return Logic.parseBigrams(getString(DATA_BIGRAM, ""));
    }

    public void saveBigrams(Map<String, Integer> map) {
        putString(DATA_BIGRAM, Logic.formatBigrams(map, 800));
    }

    public List<String> clipHistory() {
        return stringList(DATA_CLIP, new ArrayList<String>());
    }

    public void saveClipHistory(List<String> list) { saveStringList(DATA_CLIP, list); }
    public void clearClipHistory() { remove(DATA_CLIP); }

    /** Pinned clipboard items (= favourites); never removed by cleanup. */
    public List<String> clipPinned() {
        return stringList(DATA_CLIP_PINNED, new ArrayList<String>());
    }
    public void saveClipPinned(List<String> list) { saveStringList(DATA_CLIP_PINNED, list); }

    /** Recently used emoji, most recent first (local only). */
    public List<String> recentEmoji() {
        return stringList(DATA_RECENT_EMOJI,
                new ArrayList<>(Arrays.asList(Dict.DEFAULT_QUICK_EMOJI)));
    }
    public void saveRecentEmoji(List<String> list) {
        saveStringList(DATA_RECENT_EMOJI, list);
    }

    // ---------- backup ----------

    private static final String[] BACKUP_PREF_KEYS = {
        THEME, CUSTOM_BG, CUSTOM_KEY, CUSTOM_KEY_FUNC, CUSTOM_TEXT, CUSTOM_HINT, CUSTOM_ACCENT,
        CUSTOM_SUGGEST_BG, CUSTOM_SUGGEST_TEXT, BG_OPACITY, BG_DIM, KEY_HEIGHT, FONT_SCALE,
        CORNER, KEY_GAP, SHOW_HINTS, NUMBER_ROW, PREVIEW, POPUP_ALT, LANGUAGE, AUTO_CAP,
        AUTO_SPACE, DOUBLE_SPACE_PERIOD, QUICK_FIXES, AUTO_CORRECT, LEARN_WORDS,
        SHOW_SUGGESTIONS, SUGGEST_COUNT, AUTO_TEXT_ON, VOLUME_KEYS_CURSOR, VIBRATE,
        VIBRATE_MS, SOUND_STYLE, SOUND_VOLUME, GESTURE_LEFT, GESTURE_RIGHT, GESTURE_UP,
        GESTURE_DOWN, GESTURE_SENSITIVITY, SPACE_CURSOR,
        AR_LAYOUT, ROW_HEIGHT_DP, GAP_H, GAP_V, HINT_SCALE, SUGGEST_SIZE, BOARD_MODE,
        BOARD_WIDTH_PCT, LANDSCAPE_SPLIT, LANDSCAPE_SHRINK, SPACE_LABEL, LONG_PRESS_MS,
        CURSOR_ARROWS, AUTO_EN_FIELDS, AUTO_SUBMIT_SEARCH, BIGRAM_ON, ROW_PHRASES,
        ROW_EMOJI_QUICK, ROW_DECOR, EXTRA_ROWS_ALL, EXTRA_ROW_ACTIVE, CLIP_HISTORY_ON,
        CLIP_LOCK, FONT_STYLE, THEME_BRIGHTNESS, SLIDE_REPLACE, TOP_EMOJI, TOP_MIC,
        NUMPAD_ARABIC, EDIT_BAR_ON
    };

    public String exportBackup() {
        Map<String, Object> prefs = new LinkedHashMap<>();
        Map<String, ?> all = sp.getAll();
        for (String key : BACKUP_PREF_KEYS) {
            Object v = all.get(key);
            if (v != null) prefs.put(key, v);
        }
        return Logic.backupToJson(prefs, autoText(), customDict(), smileys(), domains(),
                learned(), phrases(), quickPhrases(), quickEmoji(), decorRow(), bigrams());
    }

    public void importBackup(String json) {
        Logic.Backup b = Logic.backupFromJson(json);
        SharedPreferences.Editor ed = sp.edit();
        for (String key : BACKUP_PREF_KEYS) {
            Object v = b.prefs.get(key);
            if (v == null) continue;
            if (v instanceof Boolean) ed.putBoolean(key, (Boolean) v);
            else if (v instanceof Number) ed.putInt(key, ((Number) v).intValue());
            else ed.putString(key, String.valueOf(v));
        }
        ed.apply();
        saveAutoText(b.autoText);
        saveCustomDict(b.customDict);
        if (!b.smileys.isEmpty()) saveSmileys(b.smileys);
        if (!b.domains.isEmpty()) saveDomains(b.domains);
        putString(DATA_LEARNED, Logic.formatLearned(b.learned, 600));
        if (!b.phrases.isEmpty()) savePhrases(b.phrases);
        if (!b.quickPhrases.isEmpty()) saveQuickPhrases(b.quickPhrases);
        if (!b.quickEmoji.isEmpty()) saveQuickEmoji(b.quickEmoji);
        if (!b.decor.isEmpty()) saveDecorRow(b.decor);
        if (!b.bigrams.isEmpty()) saveBigrams(b.bigrams);
    }

    public void resetAll() {
        sp.edit().clear().apply();
    }
}
