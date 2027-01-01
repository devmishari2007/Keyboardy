package com.defha.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Keyboard layouts, defined from scratch for this app.
 *  Arabic default is the phone layout (10/10/9) used by mobile keyboards;
 *  the computer Arabic-101 arrangement stays available as an option.
 *  Rows are in logical order; Arabic rows render right-to-left. */
public final class Layouts {
    private Layouts() {}

    public static final int A_CHAR = 0;
    public static final int A_DELETE = 1;
    public static final int A_SHIFT = 2;
    public static final int A_LANG = 3;
    public static final int A_SYMBOLS = 4;
    public static final int A_SYMBOLS2 = 5;
    public static final int A_LETTERS = 6;
    public static final int A_SPACE = 7;
    public static final int A_ENTER = 8;
    public static final int A_EMOJI = 9;
    public static final int A_LEFT = 10;
    public static final int A_RIGHT = 11;
    public static final int A_DOT = 12;      // '.' with domain long-press
    public static final int A_SETTINGS = 13;
    public static final int A_MIC = 14;
    public static final int A_PHRASES = 15;

    public static final class Key {
        public String label;
        public String text;          // committed text for A_CHAR
        public int action = A_CHAR;
        public float weight = 1f;
        public String[] alternates;  // long-press choices
        public String hint;          // small corner label
        public boolean func;         // function-key styling
        public boolean accent;       // accent styling (enter / active shift)
        public boolean gold;         // v3.0 gold function-key styling
        public boolean repeat;       // repeat while held
        public boolean smallText;    // shrink label to fit (quick rows)
        // computed bounds (px) by KeyboardView
        public float x, y, w, h;

        Key(String label) { this.label = label; this.text = label; }
        Key alt(String... a) { alternates = a; return this; }
        Key hint(String h) { hint = h; return this; }
        Key w(float weight) { this.weight = weight; return this; }
        Key act(int action) { this.action = action; this.func = true; return this; }
        Key gold() { this.gold = true; this.func = true; return this; }
        Key txt(String t) { text = t; return this; }
    }

    public static final class Row {
        public final List<Key> keys = new ArrayList<>();
        public float heightFactor = 1f;
        Row(float heightFactor, Key... keys) {
            this.heightFactor = heightFactor;
            for (Key k : keys) this.keys.add(k);
        }
    }

    public static final class Layout {
        public final List<Row> rows = new ArrayList<>();
        public boolean rtl;
        Layout row(Key... keys) { rows.add(new Row(1f, keys)); return this; }
        Layout row(float heightFactor, Key... keys) {
            rows.add(new Row(heightFactor, keys));
            return this;
        }
        public void addRow(Row row) { rows.add(row); }
        public float totalHeightFactor() {
            float t = 0;
            for (Row r : rows) t += r.heightFactor;
            return t;
        }
    }

    private static Key k(String label) { return new Key(label); }
    private static Key fn(String label, int action, float w) {
        return new Key(label).act(action).w(w);
    }

    private static Key deleteKey(float w) {
        Key d = fn("⌫", A_DELETE, w);
        d.repeat = true;
        return d;
    }

    private static Key goldDelete(float w) {
        Key d = deleteKey(w);
        d.gold = true;
        return d;
    }

    /** v3.0 bottom row: @؟! / 123 (or أبجد / 123 on symbol pages), comma,
     *  cursor arrows flanking a wide space bar (microphone drawn on it,
     *  long-press = voice input), dot, gold enter.
     *  @param symbolsPage 0 = letter layout, 1/2 = symbol page shown. */
    private static Key[] bottomRowV3(boolean arabic, String enterLabel,
                                     String spaceLabel, int symbolsPage) {
        Key first;
        Key num;
        if (symbolsPage == 0) {
            first = fn("\u200E@\u200E؟\u200E!", A_SYMBOLS, 1.05f).gold();
            first.alternates = new String[]{"@", "؟", "!"};
            num = fn("123", A_SYMBOLS2, 1.05f).gold();
        } else {
            first = fn(arabic ? "ابج" : "ABC", A_LETTERS, 1.05f).gold();
            num = fn("123", symbolsPage == 1 ? A_SYMBOLS2 : A_SYMBOLS, 1.05f).gold();
        }
        Key comma = k(arabic ? "،" : ",").w(0.85f);
        comma.alternates = arabic
                ? new String[]{"؛", "؟", "!", ":", "…"}
                : new String[]{";", "?", "!", ":", "'"};
        Key left = fn("‹", A_LEFT, 0.72f);
        Key space = fn(spaceLabel == null ? "" : spaceLabel, A_SPACE, 3.3f);
        space.func = false;
        Key right = fn("›", A_RIGHT, 0.72f);
        Key dot = k(".").w(0.85f);
        dot.action = A_DOT;
        Key enter = fn(enterLabel, A_ENTER, 1.55f).gold();
        enter.accent = true;
        return new Key[]{first, num, comma, left, space, right, dot, enter};
    }

    /** v3.0 Arabic layout (default): 11/11/10 in visual left-to-right
     *  order, digit hints on the top row, gold delete, v3 bottom row.
     *  Diacritics layer keeps its rows with the same bottom row. */
    public static Layout arabicRoyal(boolean numberRow, boolean diacritics,
                                     boolean emailField, String enterLabel,
                                     String spaceLabel) {
        Layout l = new Layout();
        l.rtl = false;
        if (numberRow) l.row(numberRow(true));
        if (diacritics) {
            l.row(k("َ"), k("ُ"), k("ِ"), k("ّ"), k("ْ"),
                    k("ً"), k("ٌ"), k("ٍ"), k("ٰ"), k("ـ"));
            l.row(k("أ"), k("إ"), k("آ"), k("ؤ"), k("ئ"),
                    k("ة"), k("ى"), k("ء"), k("لآ"), k("لأ").alt("لإ"));
            l.row(fn("أبجد", A_SHIFT, 1.5f).gold(), k("،"), k("؛"), k("؟"),
                    k("!"), k(":"), k("«"), k("»"), k("("), goldDelete(1.5f));
        } else {
            l.row(k("ض").hint("١").alt("١", "1"),
                    k("ص").hint("٢").alt("٢", "2"),
                    k("ث").hint("٣").alt("٣", "3"),
                    k("ق").hint("٤").alt("٤", "4", "ڨ"),
                    k("ف").hint("٥").alt("٥", "5", "ڤ"),
                    k("غ").hint("٦").alt("٦", "6"),
                    k("ع").hint("٧").alt("٧", "7", "ء"),
                    k("ه").hint("٨").alt("٨", "8", "ة"),
                    k("خ").hint("٩").alt("٩", "9"),
                    k("ح").hint("٠").alt("٠", "0"),
                    k("ج").hint("@").alt("@", "چ"));
            l.row(k("ش").alt("ٺ"),
                    k("س"),
                    k("ي").alt("ئ", "ى"),
                    k("ب").alt("پ"),
                    k("ل").hint("لا").alt("لا", "لآ", "لأ", "لإ"),
                    k("ا").hint("إ").alt("أ", "إ", "آ", "ٱ", "ء"),
                    k("ت").alt("ة"),
                    k("ن").alt("ں"),
                    k("م"),
                    k("ك").hint("گ").alt("گ"),
                    k("ط").alt("ظ"));
            l.row(k("ذ").alt("د"),
                    k("ء").alt("أ", "ؤ", "ئ"),
                    k("ؤ").alt("و"),
                    k("ر").alt("ز"),
                    k("ى").hint("ئ").alt("ي", "ئ"),
                    k("ة").alt("ه", "ۃ"),
                    k("و").alt("ؤ"),
                    k("ز").alt("ر"),
                    k("ظ").alt("ط"),
                    k("د").alt("ذ"),
                    goldDelete(1.55f));
        }
        l.row(bottomRowV3(true, enterLabel, spaceLabel, 0));
        return l;
    }

    private static Key[] numberRow(boolean arabicDigits) {
        String[] digits = arabicDigits
                ? new String[]{"١","٢","٣","٤","٥","٦","٧","٨","٩","٠"}
                : new String[]{"1","2","3","4","5","6","7","8","9","0"};
        String[] western = {"1","2","3","4","5","6","7","8","9","0"};
        Key[] row = new Key[10];
        for (int i = 0; i < 10; i++) {
            row[i] = k(digits[i]);
            if (arabicDigits) row[i].alt(western[i]);
        }
        return row;
    }

    /** Bottom row shared by letter layouts. Space is wide and carries the
     *  user's signature label (may be empty). */
    private static Key[] bottomRow(boolean arabic, boolean emailField, String enterLabel,
                                   String spaceLabel) {
        Key sym = fn(arabic ? "؟١٢٣" : "?123", A_SYMBOLS, 1.4f);
        sym.alternates = new String[]{"⚙ الإعدادات"};
        Key emoji = fn("☺", A_EMOJI, 0.9f);
        Key lang = fn(arabic ? "EN" : "عربي", A_LANG, 1.1f);
        Key space = fn(spaceLabel == null ? "" : spaceLabel, A_SPACE, 4.6f);
        space.func = false;
        Key dot = k(".").w(0.9f);
        dot.action = A_DOT;
        Key comma = k(arabic ? "،" : ",").w(0.9f);
        comma.alternates = arabic
                ? new String[]{"؛", "؟", "!", ":", "…"}
                : new String[]{";", "?", "!", ":", "'"};
        Key enter = fn(enterLabel, A_ENTER, 1.5f);
        enter.accent = true;
        if (emailField) {
            Key at = k("@").w(0.9f);
            return new Key[]{sym, emoji, lang, at, space, dot, enter};
        }
        return new Key[]{sym, emoji, lang, comma, space, dot, enter};
    }

    /** Arabic keyboard.
     *  @param layout101 false = phone layout 10/10/9 (default),
     *                   true  = computer Arabic-101 arrangement. */
    public static Layout arabic(boolean layout101, boolean numberRow, boolean diacritics,
                                boolean emailField, String enterLabel, String spaceLabel) {
        Layout l = new Layout();
        l.rtl = true;
        if (numberRow) l.row(numberRow(true));
        if (diacritics) {
            l.row(k("َ"), k("ُ"), k("ِ"), k("ّ"), k("ْ"),
                    k("ً"), k("ٌ"), k("ٍ"), k("ٰ"), k("ـ"));
            l.row(k("أ"), k("إ"), k("آ"), k("ؤ"), k("ئ"),
                    k("ة"), k("ى"), k("ء"), k("لآ"), k("لأ").alt("لإ"));
            Key back = fn("أبجد", A_SHIFT, 1.5f);
            l.row(back, k("،"), k("؛"), k("؟"), k("!"), k(":"),
                    k("«"), k("»"), k("("), deleteKey(1.5f));
        } else if (!layout101) {
            // phone layout 10/10/9; missing letters + digits on long-press
            l.row(k("ض").hint("١").alt("١", "1"),
                    k("ص").hint("٢").alt("٢", "2"),
                    k("ق").hint("٣").alt("٣", "3", "ڨ"),
                    k("ف").hint("٤").alt("٤", "4", "ڤ"),
                    k("غ").hint("٥").alt("٥", "5"),
                    k("ع").hint("٦").alt("٦", "6", "ء"),
                    k("ه").hint("٧").alt("٧", "7", "ة"),
                    k("خ").hint("٨").alt("٨", "8"),
                    k("ح").hint("٩").alt("٩", "9"),
                    k("ج").hint("٠").alt("٠", "0", "چ"));
            l.row(k("ش"),
                    k("س").alt("ش"),
                    k("ي").alt("ئ", "ى"),
                    k("ب").alt("پ"),
                    k("ل").alt("لا", "لآ", "لأ", "لإ"),
                    k("ا").alt("أ", "إ", "آ", "ٱ", "ء"),
                    k("ت").alt("ة"),
                    k("ن").alt("ں"),
                    k("م"),
                    k("ك").alt("گ"));
            Key shift = fn("◌ً", A_SHIFT, 1.5f);
            l.row(shift,
                    k("ظ").alt("ط"),
                    k("ط").alt("ظ"),
                    k("ذ").alt("د"),
                    k("د").alt("ذ"),
                    k("ز").alt("ر"),
                    k("ر").alt("ز"),
                    k("و").alt("ؤ"),
                    k("ة").alt("ه", "ۃ"),
                    k("ث").alt("ٺ"),
                    deleteKey(1.5f));
        } else {
            // Arabic-101 (computer arrangement), kept as an option
            l.row(k("ض").hint("١").alt("١"), k("ص").hint("٢").alt("٢"),
                    k("ث").hint("٣").alt("٣"), k("ق").hint("٤").alt("٤", "ڨ"),
                    k("ف").hint("٥").alt("٥", "ڤ"), k("غ").hint("٦").alt("٦"),
                    k("ع").hint("٧").alt("٧"), k("ه").hint("٨").alt("٨", "ة"),
                    k("خ").hint("٩").alt("٩"), k("ح").hint("٠").alt("٠"),
                    k("ج").alt("چ"), k("د").alt("ذ"));
            l.row(k("ش"), k("س").alt("ش"), k("ي").alt("ئ", "ى"),
                    k("ب").alt("پ"), k("ل").alt("لا", "لآ", "لأ", "لإ"),
                    k("ا").alt("أ", "إ", "آ", "ٱ"), k("ت").alt("ة"), k("ن"),
                    k("م"), k("ك").alt("گ"), k("ط").alt("ظ"));
            Key shift = fn("◌ً", A_SHIFT, 1.4f);
            l.row(shift, k("ئ"), k("ء"), k("ؤ"), k("ر").alt("ز"),
                    k("ى"), k("ة").alt("ه"), k("و").alt("ؤ"), k("ز"),
                    k("ظ").alt("ط"), deleteKey(1.4f));
        }
        l.row(bottomRow(true, emailField, enterLabel, spaceLabel));
        return l;
    }

    public static Layout english(boolean numberRow, boolean shifted, boolean caps,
                                 boolean emailField, String enterLabel, String spaceLabel) {
        Layout l = new Layout();
        if (numberRow) l.row(numberRow(false));
        boolean up = shifted || caps;
        l.row(letter("q", up, "1", "1"), letter("w", up, "2", "2"),
                letter("e", up, "3", "3", "è", "é", "ê", "ë"),
                letter("r", up, "4", "4"), letter("t", up, "5", "5"),
                letter("y", up, "6", "6", "ÿ"),
                letter("u", up, "7", "7", "ù", "ú", "û", "ü"),
                letter("i", up, "8", "8", "ì", "í", "î", "ï"),
                letter("o", up, "9", "9", "ò", "ó", "ô", "ö", "œ"),
                letter("p", up, "0", "0"));
        l.row(letter("a", up, "@", "@", "à", "á", "â", "ä", "æ"),
                letter("s", up, "#", "#", "ß", "ś"),
                letter("d", up, "$", "$"), letter("f", up, "%", "%"),
                letter("g", up, "&", "&"), letter("h", up, "-", "-"),
                letter("j", up, "+", "+"), letter("k", up, "(", "("),
                letter("l", up, ")", ")", "ł"));
        Key shift = fn(caps ? "⇪" : "⇧", A_SHIFT, 1.5f).gold();
        if (up) shift.accent = true;
        l.row(shift, letter("z", up, "*", "*", "ž"), letter("x", up, "\"", "\""),
                letter("c", up, "'", "'", "ç", "ć"), letter("v", up, ":", ":"),
                letter("b", up, ";", ";"), letter("n", up, "!", "!", "ñ"),
                letter("m", up, "?", "?"), goldDelete(1.5f));
        l.row(bottomRowV3(false, enterLabel, spaceLabel, 0));
        return l;
    }

    private static Key letter(String lower, boolean up, String hint, String... alts) {
        String shown = up ? lower.toUpperCase() : lower;
        Key key = k(shown).hint(hint);
        if (alts != null && alts.length > 0) {
            if (up) {
                String[] upAlts = new String[alts.length];
                for (int i = 0; i < alts.length; i++) upAlts[i] = alts[i].toUpperCase();
                key.alternates = upAlts;
            } else key.alternates = alts;
        }
        return key;
    }

    /** Symbol pages (v3.0): page 1 = Arabic-Indic digits, decorative
     *  marks and punctuation; page 2 = western digits, currencies,
     *  maths and brackets. Every key commits its text. */
    public static Layout symbols(boolean page2, boolean arabic, String enterLabel,
                                 String spaceLabel) {
        Layout l = new Layout();
        l.rtl = false;
        if (!page2) {
            l.row(k("١").alt("1"), k("٢").alt("2"), k("٣").alt("3"),
                    k("٤").alt("4"), k("٥").alt("5"), k("٦").alt("6"),
                    k("٧").alt("7"), k("٨").alt("8"), k("٩").alt("9"),
                    k("٠").alt("0"));
            l.row(k("۞"), k("ﷲ"), k("الله"), k("♛"), k("♥"), k("•"),
                    k("%").alt("٪"), k("«"), k("»"), k("~"));
            l.row(k("@"), k("#"), k("$").alt("﷼", "د.ك"), k("_"),
                    k("&"), k("-").alt("–", "—"), k("+"),
                    k("("), k(")"), k("/").alt("\\"));
            l.row(fn(">\\=", A_SYMBOLS2, 1.5f).gold(),
                    k("*"), k("\"").alt("“", "”"), k("'").alt("‘", "’"),
                    k(":").alt("؛"), k("؛"), k("!").alt("¡"),
                    k("؟").alt("?"), goldDelete(1.5f));
        } else {
            l.row(numberRow(false));
            l.row(k("£"), k("€").alt("¢"), k("ج.م").alt("ر.س", "د.إ", "¥", "₹"),
                    k("`"), k("√"), k("π"), k("÷"), k("×"), k("="),
                    k("|").alt("¦"));
            l.row(fn("←", A_SYMBOLS, 1.0f).gold(),
                    k("^"), k("°"), k("{"), k("}"), k("["), k("]"),
                    k("<"), k(">"), k("\\"));
            l.row(fn("\u200E؟١٢٣", A_SYMBOLS, 1.5f).gold(),
                    k("∆"), k("©"), k("®"), k("™"), k("✓"),
                    k("§"), k("¶"), goldDelete(1.5f));
        }
        l.row(bottomRowV3(arabic, enterLabel, spaceLabel, page2 ? 2 : 1));
        return l;
    }

    /** Numeric pad for number/phone fields. */
    public static Layout numeric(boolean phone, String enterLabel) {
        Layout l = new Layout();
        l.row(k("1"), k("2"), k("3"), deleteKey(1.2f));
        l.row(k("4"), k("5"), k("6"), k(phone ? "+" : "-").w(1.2f));
        l.row(k("7"), k("8"), k("9"), k(phone ? "*" : ".").w(1.2f));
        Key letters = fn("أبجد", A_LETTERS, 1.2f);
        Key zero = k("0").w(2f);
        Key extra = k(phone ? "#" : ",").w(1f);
        Key enter = fn(enterLabel, A_ENTER, 1.2f);
        enter.accent = true;
        l.row(letters, zero, extra, enter);
        return l;
    }

    /** Optional quick row above the letters (phrases / emoji / decor).
     *  Items insert their text on tap; long labels shrink to fit. */
    public static Row extraRow(List<String> items, float heightFactor) {
        List<Key> keys = new ArrayList<>();
        for (String item : items) {
            if (item == null || item.length() == 0) continue;
            Key key = k(item);
            key.smallText = true;
            // wider keys for longer phrases so text stays readable
            key.weight = item.length() <= 2 ? 1f : item.length() <= 6 ? 1.6f : 2.4f;
            keys.add(key);
        }
        Row row = new Row(heightFactor);
        row.keys.addAll(keys);
        return row;
    }
}
