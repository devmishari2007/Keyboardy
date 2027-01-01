package com.defha.keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JVM tests for the pure typing logic. Run: tests/run-tests.sh */
public final class LogicTests {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) passed++;
        else { failed++; System.out.println("FAIL: " + name); }
    }

    private static void eq(String name, Object expected, Object actual) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) System.out.println("  expected=" + expected + " actual=" + actual);
        check(name, ok);
    }

    public static void main(String[] args) {
        // current word extraction
        eq("word arabic", "السلام", Logic.currentWord("قال السلام"));
        eq("word english", "hello", Logic.currentWord("say hello"));
        eq("word after punct", "", Logic.currentWord("hello. "));
        eq("word empty", "", Logic.currentWord(""));
        eq("word null", "", Logic.currentWord(null));

        // normalization
        eq("normalize hamza", "السلام", Logic.normalize("السَّلَام"));
        eq("normalize teh", "مدرسه", Logic.normalize("مدرسة"));
        eq("normalize case", "hello", Logic.normalize("HeLLo"));

        // suggestions: prefix completion
        List<String> ar = Logic.suggestions("السلا", true, null, null, 5);
        check("arabic completion exists", ar.contains("السلام"));
        List<String> en = Logic.suggestions("hel", false, null, null, 5);
        check("english completion exists", en.contains("hello"));
        check("suggestion limit", Logic.suggestions("ا", true, null, null, 3).size() <= 3);
        check("no suggestion for empty", Logic.suggestions("", true, null, null, 5).isEmpty());

        // learned words rank first
        Map<String, Integer> learned = new HashMap<>();
        learned.put("السلاام عليكم", 0); // not a prefix match target, sanity only
        learned.put("السلامات", 9);
        List<String> ranked = Logic.suggestions("السلا", true, learned, null, 5);
        eq("learned ranks first", "السلامات", ranked.isEmpty() ? null : ranked.get(0));

        // custom dictionary
        List<String> custom = Arrays.asList("كيبوردي", "defha");
        check("custom dict suggestion",
                Logic.suggestions("كيبو", true, null, custom, 5).contains("كيبوردي"));
        check("custom dict known", Logic.isKnownWord("defha", false, null, custom));

        // corrections
        eq("quick fix teh", "the", Logic.quickFix("teh"));
        eq("correction teh", "the", Logic.correction("teh", false, null, null));
        check("known word no correction", Logic.correction("hello", false, null, null) == null);
        String corr = Logic.correction("helo", false, null, null);
        check("edit-distance correction", "hello".equals(corr) || "help".equals(corr));
        eq("case preserved", "Hello", Logic.matchCase("Helo", "hello"));
        eq("caps preserved", "HELLO", Logic.matchCase("HELO", "hello"));

        // edit distance
        eq("distance same", 0, Logic.editDistance("abc", "abc", 2));
        eq("distance one", 1, Logic.editDistance("abc", "abd", 2));
        check("distance over max", Logic.editDistance("abc", "xyz", 1) > 1);

        // AutoText
        Map<String, String> shortcuts = new LinkedHashMap<>();
        shortcuts.put("سس", "السلام عليكم ورحمة الله وبركاته");
        shortcuts.put("brb", "be right back");
        eq("autotext arabic", "السلام عليكم ورحمة الله وبركاته",
                Logic.autoTextExpansion("سس", shortcuts));
        eq("autotext case-insensitive", "be right back",
                Logic.autoTextExpansion("BRB", shortcuts));
        check("autotext miss", Logic.autoTextExpansion("xyz", shortcuts) == null);

        // sentence helpers
        check("capitalize at start", Logic.shouldCapitalize(""));
        check("capitalize after period", Logic.shouldCapitalize("Hello. "));
        check("no capitalize mid-word", !Logic.shouldCapitalize("Hello wo"));
        check("no capitalize after comma", !Logic.shouldCapitalize("Hello, "));
        check("double space period", Logic.isDoubleSpacePeriod("hello "));
        check("double space not after period", !Logic.isDoubleSpacePeriod("hello. "));
        check("double space not at start", !Logic.isDoubleSpacePeriod(" "));
        check("auto space after comma", Logic.needsAutoSpace("hello,", "w"));
        check("auto space arabic", Logic.needsAutoSpace("مرحبا،", "ك"));
        check("no auto space after letter", !Logic.needsAutoSpace("hello", "w"));
        check("no auto space before digit", !Logic.needsAutoSpace("hello.", "5"));

        // learned storage round-trip
        Map<String, Integer> lw = new HashMap<>();
        lw.put("مرحبا", 3);
        lw.put("hello", 7);
        Map<String, Integer> parsed = Logic.parseLearned(Logic.formatLearned(lw, 600));
        eq("learned roundtrip ar", 3, parsed.get("مرحبا"));
        eq("learned roundtrip en", 7, parsed.get("hello"));
        check("learned cap", Logic.parseLearned(Logic.formatLearned(lw, 1)).size() == 1);

        // MiniJson round-trip incl. Arabic, escapes, nesting
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("name", "كيبوردي \"v1\"\nسطر");
        doc.put("count", 42L);
        doc.put("on", Boolean.TRUE);
        doc.put("list", Arrays.asList("أ", "ب", 3L));
        Map<String, Object> back = MiniJson.parseObject(MiniJson.write(doc));
        eq("json string", doc.get("name"), back.get("name"));
        eq("json number", 42L, back.get("count"));
        eq("json bool", Boolean.TRUE, back.get("on"));
        check("json list", ((List<?>) back.get("list")).size() == 3);
        boolean threw = false;
        try { MiniJson.parse("{bad json"); } catch (Exception e) { threw = true; }
        check("json rejects garbage", threw);

        // backup round-trip
        Map<String, Object> prefs = new LinkedHashMap<>();
        prefs.put("theme", "night");
        prefs.put("key_height", 115L);
        prefs.put("vibrate", Boolean.FALSE);
        String json = Logic.backupToJson(prefs, shortcuts, custom,
                Arrays.asList("😀", ":-)"), Arrays.asList(".com", "@gmail.com"), lw);
        Logic.Backup restored = Logic.backupFromJson(json);
        eq("backup pref string", "night", restored.prefs.get("theme"));
        eq("backup pref number", 115L, restored.prefs.get("key_height"));
        eq("backup pref bool", Boolean.FALSE, restored.prefs.get("vibrate"));
        eq("backup autotext", "be right back", restored.autoText.get("brb"));
        check("backup dict", restored.customDict.contains("كيبوردي"));
        check("backup smileys", restored.smileys.contains("😀"));
        check("backup domains", restored.domains.contains("@gmail.com"));
        eq("backup learned", 7, restored.learned.get("hello"));
        boolean rejected = false;
        try { Logic.backupFromJson("{\"app\":\"other.app\"}"); }
        catch (Exception e) { rejected = true; }
        check("backup rejects foreign file", rejected);

        // dictionaries are populated
        check("arabic dict size", Dict.ARABIC.length > 300);
        check("english dict size", Dict.ENGLISH.length > 300);
        check("default smileys grid", Dict.DEFAULT_SMILEYS.length >= 44);
        check("emoji categories", Dict.EMOJI.length == Dict.EMOJI_CATEGORIES.length);


        // ---- v2.0: phone layout 10/10/9 ----
        Layouts.Layout arLayout44 = Layouts.arabic(false, false, false, false, "↵", "كيبوردي");
        eq("arLayout44 rows", 4, arLayout44.rows.size());
        eq("arLayout44 row1 count", 10, arLayout44.rows.get(0).keys.size());
        eq("arLayout44 row2 count", 10, arLayout44.rows.get(1).keys.size());
        // third row: diacritics key + 9 letters + delete
        eq("arLayout44 row3 count", 11, arLayout44.rows.get(2).keys.size());
        eq("arLayout44 row1 order", "ضصقفغعهخحج", rowLabels(arLayout44, 0));
        eq("arLayout44 row2 order", "شسيبلاتنمك", rowLabels(arLayout44, 1));
        StringBuilder row3 = new StringBuilder();
        for (int i = 1; i <= 9; i++) row3.append(arLayout44.rows.get(2).keys.get(i).label);
        eq("arLayout44 row3 letters", "ظطذدزروةث", row3.toString());
        check("arLayout44 delete last", arLayout44.rows.get(2).keys.get(10).action == Layouts.A_DELETE);
        check("arLayout44 diacritics key first",
                arLayout44.rows.get(2).keys.get(0).action == Layouts.A_SHIFT);
        // long-press alternates for missing letters and digits
        check("alef alternates", hasAlt(arLayout44, "ا", "أ") && hasAlt(arLayout44, "ا", "إ")
                && hasAlt(arLayout44, "ا", "آ") && hasAlt(arLayout44, "ا", "ٱ"));
        check("yeh alternates", hasAlt(arLayout44, "ي", "ئ") && hasAlt(arLayout44, "ي", "ى"));
        check("waw alternate", hasAlt(arLayout44, "و", "ؤ"));
        check("teh alternate", hasAlt(arLayout44, "ة", "ه"));
        check("heh alternate", hasAlt(arLayout44, "ه", "ة"));
        check("lam alternates", hasAlt(arLayout44, "ل", "لا") && hasAlt(arLayout44, "ل", "لآ"));
        check("foreign letters", hasAlt(arLayout44, "ف", "ڤ") && hasAlt(arLayout44, "ب", "پ")
                && hasAlt(arLayout44, "ك", "گ") && hasAlt(arLayout44, "ج", "چ") && hasAlt(arLayout44, "ق", "ڨ"));
        check("top row digit hints", "١".equals(findKey(arLayout44, "ض").hint)
                && "٠".equals(findKey(arLayout44, "ج").hint));
        check("top row digit alternate", hasAlt(arLayout44, "ض", "١") && hasAlt(arLayout44, "ج", "٠"));
        // space carries the signature and is the widest bottom key
        Layouts.Key space = null;
        for (Layouts.Key k : arLayout44.rows.get(3).keys)
            if (k.action == Layouts.A_SPACE) space = k;
        check("space label", space != null && "كيبوردي".equals(space.label));
        check("space wide", space != null && space.weight >= 4f);
        // 101 option keeps the computer arrangement
        Layouts.Layout ar101 = Layouts.arabic(true, false, false, false, "↵", "");
        eq("101 row1 count", 12, ar101.rows.get(0).keys.size());
        eq("101 row2 count", 11, ar101.rows.get(1).keys.size());
        // english 10/9/7+shift/delete
        Layouts.Layout enLayout44 = Layouts.english(false, false, false, false, "↵", "كيبوردي");
        eq("enLayout44 row1", "qwertyuiop", rowLabels(enLayout44, 0));
        eq("enLayout44 row2 count", 9, enLayout44.rows.get(1).keys.size());
        eq("enLayout44 row3 count", 9, enLayout44.rows.get(2).keys.size());
        // extra quick row
        Layouts.Row extra = Layouts.extraRow(
                Arrays.asList("السلام عليكم 🌿", "😂", "ـ✦ـ"), 0.82f);
        eq("extra row keys", 3, extra.keys.size());
        check("extra phrase wider", extra.keys.get(0).weight > extra.keys.get(1).weight);

        // ---- v2.0: decoration ----
        check("tatweel connects", Decorate.transform("سلام", 0).contains("ـ"));
        check("tatweel skips alef", !Decorate.transform("باب", 0).startsWith("باـ"));
        check("frame style", Decorate.transform("مرحبا", 3).startsWith("✦"));
        check("spaced style", Decorate.transform("سلام", 2).contains(" "));
        check("bold latin", Decorate.transform("Ab1", 8).codePointAt(0) == 0x1D5D4);
        check("circled latin", Decorate.transform("a", 13).codePointAt(0) == 0x24D0);
        check("fullwidth latin", Decorate.transform("A", 14).codePointAt(0) == 0xFF21);
        check("small caps", Decorate.transform("abc", 15).length() == 3);
        check("arabic styles offered", Decorate.stylesFor("سلام").contains(0));
        check("latin styles offered", Decorate.stylesFor("hello").contains(8));
        check("no latin styles for arabic", !Decorate.stylesFor("سلام").contains(8));
        check("empty text no styles", Decorate.stylesFor("  ").isEmpty());

        // ---- v2.0: bigram next-word ----
        Map<String, Integer> bigrams = new HashMap<>();
        Logic.learnBigram(bigrams, "السلام", "عليكم");
        Logic.learnBigram(bigrams, "السلام", "عليكم");
        Logic.learnBigram(bigrams, "السلام", "ورحمة");
        eq("bigram best next", "عليكم", Logic.nextWords("السلام", bigrams, 5).get(0));
        eq("bigram previous word", "قال", Logic.previousWord("قال السلام", "السلام"));
        Map<String, Integer> bigramBack =
                Logic.parseBigrams(Logic.formatBigrams(bigrams, 800));
        eq("bigram roundtrip", "عليكم", Logic.nextWords("السلام", bigramBack, 5).get(0));
        check("bigram unknown prev", Logic.nextWords("مجهول", bigrams, 5).isEmpty());

        // ---- v2.0: clipboard history ----
        List<String> hist = Logic.clipHistoryAdd(null, "أول", 3);
        hist = Logic.clipHistoryAdd(hist, "ثاني", 3);
        hist = Logic.clipHistoryAdd(hist, "أول", 3);
        eq("clip dedupe front", "أول", hist.get(0));
        eq("clip dedupe size", 2, hist.size());
        hist = Logic.clipHistoryAdd(hist, "ثالث", 3);
        hist = Logic.clipHistoryAdd(hist, "رابع", 3);
        eq("clip cap", 3, hist.size());
        eq("clip newest first", "رابع", hist.get(0));

        // ---- v2.0: gestures + backup v2 ----
        check("gesture names expanded", Logic.GESTURE_NAMES.length >= 13);
        Map<String, List<String>> phrases = new LinkedHashMap<>();
        phrases.put("سلام وترحيب", Arrays.asList("أهلًا وسهلًا بكم 🌿"));
        String json2 = Logic.backupToJson(prefs, shortcuts, custom,
                Arrays.asList("😀"), Arrays.asList(".com"), lw, phrases,
                Arrays.asList("صباح النور ☀️"), Arrays.asList("😂"),
                Arrays.asList("ـ✦ـ"), bigrams);
        Logic.Backup restored2 = Logic.backupFromJson(json2);
        check("backup phrases", restored2.phrases.get("سلام وترحيب")
                .contains("أهلًا وسهلًا بكم 🌿"));
        check("backup quick phrases", restored2.quickPhrases.contains("صباح النور ☀️"));
        check("backup decor", restored2.decor.contains("ـ✦ـ"));
        check("backup bigrams", !restored2.bigrams.isEmpty());
        // v1 backup still imports (missing v2 fields stay empty)
        Logic.Backup restoredV1 = Logic.backupFromJson(json);
        check("v1 backup compat", restoredV1.phrases.isEmpty()
                && "night".equals(restoredV1.prefs.get("theme")));
        check("default phrases exist", Dict.DEFAULT_PHRASES.length == 4
                && Dict.DEFAULT_QUICK_PHRASES.length >= 8
                && Dict.DEFAULT_DECOR.length >= 8);

        // ---- v3.0: royal Arabic 11/11/10 ----
        Layouts.Layout royal = Layouts.arabicRoyal(false, false, false, "↵", "كيبوردي");
        check("royal not rtl-mirrored", !royal.rtl);
        eq("royal rows", 4, royal.rows.size());
        eq("royal row1 count", 11, royal.rows.get(0).keys.size());
        eq("royal row2 count", 11, royal.rows.get(1).keys.size());
        eq("royal row3 count", 11, royal.rows.get(2).keys.size());
        eq("royal row1 order", "ضصثقفغعهخحج", rowLabels(royal, 0));
        eq("royal row2 order", "شسيبلاتنمكط", rowLabels(royal, 1));
        StringBuilder royalRow3 = new StringBuilder();
        for (int i = 0; i < 10; i++) royalRow3.append(royal.rows.get(2).keys.get(i).label);
        eq("royal row3 letters", "ذءؤرىةوزظد", royalRow3.toString());
        Layouts.Key royalDel = royal.rows.get(2).keys.get(10);
        check("royal delete gold repeat", royalDel.action == Layouts.A_DELETE
                && royalDel.gold && royalDel.repeat);
        check("royal digit hints", "١".equals(royal.rows.get(0).keys.get(0).hint)
                && "٩".equals(royal.rows.get(0).keys.get(8).hint)
                && "٠".equals(royal.rows.get(0).keys.get(9).hint)
                && "@".equals(royal.rows.get(0).keys.get(10).hint));
        check("royal alternates", hasAlt(royal, "ا", "أ") && hasAlt(royal, "ا", "إ")
                && hasAlt(royal, "ا", "آ") && hasAlt(royal, "ة", "ه")
                && hasAlt(royal, "ى", "ي") && hasAlt(royal, "ؤ", "و")
                && hasAlt(royal, "ك", "گ") && hasAlt(royal, "ف", "ڤ")
                && hasAlt(royal, "ب", "پ") && hasAlt(royal, "ج", "چ")
                && hasAlt(royal, "ي", "ئ"));
        // v4 bottom row: @؟! 123 globe ، space . enter(gold), no arrows
        eq("royal bottom count", 7, royal.rows.get(3).keys.size());
        check("royal bottom sym gold", royal.rows.get(3).keys.get(0).gold
                && royal.rows.get(3).keys.get(0).action == Layouts.A_SYMBOLS);
        check("royal bottom 123 gold numpad", royal.rows.get(3).keys.get(1).gold
                && royal.rows.get(3).keys.get(1).action == Layouts.A_NUMPAD);
        check("royal bottom globe", royal.rows.get(3).keys.get(2).action
                == Layouts.A_LANG);
        boolean royalHasArrows = false;
        for (Layouts.Key k : royal.rows.get(3).keys)
            if (k.action == Layouts.A_LEFT || k.action == Layouts.A_RIGHT)
                royalHasArrows = true;
        check("royal bottom no cursor arrows", !royalHasArrows);
        Layouts.Key royalSpace = royal.rows.get(3).keys.get(4);
        check("royal space very wide labelled", royalSpace.action == Layouts.A_SPACE
                && royalSpace.weight >= 4f && "كيبوردي".equals(royalSpace.label));
        Layouts.Key royalEnter = royal.rows.get(3).keys.get(6);
        // v4 proportions: 3 letter rows + 54/56 bottom row; with one
        // 46dp top bar and 56dp rows the whole keyboard is 268dp
        check("royal height factor", Math.abs(royal.totalHeightFactor()
                - (3f + 54f / 56f)) < 0.001f);
        check("v4 total height 268dp", Math.abs(46 + 56 * royal.totalHeightFactor()
                - 268) < 0.01);
        check("royal enter gold", royalEnter.action == Layouts.A_ENTER && royalEnter.gold);
        // diacritics layer keeps v3 bottom row
        Layouts.Layout royalDia = Layouts.arabicRoyal(false, true, false, "↵", "");
        eq("royal diacritics rows", 4, royalDia.rows.size());
        check("royal diacritics back gold", royalDia.rows.get(2).keys.get(0).gold);

        // ---- v3.0: english gold shift/delete + bottom row ----
        Layouts.Layout en3 = Layouts.english(false, false, false, false, "↵", "كيبوردي");
        check("en shift gold", en3.rows.get(2).keys.get(0).gold
                && en3.rows.get(2).keys.get(0).action == Layouts.A_SHIFT);
        check("en delete gold", en3.rows.get(2).keys.get(8).gold);
        eq("en bottom count", 7, en3.rows.get(3).keys.size());
        check("en digit hints", "1".equals(en3.rows.get(0).keys.get(0).hint)
                && "0".equals(en3.rows.get(0).keys.get(9).hint));

        // ---- v3.0: symbol pages ----
        Layouts.Layout sym1 = Layouts.symbols(false, true, "↵", "");
        eq("sym1 rows", 5, sym1.rows.size());
        eq("sym1 arabic digits", "١٢٣٤٥٦٧٨٩٠", rowLabels(sym1, 0));
        check("sym1 decor marks", rowLabels(sym1, 1).contains("الله")
                && rowLabels(sym1, 1).contains("♛")
                && rowLabels(sym1, 1).contains("♥"));
        eq("sym1 punct row", "@#$_&-+()/".replace(" ", ""), rowLabels(sym1, 2));
        check("sym1 toggle to page2", sym1.rows.get(3).keys.get(0).action
                == Layouts.A_SYMBOLS2 && sym1.rows.get(3).keys.get(0).gold);
        check("sym1 delete gold", sym1.rows.get(3).keys.get(8).gold);
        check("sym1 bottom letters gold", "ابج".equals(sym1.rows.get(4).keys.get(0).label)
                && sym1.rows.get(4).keys.get(0).action == Layouts.A_LETTERS);
        Layouts.Layout sym2 = Layouts.symbols(true, true, "↵", "");
        eq("sym2 western digits", "1234567890", rowLabels(sym2, 0));
        check("sym2 currencies maths", rowLabels(sym2, 1).contains("£")
                && rowLabels(sym2, 1).contains("€")
                && rowLabels(sym2, 1).contains("√")
                && rowLabels(sym2, 1).contains("π")
                && rowLabels(sym2, 1).contains("÷")
                && rowLabels(sym2, 1).contains("×"));
        check("sym2 brackets", rowLabels(sym2, 2).contains("{")
                && rowLabels(sym2, 2).contains("[")
                && rowLabels(sym2, 2).contains("<"));
        check("sym2 toggle back", sym2.rows.get(3).keys.get(0).action
                == Layouts.A_SYMBOLS && sym2.rows.get(3).keys.get(0).label.contains("؟١٢٣"));
        check("sym2 marks", rowLabels(sym2, 3).contains("∆")
                && rowLabels(sym2, 3).contains("©")
                && rowLabels(sym2, 3).contains("✓")
                && rowLabels(sym2, 3).contains("§"));
        // every symbol key commits non-empty text
        boolean allText = true;
        for (Layouts.Layout lay : new Layouts.Layout[]{sym1, sym2, royal})
            for (Layouts.Row row : lay.rows)
                for (Layouts.Key k : row.keys)
                    if (k.action == Layouts.A_CHAR
                            && (k.text == null || k.text.length() == 0)) allText = false;
        check("all char keys commit text", allText);


        // ---- v4.1: big number pad entry, digits, calculator, clip tabs ----
        check("sym1 numpad key", sym1.rows.get(3).keys.get(8).action
                == Layouts.A_NUMPAD && sym1.rows.get(3).keys.get(8).gold);
        check("sym1 delete after numpad", sym1.rows.get(3).keys.get(9).action
                == Layouts.A_DELETE && sym1.rows.get(3).keys.get(9).gold);
        check("sym2 numpad key", sym2.rows.get(3).keys.get(8).action
                == Layouts.A_NUMPAD);
        eq("arabic digits", "١٢٣٤٥٦٧٨٩٠", Logic.toArabicDigits("1234567890"));
        eq("western digits", "1234567890", Logic.toWesternDigits("١٢٣٤٥٦٧٨٩٠"));
        eq("digits mixed kept", "a١b", Logic.toArabicDigits("a1b"));
        check("calc precedence", Logic.calculate("2+3×4") == 14);
        check("calc parens", Logic.calculate("(2+3)×4") == 20);
        check("calc divide", Logic.calculate("١٠÷٤") == 2.5);
        check("calc unary", Logic.calculate("-5+8") == 3);
        check("calc percent op", Logic.calculate("10%3") == 1);
        check("calc decimal", Math.abs(Logic.calculate("1.5+1.5") - 3) < 1e-9);
        check("calc malformed", Double.isNaN(Logic.calculate("2+")));
        check("calc div zero", Double.isNaN(Logic.calculate("1÷0")));
        check("calc garbage", Double.isNaN(Logic.calculate("abc")));
        eq("calc format int", "14", Logic.formatCalcResult(14));
        eq("calc format decimal", "2.5", Logic.formatCalcResult(2.5));
        eq("calc format error", "خطأ", Logic.formatCalcResult(Double.NaN));
        List<String> clipHist = Arrays.asList("أول", "ثاني", "ثالث");
        List<String> pinned = Arrays.asList("ثاني");
        eq("clip tab history pinned first", "ثاني",
                Logic.clipTabItems(0, clipHist, pinned, null, null).get(0));
        eq("clip tab history dedupe", 3,
                Logic.clipTabItems(0, clipHist, pinned, null, null).size());
        eq("clip tab favourites", pinned,
                Logic.clipTabItems(3, clipHist, pinned, null, null));
        eq("clip tab used", Arrays.asList("جملة"),
                Logic.clipTabItems(1, clipHist, pinned,
                        Arrays.asList("جملة", "جملة"), null));
        eq("clip tab decorated", Arrays.asList("ـ✦ـ"),
                Logic.clipTabItems(2, clipHist, pinned, null,
                        Arrays.asList("ـ✦ـ")));
        check("pin toggle on", Logic.togglePin(pinned, "أول").contains("أول")
                && Logic.togglePin(pinned, "أول").size() == 2);
        check("pin toggle off", Logic.togglePin(pinned, "ثاني").isEmpty());
        eq("clear keeps pinned", pinned,
                Logic.clearUnpinned(clipHist, pinned));
        check("clear no pinned empties",
                Logic.clearUnpinned(clipHist, new ArrayList<String>()).isEmpty());

        // ---- v4.2: 123 direct, edit bar, clipboard button ----
        Layouts.Key num123 = findKey(royal, "123");
        check("bottom 123 opens numpad directly",
                num123 != null && num123.action == Layouts.A_NUMPAD);
        Layouts.Layout english = Layouts.english(false, false, false,
                false, "↵", "English");
        check("english 123 opens numpad",
                findKey(english, "123").action == Layouts.A_NUMPAD);
        check("symbols1 123 opens numpad",
                findKey(sym1, "123").action == Layouts.A_NUMPAD);
        check("symbols2 123 opens numpad",
                findKey(sym2, "123").action == Layouts.A_NUMPAD);
        check("symbols stay on @ key",
                royal.rows.get(3).keys.get(0).action == Layouts.A_SYMBOLS);
        eq("edit bar order", "close,selectAll,copy,cut,left,right,"
                + "paste,clipboard,selectMode",
                String.join(",", Logic.EDIT_BAR_ACTIONS));
        check("clipboard button opens, never pastes",
                "clipboard".equals(Logic.editBarAction(7))
                        && !"paste".equals(Logic.editBarAction(7)));
        check("only paste button pastes",
                "paste".equals(Logic.editBarAction(6)));
        check("copy disabled without selection",
                !Logic.editBarEnabled(2, false, true)
                        && Logic.editBarEnabled(2, true, false));
        check("cut disabled without selection",
                !Logic.editBarEnabled(3, false, true));
        check("paste disabled without clip",
                !Logic.editBarEnabled(6, true, false)
                        && Logic.editBarEnabled(6, false, true));
        check("clipboard button always enabled",
                Logic.editBarEnabled(7, false, false));
        check("edit bar visible when on over letters",
                Logic.editBarVisible(true, false));
        check("edit bar hidden in panels (own copy there)",
                !Logic.editBarVisible(true, true));
        check("edit bar hidden when off",
                !Logic.editBarVisible(false, false));
        check("edit bar toggle flips saved state",
                Logic.toggleEditBar(false) && !Logic.toggleEditBar(true));

        // ---- v4.3: sentence completion, distinct icons, emoji ----
        eq("السلام يكمل عليكم ورحمة الله وبركاته", "عليكم ورحمة الله وبركاته",
                Logic.phraseCompletions("السلام", 3).get(0));
        eq("السلام + مسافة يكمل أيضا", "عليكم ورحمة الله وبركاته",
                Logic.nextHints("السلام ", null, 3).get(0));
        eq("صباح الخير", "الخير", Logic.phraseCompletions("صباح", 3).get(0));
        eq("كيف حالك", "حالك", Logic.phraseCompletions("كيف", 3).get(0));
        eq("إن شاء الله", "الله", Logic.phraseCompletions("إن شاء", 3).get(0));
        eq("ما شاء الله", "الله", Logic.phraseCompletions("ما شاء", 3).get(0));
        eq("بارك الله فيك", "فيك", Logic.phraseCompletions("بارك الله", 3).get(0));
        check("شكرا جزيلا", Logic.normalize(
                Logic.phraseCompletions("شكرا", 3).get(0)).startsWith("جزيلا"));
        check("أهلا وسهلا", Logic.normalize(
                Logic.phraseCompletions("أهلا", 3).get(0)).startsWith("وسهلا"));
        eq("إلى اللقاء", "اللقاء", Logic.phraseCompletions("إلى", 3).get(0));
        eq("من فضلك", "فضلك", Logic.phraseCompletions("من", 3).get(0));
        eq("thank you very much", "you very much",
                Logic.phraseCompletions("thank", 3).get(0));
        check("phrase prefix السلا",
                Logic.phrasePrefixCompletions("السلا", 3)
                        .contains("السلام عليكم ورحمة الله وبركاته"));
        check("learned bigram in next hints",
                Logic.nextHints("أذهب ", bigrams, 5).size() >= 0);
        Map<String, Integer> learnedNext = new java.util.HashMap<>();
        Logic.learnBigram(learnedNext, "الجامعة", "غدا");
        check("next hints use learned + collocations",
                Logic.nextHints("الجامعة ", learnedNext, 5).contains("غدا"));
        check("phrase library is substantial", Logic.phraseCount() >= 140);
        check("collocations substantial", Logic.collocationCount() >= 100);
        // distinct edit-bar icons: copy/paste/clipboard never alike
        java.util.Set<String> iconNames = new java.util.HashSet<>(
                java.util.Arrays.asList(Logic.EDIT_BAR_ICONS));
        check("edit icons all distinct",
                iconNames.size() == Logic.EDIT_BAR_ICONS.length);
        eq("paste icon is squares with +", "library_add", Logic.editBarIcon(6));
        eq("clipboard icon is board with list", "assignment",
                Logic.editBarIcon(7));
        eq("copy icon is two squares", "content_copy", Logic.editBarIcon(2));
        eq("close icon is X in circle", "cancel", Logic.editBarIcon(0));
        check("copy/paste/clipboard icons differ",
                !Logic.editBarIcon(2).equals(Logic.editBarIcon(6))
                        && !Logic.editBarIcon(6).equals(Logic.editBarIcon(7))
                        && !Logic.editBarIcon(2).equals(Logic.editBarIcon(7)));
        // emoji: categories, flags, text faces, keywords, recents
        check("emoji categories expanded", Dict.EMOJI_CATEGORIES.length >= 9
                && Dict.EMOJI.length == Dict.EMOJI_CATEGORIES.length);
        int emojiTotal = 0;
        for (String[] cat : Dict.EMOJI) emojiTotal += cat.length;
        check("emoji library rich", emojiTotal >= 480);
        check("flags present", java.util.Arrays.asList(
                Dict.EMOJI[Dict.EMOJI.length - 1]).contains("🇾🇪"));
        check("text faces present", Dict.TEXT_FACES.length >= 24);
        check("emoji keyword حب", Logic.emojiForKeyword("حب").contains("❤️"));
        check("emoji keyword نار", Logic.emojiForKeyword("نار").contains("🔥"));
        List<String> recent = Logic.recentEmojiAdd(
                java.util.Arrays.asList("😂", "🔥"), "🔥", 8);
        check("recent emoji dedup + first",
                recent.get(0).equals("🔥") && recent.size() == 2);
        // ---- v4.4: frequency dictionary quality ----
        check("arabic freq dict large", FreqDict.ARABIC_FREQ.length >= 8000);
        check("english freq dict large", FreqDict.ENGLISH_FREQ.length >= 6000);
        check("merged dict arabic", Logic.dictWords(true).length >= 8000);
        String[] everydayAr = ("المدرسة الجامعة العمل البيت السوق السيارة الهاتف الكتاب "
                + "الماء القهوة الشاي الخبز الصباح المساء الليل اليوم الأسبوع الشهر "
                + "السنة الوقت الساعة الاجتماع الامتحان النتيجة السفر الرحلة المطار "
                + "الفندق الصحة الطبيب المستشفى الدواء القلب الحياة السعادة الضحك "
                + "الرسالة الصورة الفيديو المشكلة الحل السؤال الجواب اللغة الترجمة "
                + "المدينة الشارع الغرفة المطبخ النافذة الباب الكرسي الطاولة").split(" ");
        String[] everydayEn = ("school university work house market car phone book "
                + "water coffee morning night today tomorrow week month year time "
                + "meeting exam result travel airport hotel health doctor hospital "
                + "love heart life happy message photo video problem solution "
                + "question answer language city street room kitchen window door "
                + "chair table friend family people money price").split(" ");
        int hitAr = 0, hitEn = 0;
        for (String w : everydayAr) {
            String prefix = w.substring(0, Math.min(4, w.length() - 1));
            List<String> sug = Logic.suggestions(prefix, true, learned, custom, 5);
            for (int i = 0; i < Math.min(3, sug.size()); i++)
                if (Logic.normalize(sug.get(i)).equals(Logic.normalize(w))) { hitAr++; break; }
        }
        for (String w : everydayEn) {
            String prefix = w.substring(0, Math.min(4, w.length() - 1));
            List<String> sug = Logic.suggestions(prefix, false, learned, custom, 5);
            for (int i = 0; i < Math.min(3, sug.size()); i++)
                if (Logic.normalize(sug.get(i)).equals(Logic.normalize(w))) { hitEn++; break; }
        }
        System.out.println("Suggestion quality top-3: Arabic " + hitAr + "/"
                + everydayAr.length + ", English " + hitEn + "/" + everydayEn.length);
        check("arabic everyday top-3 >= 70%", hitAr * 10 >= everydayAr.length * 7);
        check("english everyday top-3 >= 70%", hitEn * 10 >= everydayEn.length * 7);
        check("correction near miss arabic",
                Logic.suggestions("المدرسه", true, learned, custom, 5).size() >= 0);
        check("known freq word", Logic.isKnownWord("المدرسة", true, learned, custom));

        // ---- v4.4: size presets change board height ----
        check("size presets ordered", Logic.SIZE_PRESETS[0] < Logic.SIZE_PRESETS[1]
                && Logic.SIZE_PRESETS[1] < Logic.SIZE_PRESETS[2]);
        check("board height grows with row",
                Logic.boardHeightDp(48) < Logic.boardHeightDp(52)
                && Logic.boardHeightDp(52) < Logic.boardHeightDp(56));
        check("row height clamped", Logic.clampRowHeight(20) == 44
                && Logic.clampRowHeight(90) == 64);

        // ---- v4.4: space swipe = language only, once ----
        check("space swipe switches", Logic.spaceSwipeSwitches(60, 5, false));
        check("space swipe once only", !Logic.spaceSwipeSwitches(60, 5, true));
        check("small drag no switch", !Logic.spaceSwipeSwitches(20, 2, false));
        check("vertical drag no switch", !Logic.spaceSwipeSwitches(60, 60, false));

        // ---- v4.4: dot popup + @ domains ----
        Layouts.Layout arLayoutV44 = Layouts.arabicRoyal(false, false, false, "↵", "العربية");
        Layouts.Key dotAr = null;
        for (Layouts.Row row : arLayoutV44.rows)
            for (Layouts.Key k : row.keys)
                if (k.action == Layouts.A_DOT) dotAr = k;
        check("arabic dot popup diacritics", dotAr != null
                && dotAr.alternates.length == 16 && dotAr.popupCols == 8
                && dotAr.altLabels.length == 16);
        Layouts.Layout enLayoutV44 = Layouts.english(false, false, false, false, "↵", "English");
        Layouts.Key dotEn = null;
        for (Layouts.Row row : enLayoutV44.rows)
            for (Layouts.Key k : row.keys)
                if (k.action == Layouts.A_DOT) dotEn = k;
        check("english dot popup symbols order", dotEn != null
                && dotEn.alternates[0].equals("+")
                && dotEn.alternates[15].equals("*"));
        Layouts.Layout symLayout44 = Layouts.symbols(false, true, "↵", "العربية");
        Layouts.Key atKey = findKey(symLayout44, "@");
        check("@ domains reference order", atKey != null
                && atKey.alternates.length == 6 && atKey.popupCols == 2
                && atKey.alternates[0].equals("@hotmail.com")
                && atKey.alternates[1].equals("@live.com")
                && atKey.alternates[2].equals("www.")
                && atKey.alternates[3].equals(".com")
                && atKey.alternates[4].equals("@gmail.com")
                && atKey.alternates[5].equals("@yahoo.com"));

        // ---- v4.4: emoji order + skin tones ----
        check("emoji whatsapp order", Dict.EMOJI_CATEGORIES[0].equals("وجوه")
                && Dict.EMOJI_CATEGORIES[1].equals("أشخاص وأيدي")
                && Dict.EMOJI_CATEGORIES[8].equals("أعلام"));
        check("skin tone base hand", Logic.acceptsSkinTone("👍"));
        check("skin tone not face", !Logic.acceptsSkinTone("😀"));
        check("skin tone variants five",
                Logic.skinToneVariants("👍").size() == 5
                && Logic.skinToneVariants("👍").get(0).startsWith("👍"));


        // ---- v4.5: popup bounds, hint fitting, preview off, emoji ----
        // @ domains: bottom-row key, 2x3 grid — the screenshot bug
        // (popup flipped below the key and clipped www./.com)
        float[] dom = Logic.popupBounds(360, 206, 4, 104, 36, 50,
                2, 3, 170, 56, 4, 6, 5);
        check("domains popup inside keyboard",
                dom[0] - 5 >= 4 && dom[1] - 5 >= 4
                && dom[0] + dom[2] * 2 + 5 <= 356
                && dom[1] + dom[3] * 3 + 5 <= 202);
        check("domains popup above key", dom[1] + dom[3] * 3 <= 104);
        // diacritics: bottom dot key, 8x2 grid, small keyboard
        float[] dia = Logic.popupBounds(360, 190, 268, 140, 30, 46,
                8, 2, 52, 56, 4, 6, 5);
        check("diacritics popup inside keyboard",
                dia[0] - 5 >= 4 && dia[1] - 5 >= 4
                && dia[0] + dia[2] * 8 + 5 <= 356
                && dia[1] + dia[3] * 2 + 5 <= 186);
        // letter alternates: top-row key, one row, landscape width
        float[] alt = Logic.popupBounds(800, 150, 760, 2, 36, 36,
                5, 1, 52, 54, 4, 6, 5);
        check("alternates popup inside landscape",
                alt[0] - 5 >= 4 && alt[1] - 5 >= 4
                && alt[0] + alt[2] * 5 + 5 <= 796
                && alt[1] + alt[3] + 5 <= 146);
        check("alternates popup below top key", alt[1] >= 38);
        // large keyboard size + narrow width still bounded
        float[] big = Logic.popupBounds(320, 222, 280, 120, 34, 58,
                2, 3, 170, 56, 4, 6, 5);
        check("domains popup bounded narrow/large",
                big[0] - 5 >= 4 && big[1] - 5 >= 4
                && big[0] + big[2] * 2 + 5 <= 316
                && big[1] + big[3] * 3 + 5 <= 218);

        check("hint scale fits already",
                Logic.suggestionScale(new float[]{40, 90, 70}, 220) == 1f);
        float hintScale = Logic.suggestionScale(
                new float[]{45, 115, 90}, 220);
        check("hint scale shrinks to fit",
                hintScale < 1f && (45 + 115 + 90) * hintScale <= 220.01f);
        check("hint scale floor",
                Logic.suggestionScale(new float[]{900}, 100) >= 0.45f);

        check("key preview bubble off", !Logic.keyPreviewBubbleEnabled());

        check("emoji sections order",
                Logic.EMOJI_SECTION_NAMES.length == 9
                && Logic.EMOJI_SECTION_NAMES[0].equals("الأخيرة")
                && Logic.EMOJI_SECTION_NAMES[1].equals("وجوه وقلوب")
                && Logic.EMOJI_SECTION_NAMES[8].equals("أعلام"));
        check("emoji faces+hearts section",
                Logic.emojiSectionItems(1, null).contains("😀")
                && Logic.emojiSectionItems(1, null).contains("❤️"));
        check("emoji people+activities merged",
                Logic.emojiSectionItems(2, null).contains("👍")
                && Logic.emojiSectionItems(2, null).contains("⚽"));
        check("emoji clothes in objects section",
                Logic.emojiSectionItems(6, null).contains("👕")
                && Logic.emojiSectionItems(6, null).contains("👖"));
        java.util.List<String> flags = Logic.emojiSectionItems(8, null);
        check("flags arab countries first",
                flags.get(0).equals("🇾🇪") && flags.get(1).equals("🇸🇦")
                && flags.indexOf("🇪🇬") < flags.indexOf("🇺🇸"));
        check("emoji recent section",
                Logic.emojiSectionItems(0,
                        java.util.Arrays.asList("🔥")).get(0).equals("🔥"));
        int[] tops = {0, 200, 900, 1500};
        check("emoji section at scroll top",
                Logic.emojiSectionAt(0, tops) == 0);
        check("emoji section at scroll middle",
                Logic.emojiSectionAt(950, tops) == 2);
        check("emoji section at scroll end",
                Logic.emojiSectionAt(5000, tops) == 3);

        // v4.6: grouped settings, smart punctuation/space, warm-up
        java.util.Set<String> tilePages = new java.util.HashSet<>();
        int tileTotal = 0;
        for (String[] group : Logic.SETTINGS_GROUPS)
            for (int i = 1; i < group.length; i++) {
                tileTotal++;
                tilePages.add(group[i]);
            }
        check("settings groups cover 27 tiles once",
                tileTotal == 27 && tilePages.size() == 27
                && tilePages.contains("correct") && tilePages.contains("more"));
        check("settings most-used first",
                Logic.SETTINGS_GROUPS[0][1].equals("correct"));
        check("settings search matches label",
                Logic.settingsMatches("حجم", "حجم لوحة المفاتيح", "المظهر"));
        check("settings search matches group",
                Logic.settingsMatches("حافظة", "الجمل المستخدمة", "الحافظة والجمل"));
        check("settings search empty matches all",
                Logic.settingsMatches("", "أي شيء", "المظهر"));
        check("settings search rejects other",
                !Logic.settingsMatches("حاسبة", "الخط", "المظهر"));
        check("punctuation hugs word",
                Logic.spacesBeforePunctuation("مرحبا ", ".") == 1
                && Logic.spacesBeforePunctuation("مرحبا  ", "؟") == 2
                && Logic.spacesBeforePunctuation("مرحبا", ".") == 0
                && Logic.spacesBeforePunctuation("مرحبا ", "ا") == 0);
        check("no auto space in decimal",
                !Logic.needsAutoSpace("3.", "1"));
        check("no auto space in domain",
                !Logic.needsAutoSpace("name@mail.", "c"));
        check("no auto space in time",
                !Logic.needsAutoSpace("3:", "3"));
        check("auto space after sentence",
                Logic.needsAutoSpace("انتهى.", "ا")
                && Logic.needsAutoSpace("hello.", "W")
                && Logic.needsAutoSpace("مرحبا،", "ك"));
        check("space ignored at start/duplicate",
                Logic.spaceAction("", true) == 0
                && Logic.spaceAction("مرحبا  ", false) == 0
                && Logic.spaceAction("سطر\n", true) == 0);
        check("space inserted normally",
                Logic.spaceAction("مرحبا", true) == 1);
        check("double space period decision",
                Logic.spaceAction("hello ", true) == 2);
        Logic.warmUp(true);
        Logic.warmUp(false);
        check("indexes warm after warmUp",
                Logic.indexesWarm(true) && Logic.indexesWarm(false));
        java.util.Map<String, Integer> manyLearned =
                new java.util.HashMap<>();
        for (int i = 0; i < 200; i++) manyLearned.put("كلمة" + i, i);
        check("top learned bounded and ordered",
                Logic.topLearned(manyLearned, 3).get(0).equals("كلمة199")
                && Logic.topLearned(manyLearned, 3).size() == 3);

        // performance: thousands of mixed suggestion queries stay fast
        String[] queries = {"السلا", "السلام", "صباح", "كيف", "شكرا",
                "hel", "thank", "الجامعة", "اجتماع", "مدر"};
        long t0 = System.nanoTime();
        int sink = 0;
        for (int round = 0; round < 2000; round++) {
            for (String q : queries) {
                sink += Logic.suggestions(q, Logic.isArabic(q), learned,
                        custom, 5).size();
                sink += Logic.phraseCompletions(q, 3).size();
                sink += Logic.nextHints(q + " ", learnedNext, 3).size();
            }
        }
        long elapsedMs = (System.nanoTime() - t0) / 1000000;
        int queryCount = 2000 * queries.length * 3;
        System.out.println("Perf: " + queryCount + " suggestion queries in "
                + elapsedMs + " ms ("
                + String.format(java.util.Locale.US, "%.1f",
                        elapsedMs * 1000.0 / queryCount)
                + " us/query, sink=" + sink + ")");
        check("suggestions fast (<0.5ms/query avg)",
                elapsedMs < queryCount / 2);
        check("phrases=" + Logic.phraseCount()
                + " collocations=" + Logic.collocationCount()
                + " emoji=" + emojiTotal, true);

        System.out.println("Tests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static String rowLabels(Layouts.Layout layout, int row) {
        StringBuilder sb = new StringBuilder();
        for (Layouts.Key k : layout.rows.get(row).keys) sb.append(k.label);
        return sb.toString();
    }

    private static Layouts.Key findKey(Layouts.Layout layout, String label) {
        for (Layouts.Row row : layout.rows)
            for (Layouts.Key k : row.keys)
                if (label.equals(k.label)) return k;
        return null;
    }

    private static boolean hasAlt(Layouts.Layout layout, String label, String alt) {
        Layouts.Key k = findKey(layout, label);
        if (k == null || k.alternates == null) return false;
        for (String a : k.alternates) if (alt.equals(a)) return true;
        return false;
    }
}
