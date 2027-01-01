package com.defha.keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure typing logic (no Android dependencies) so it can be JVM-tested:
 *  suggestions, corrections, AutoText, quick fixes, backup format. */
public final class Logic {
    private Logic() {}

    /** Gesture actions (index = stored value). */
    public static final String[] GESTURE_NAMES = {
        "لا شيء", "تبديل اللغة", "حذف كلمة", "إخفاء الكيبورد", "الرموز", "الإيموجي",
        "الإعدادات", "لصق من الحافظة", "أخذ أول اقتراح", "حروف كبيرة / تشكيل",
        "العبارات المزخرفة", "زخرفة آخر كلمة", "لوحة الحافظة"
    };
    public static final int G_NONE = 0, G_LANG = 1, G_DELETE_WORD = 2, G_HIDE = 3,
            G_SYMBOLS = 4, G_EMOJI = 5, G_SETTINGS = 6, G_PASTE = 7,
            G_FIRST_SUGGESTION = 8, G_CAPS = 9, G_PHRASES = 10, G_DECORATE = 11,
            G_CLIPBOARD = 12;

    // v4.4: built-in everyday words first (greetings/phrases the user
    // actually types), then the FrequencyWords frequency list
    // (OpenSubtitles 2018, CC BY-SA 4.0 — see FreqDict/NOTICE.md),
    // de-duplicated by normalized form. Order = rank.
    private static String[] dictArabic;
    private static String[] dictEnglish;
    private static String[] normArabic;
    private static String[] normEnglish;

    public static String[] dictWords(boolean arabic) {
        if (arabic && dictArabic != null) return dictArabic;
        if (!arabic && dictEnglish != null) return dictEnglish;
        String[] head = arabic ? Dict.ARABIC : Dict.ENGLISH;
        String[] freq = arabic ? FreqDict.ARABIC_FREQ : FreqDict.ENGLISH_FREQ;
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<String> out = new ArrayList<>(head.length + freq.length);
        for (String w : head) if (seen.add(normalize(w))) out.add(w);
        for (String w : freq) if (seen.add(normalize(w))) out.add(w);
        String[] arr = out.toArray(new String[0]);
        if (arabic) dictArabic = arr; else dictEnglish = arr;
        return arr;
    }

    private static String[] normalizedDict(boolean arabic) {
        if (arabic) {
            if (normArabic == null) normArabic = normalizeAll(dictWords(true));
            return normArabic;
        }
        if (normEnglish == null) normEnglish = normalizeAll(dictWords(false));
        return normEnglish;
    }

    private static String[] normalizeAll(String[] words) {
        String[] out = new String[words.length];
        for (int i = 0; i < words.length; i++) out[i] = normalize(words[i]);
        return out;
    }

    // v4.3: prefix index over the built-in dictionaries, built once.
    // A suggestion query is one map lookup instead of a dictionary scan,
    // so the strip answers in well under a millisecond per keystroke.
    private static Map<String, List<Integer>> prefixArabic;
    private static Map<String, List<Integer>> prefixEnglish;
    private static Map<Character, List<Integer>> firstArabic;
    private static Map<Character, List<Integer>> firstEnglish;
    private static java.util.Set<String> knownArabic;
    private static java.util.Set<String> knownEnglish;

    private static Map<String, List<Integer>> prefixIndex(boolean arabic) {
        if (arabic && prefixArabic != null) return prefixArabic;
        if (!arabic && prefixEnglish != null) return prefixEnglish;
        String[] ndict = normalizedDict(arabic);
        Map<String, List<Integer>> index = new HashMap<>();
        Map<Character, List<Integer>> first = new HashMap<>();
        java.util.Set<String> known = new java.util.HashSet<>();
        for (int i = 0; i < ndict.length; i++) {
            String nw = ndict[i];
            if (nw.length() == 0) continue;
            known.add(nw);
            List<Integer> byFirst = first.get(nw.charAt(0));
            if (byFirst == null) { byFirst = new ArrayList<>(); first.put(nw.charAt(0), byFirst); }
            byFirst.add(i);
            for (int len = 1; len <= nw.length(); len++) {
                String prefix = nw.substring(0, len);
                List<Integer> hits = index.get(prefix);
                if (hits == null) { hits = new ArrayList<>(); index.put(prefix, hits); }
                if (hits.size() < 40) hits.add(i); // dictionary order = rank
            }
        }
        if (arabic) { prefixArabic = index; firstArabic = first; knownArabic = known; }
        else { prefixEnglish = index; firstEnglish = first; knownEnglish = known; }
        return index;
    }

    private static char normalizeChar(char c) {
        switch (c) {
            case 'أ': case 'إ': case 'آ': case 'ٱ': return 'ا';
            case 'ؤ': return 'و';
            case 'ئ': case 'ى': return 'ي';
            case 'ة': return 'ه';
            default: return Character.toLowerCase(c);
        }
    }

    // ---------- word helpers ----------

    public static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '\'' || c == 'ـ'
                || (c >= 'ً' && c <= 'ٟ') || c == 'ٰ';
    }

    /** The word immediately before the cursor in {@code before} (may be ""). */
    public static String currentWord(String before) {
        if (before == null) return "";
        int end = before.length();
        int start = end;
        while (start > 0 && isWordChar(before.charAt(start - 1))) start--;
        return before.substring(start, end);
    }

    public static boolean isArabic(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '؀' && c <= 'ۿ') return true;
        }
        return false;
    }

    /** Strip Arabic diacritics/tatweel and unify letter forms for matching. */
    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'ً' && c <= 'ٟ') || c == 'ٰ' || c == 'ـ') continue;
            switch (c) {
                case 'أ': case 'إ': case 'آ': case 'ٱ': c = 'ا'; break;
                case 'ؤ': c = 'و'; break;
                case 'ئ': c = 'ي'; break;
                case 'ة': c = 'ه'; break;
                case 'ى': c = 'ي'; break;
                default: break;
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    // ---------- suggestions ----------

    /**
     * Ranked completions/corrections for {@code typed}.
     * Sources, best first: learned words, custom dictionary, built-in dictionary.
     * Prefix matches rank above edit-distance corrections.
     */
    public static List<String> suggestions(String typed, boolean arabic,
                                           Map<String, Integer> learned,
                                           List<String> custom, int limit) {
        List<String> out = new ArrayList<>();
        if (typed == null || typed.length() == 0 || limit <= 0) return out;
        String norm = normalize(typed);
        if (norm.length() == 0) return out;

        // score: lower is better
        Map<String, Double> scored = new LinkedHashMap<>();
        if (learned != null) {
            for (Map.Entry<String, Integer> e : learned.entrySet()) {
                String w = e.getKey();
                if (w == null || w.equals(typed) || w.length() == 0) continue;
                if (normalizeChar(w.charAt(0)) != norm.charAt(0)) continue;
                String nw = normalize(w);
                if (nw.startsWith(norm) && nw.length() > norm.length()) {
                    double score = 0.0 - Math.min(0.9, e.getValue() * 0.05) + nw.length() * 0.001;
                    putMin(scored, w, score);
                }
            }
        }
        if (custom != null) {
            for (String w : custom) {
                if (w == null || w.equals(typed) || w.length() == 0) continue;
                if (normalizeChar(w.charAt(0)) != norm.charAt(0)) continue;
                String nw = normalize(w);
                if (nw.startsWith(norm) && nw.length() > norm.length())
                    putMin(scored, w, 1.0 + nw.length() * 0.001);
            }
        }
        String[] dict = dictWords(arabic);
        String[] ndict = normalizedDict(arabic);
        List<Integer> hits = prefixIndex(arabic).get(norm);
        if (hits != null) {
            for (int i : hits) {
                String w = dict[i];
                if (w.equals(typed)) continue;
                String nw = ndict[i];
                if (nw.length() > norm.length())
                    putMin(scored, w, 2.0 + Math.log10(i + 10) * 0.05 + nw.length() * 0.001);
            }
        }
        // corrections (only when the typed word is not itself a known word)
        if (!isKnownWord(typed, arabic, learned, custom) && norm.length() >= 3) {
            addDictCorrections(scored, norm, arabic, 3.0);
            if (custom != null) addCorrections(scored, norm, custom, 2.8);
            if (learned != null)
                addCorrections(scored, norm, learned.keySet(), 2.6);
        }
        // bounded selection: only the first `limit` ranks are ever
        // shown, so never sort hundreds of correction candidates
        List<Map.Entry<String, Double>> entries = new ArrayList<>(scored.entrySet());
        int take = Math.min(limit, entries.size());
        for (int i = 0; i < take; i++) {
            int best = i;
            for (int j = i + 1; j < entries.size(); j++) {
                int c = Double.compare(entries.get(j).getValue(),
                        entries.get(best).getValue());
                if (c < 0 || (c == 0 && entries.get(j).getKey()
                        .compareTo(entries.get(best).getKey()) < 0)) best = j;
            }
            if (best != i) Collections.swap(entries, i, best);
            out.add(matchCase(typed, entries.get(i).getKey()));
        }
        return out;
    }

    private static void putMin(Map<String, Double> map, String key, double score) {
        Double old = map.get(key);
        if (old == null || score < old) map.put(key, score);
    }

    /** Dictionary corrections from the first-letter index only. */
    private static void addDictCorrections(Map<String, Double> scored,
                                           String normTyped, boolean arabic,
                                           double base) {
        prefixIndex(arabic); // builds first-letter index too
        Map<Character, List<Integer>> first = arabic ? firstArabic : firstEnglish;
        List<Integer> candidates = first.get(normTyped.charAt(0));
        if (candidates == null) return;
        String[] dict = dictWords(arabic);
        String[] ndict = normalizedDict(arabic);
        int maxDist = normTyped.length() <= 4 ? 1 : 2;
        for (int i : candidates) {
            String nw = ndict[i];
            if (Math.abs(nw.length() - normTyped.length()) > maxDist) continue;
            if (nw.equals(normTyped)) continue;
            int d = editDistance(normTyped, nw, maxDist);
            if (d <= maxDist)
                putMin(scored, dict[i], base + d * 0.1 + nw.length() * 0.001);
        }
    }

    private static void addCorrections(Map<String, Double> scored, String normTyped,
                                       Iterable<String> words, double base) {
        int maxDist = normTyped.length() <= 4 ? 1 : 2;
        for (String w : words) {
            if (w == null || w.length() == 0) continue;
            // cheap rejects before allocating a normalized copy
            if (Math.abs(w.length() - normTyped.length()) > maxDist + 2) continue;
            if (normalizeChar(w.charAt(0)) != normTyped.charAt(0)) continue;
            String nw = normalize(w);
            if (Math.abs(nw.length() - normTyped.length()) > maxDist) continue;
            if (nw.equals(normTyped)) continue;
            int d = editDistance(normTyped, nw, maxDist);
            if (d <= maxDist) putMin(scored, w, base + d * 0.1 + nw.length() * 0.001);
        }
    }

    public static boolean isKnownWord(String word, boolean arabic,
                                      Map<String, Integer> learned, List<String> custom) {
        if (word == null || word.length() == 0) return true;
        String nw = normalize(word);
        if (learned != null && learned.containsKey(word)) return true;
        if (learned != null) {
            for (String w : learned.keySet())
                if (w != null && w.length() == word.length()
                        && normalize(w).equals(nw)) return true;
        }
        if (custom != null) {
            for (String w : custom)
                if (w != null && w.length() == word.length()
                        && normalize(w).equals(nw)) return true;
        }
        prefixIndex(arabic);
        return (arabic ? knownArabic : knownEnglish).contains(nw);
    }

    /** Best single correction for auto-correct on word finish, or null. */
    public static String correction(String typed, boolean arabic,
                                    Map<String, Integer> learned, List<String> custom) {
        if (typed == null || typed.length() < 3) return null;
        if (isKnownWord(typed, arabic, learned, custom)) return null;
        String fix = quickFix(typed);
        if (fix != null) return matchCase(typed, fix);
        String norm = normalize(typed);
        int maxDist = norm.length() <= 4 ? 1 : 2;
        String best = null;
        int bestDist = maxDist + 1;
        String[] dict = dictWords(arabic);
        String[] ndict = normalizedDict(arabic);
        prefixIndex(arabic);
        List<Integer> candidates = (arabic ? firstArabic : firstEnglish)
                .get(norm.charAt(0));
        if (candidates == null) return null;
        for (int i : candidates) {
            String w = dict[i];
            String nw = ndict[i];
            if (Math.abs(nw.length() - norm.length()) > maxDist || nw.equals(norm)) continue;
            int d = editDistance(norm, nw, maxDist);
            if (d < bestDist) { bestDist = d; best = w; if (d == 1) break; }
        }
        return best == null ? null : matchCase(typed, best);
    }

    public static String quickFix(String typed) {
        if (typed == null) return null;
        String lower = typed.toLowerCase();
        for (String[] pair : Dict.QUICK_FIXES) {
            if (pair[0].equals(lower) || pair[0].equals(typed)) return pair[1];
        }
        return null;
    }

    /** Preserve the typed word's capitalization pattern on a suggestion. */
    public static String matchCase(String typed, String suggestion) {
        if (typed == null || typed.length() == 0 || suggestion == null || suggestion.length() == 0)
            return suggestion;
        if (isArabic(typed) || isArabic(suggestion)) return suggestion;
        boolean allUpper = typed.length() > 1 && typed.equals(typed.toUpperCase())
                && !typed.equals(typed.toLowerCase());
        if (allUpper) return suggestion.toUpperCase();
        if (Character.isUpperCase(typed.charAt(0)))
            return Character.toUpperCase(suggestion.charAt(0)) + suggestion.substring(1);
        return suggestion;
    }

    public static int editDistance(String a, String b, int max) {
        int n = a.length(), m = b.length();
        if (Math.abs(n - m) > max) return max + 1;
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost);
                // transposition
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) {
                    // approximate with cost of substitution path minus 1
                    cur[j] = Math.min(cur[j], prev[j - 1]);
                }
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > max) return max + 1;
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[m];
    }

    // ---------- AutoText ----------

    /** Expansion for an exact shortcut match, or null. */
    public static String autoTextExpansion(String word, Map<String, String> shortcuts) {
        if (word == null || shortcuts == null) return null;
        String v = shortcuts.get(word);
        if (v == null) v = shortcuts.get(word.toLowerCase());
        return (v == null || v.length() == 0) ? null : v;
    }

    // ---------- sentence helpers ----------

    /** True when the next typed letter should be capitalized (English). */
    public static boolean shouldCapitalize(String before) {
        if (before == null || before.trim().length() == 0) return true;
        String t = before.replaceAll("\\s+$", "");
        if (t.length() == 0) return true;
        char last = t.charAt(t.length() - 1);
        if (last == '.' || last == '!' || last == '?' || last == '؟' || last == '\n') {
            // require that there was a space/newline after the punctuation,
            // unless the field starts with it
            return before.length() > t.length() || t.length() == 1;
        }
        return false;
    }

    /** Double-space -> period: text before cursor ends with "word " and user pressed space. */
    public static boolean isDoubleSpacePeriod(String before) {
        if (before == null || before.length() < 2) return false;
        if (!before.endsWith(" ")) return false;
        char prev = before.charAt(before.length() - 2);
        return Character.isLetterOrDigit(prev) || prev == ')' || prev == '"';
    }

    /** After sentence punctuation, a following letter usually wants a
     *  space first — but never inside a decimal (3.14), a domain or
     *  e-mail (name@mail.com), a time (3:30) or a dotted token, where
     *  the punctuation is part of the token being typed. */
    public static boolean needsAutoSpace(String before, String next) {
        if (before == null || before.length() == 0 || next == null || next.length() == 0)
            return false;
        char last = before.charAt(before.length() - 1);
        char n = next.charAt(0);
        if (last == '.' || last == ',' || last == ':') {
            char prev = before.length() > 1 ? before.charAt(before.length() - 2) : 0;
            if (Character.isDigit(prev) && Character.isDigit(n)) return false;
            if (last == '.' && Character.isLetterOrDigit(prev)
                    && (Character.isLowerCase(n) || Character.isDigit(n))
                    && before.indexOf(' ') < 0 && before.indexOf('\n') < 0
                    && (before.indexOf('@') >= 0
                        || before.indexOf('.') < before.length() - 1))
                return false; // domain / e-mail being typed
        }
        if (!Character.isLetter(n)) return false;
        return last == '.' || last == ',' || last == '!' || last == '?'
                || last == '،' || last == '؛' || last == '؟' || last == ':' || last == ';';
    }

    /** Spaces to remove before sentence punctuation: «word .» becomes
     *  «word.» — punctuation hugs the word before it. */
    public static int spacesBeforePunctuation(String before, String punct) {
        if (before == null || punct == null || punct.length() != 1) return 0;
        if (".,!?؟،؛:;".indexOf(punct.charAt(0)) < 0) return 0;
        int spaces = 0;
        while (spaces < before.length()
                && before.charAt(before.length() - 1 - spaces) == ' ') spaces++;
        if (spaces == 0 || spaces == before.length()) return 0;
        char prev = before.charAt(before.length() - 1 - spaces);
        if (prev == '\n') return 0;
        return spaces;
    }

    /** Space-bar decision: 0 ignore (leading/duplicate space),
     *  1 insert one space, 2 double-space becomes «. ». */
    public static int spaceAction(String before, boolean doubleSpacePeriod) {
        if (before == null || before.length() == 0) return 0;
        char last = before.charAt(before.length() - 1);
        if (last == '\n' || last == '\t') return 0;
        if (last == ' ') {
            if (doubleSpacePeriod && isDoubleSpacePeriod(before)) return 2;
            return 0; // no accidental runs of spaces
        }
        return 1;
    }


    // ---------- next-word prediction (bigram, learned locally) ----------

    /** The word before the current (just-finished) word, or "". */
    public static String previousWord(String before, String current) {
        if (before == null || current == null) return "";
        String head = before;
        if (head.endsWith(current))
            head = head.substring(0, head.length() - current.length());
        int end = head.length();
        while (end > 0 && !isWordChar(head.charAt(end - 1))) end--;
        int start = end;
        while (start > 0 && isWordChar(head.charAt(start - 1))) start--;
        return head.substring(start, end);
    }

    private static String bigramKey(String prev, String next) {
        return normalize(prev) + "\t" + next;
    }

    public static void learnBigram(Map<String, Integer> bigrams, String prev, String next) {
        if (bigrams == null || prev == null || next == null) return;
        if (prev.length() < 2 || next.length() < 2) return;
        if (normalize(prev).equals(normalize(next))) return;
        String key = bigramKey(prev, next);
        Integer n = bigrams.get(key);
        bigrams.put(key, n == null ? 1 : n + 1);
    }

    /** Most likely next words after {@code prev}, best first. */
    public static List<String> nextWords(String prev, Map<String, Integer> bigrams, int limit) {
        List<String> out = new ArrayList<>();
        if (prev == null || prev.length() == 0 || bigrams == null || limit <= 0) return out;
        String prefix = normalize(prev) + "\t";
        List<Map.Entry<String, Integer>> hits = new ArrayList<>();
        for (Map.Entry<String, Integer> e : bigrams.entrySet())
            if (e.getKey().startsWith(prefix)) hits.add(e);
        int take = Math.min(limit, hits.size());
        for (int i = 0; i < take; i++) {
            int best = i;
            for (int j = i + 1; j < hits.size(); j++)
                if (hits.get(j).getValue() > hits.get(best).getValue()) best = j;
            if (best != i) Collections.swap(hits, i, best);
            String word = hits.get(i).getKey().substring(prefix.length());
            if (!out.contains(word)) out.add(word);
        }
        return out;
    }

    public static Map<String, Integer> parseBigrams(String stored) {
        Map<String, Integer> map = new HashMap<>();
        if (stored == null || stored.length() == 0) return map;
        for (String line : stored.split("\n")) {
            int eq = line.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                map.put(line.substring(0, eq),
                        Integer.parseInt(line.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) { }
        }
        return map;
    }

    public static String formatBigrams(Map<String, Integer> bigrams, int maxEntries) {
        return formatLearned(bigrams, maxEntries);
    }

    // ---------- clipboard history (local only) ----------

    /** New history with {@code item} first, de-duplicated and capped. */
    public static List<String> clipHistoryAdd(List<String> history, String item, int cap) {
        List<String> out = new ArrayList<>();
        if (item == null) return history == null ? out : new ArrayList<>(history);
        String trimmed = item.trim();
        if (trimmed.length() == 0 || trimmed.length() > 2000)
            return history == null ? out : new ArrayList<>(history);
        out.add(trimmed);
        if (history != null) {
            for (String h : history) {
                if (out.size() >= cap) break;
                if (h != null && !h.equals(trimmed)) out.add(h);
            }
        }
        return out;
    }


    // ---------- v4.1: digits, calculator, clipboard tabs ----------

    private static final String AR_DIGITS = "٠١٢٣٤٥٦٧٨٩";

    /** Western digits -> Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩). */
    public static String toArabicDigits(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? AR_DIGITS.charAt(c - '0') : c);
        }
        return sb.toString();
    }

    /** Arabic-Indic digits -> western digits. */
    public static String toWesternDigits(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int idx = AR_DIGITS.indexOf(c);
            sb.append(idx >= 0 ? (char) ('0' + idx) : c);
        }
        return sb.toString();
    }

    /** Clipboard panel tabs: 0 history, 1 used sentences,
     *  2 decorated sentences, 3 favourites (pinned). Pinned items are
     *  shown first in the history tab and are the favourites tab. */
    public static List<String> clipTabItems(int tab, List<String> history,
                                            List<String> pinned,
                                            List<String> used,
                                            List<String> decorated) {
        List<String> out = new ArrayList<>();
        List<String> src;
        switch (tab) {
            case 1: src = used; break;
            case 2: src = decorated; break;
            case 3: src = pinned; break;
            default: src = null; break;
        }
        if (src != null) {
            for (String s : src)
                if (s != null && s.length() > 0 && !out.contains(s)) out.add(s);
            return out;
        }
        if (pinned != null)
            for (String s : pinned)
                if (s != null && s.length() > 0 && !out.contains(s)) out.add(s);
        if (history != null)
            for (String s : history)
                if (s != null && s.length() > 0 && !out.contains(s)) out.add(s);
        return out;
    }

    /** Pin/unpin toggle; returns the new pinned list (newest first). */
    public static List<String> togglePin(List<String> pinned, String item) {
        List<String> out = new ArrayList<>();
        if (item == null) return pinned == null ? out : new ArrayList<>(pinned);
        boolean wasPinned = pinned != null && pinned.contains(item);
        if (!wasPinned) out.add(item);
        if (pinned != null)
            for (String s : pinned)
                if (s != null && !s.equals(item)) out.add(s);
        return out;
    }

    /** History after "delete all": pinned items survive the cleanup. */
    public static List<String> clearUnpinned(List<String> history,
                                             List<String> pinned) {
        List<String> out = new ArrayList<>();
        if (history != null)
            for (String s : history)
                if (s != null && pinned != null && pinned.contains(s)
                        && !out.contains(s)) out.add(s);
        return out;
    }

    /** Small calculator: + - × ÷ % parentheses, Arabic or western
     *  digits, unary minus. Returns NaN on any malformed expression. */
    public static double calculate(String expr) {
        if (expr == null) return Double.NaN;
        String s = toWesternDigits(expr)
                .replace('×', '*').replace('÷', '/')
                .replace('−', '-').replace('٪', '%')
                .replace(",", "").replace(" ", "");
        if (s.length() == 0) return Double.NaN;
        int[] pos = {0};
        double v = parseExpr(s, pos);
        if (pos[0] != s.length() || Double.isNaN(v) || Double.isInfinite(v))
            return Double.NaN;
        return v;
    }

    private static double parseExpr(String s, int[] pos) {
        double v = parseTerm(s, pos);
        while (pos[0] < s.length()) {
            char c = s.charAt(pos[0]);
            if (c != '+' && c != '-') break;
            pos[0]++;
            double rhs = parseTerm(s, pos);
            if (Double.isNaN(rhs)) return Double.NaN;
            v = c == '+' ? v + rhs : v - rhs;
        }
        return v;
    }

    private static double parseTerm(String s, int[] pos) {
        double v = parseFactor(s, pos);
        while (pos[0] < s.length()) {
            char c = s.charAt(pos[0]);
            if (c != '*' && c != '/' && c != '%') break;
            pos[0]++;
            double rhs = parseFactor(s, pos);
            if (Double.isNaN(rhs)) return Double.NaN;
            if (c == '*') v = v * rhs;
            else if (c == '/') { if (rhs == 0) return Double.NaN; v = v / rhs; }
            else { if (rhs == 0) return Double.NaN; v = v % rhs; }
        }
        return v;
    }

    private static double parseFactor(String s, int[] pos) {
        if (pos[0] >= s.length()) return Double.NaN;
        char c = s.charAt(pos[0]);
        if (c == '-') { pos[0]++; double v = parseFactor(s, pos); return -v; }
        if (c == '+') { pos[0]++; return parseFactor(s, pos); }
        if (c == '(') {
            pos[0]++;
            double v = parseExpr(s, pos);
            if (pos[0] >= s.length() || s.charAt(pos[0]) != ')') return Double.NaN;
            pos[0]++;
            return v;
        }
        int start = pos[0];
        boolean dot = false;
        while (pos[0] < s.length()) {
            char d = s.charAt(pos[0]);
            if (Character.isDigit(d)) pos[0]++;
            else if (d == '.' && !dot) { dot = true; pos[0]++; }
            else break;
        }
        if (start == pos[0]) return Double.NaN;
        try {
            return Double.parseDouble(s.substring(start, pos[0]));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Calculator result formatting: integers without ".0", otherwise
     *  up to 10 significant decimals with trailing zeros trimmed. */
    public static String formatCalcResult(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "خطأ";
        if (v == Math.floor(v) && Math.abs(v) < 1e15)
            return String.valueOf((long) v);
        String s = String.format(java.util.Locale.US, "%.10f", v);
        while (s.contains(".") && s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---------- v4.2: edit toolbar decisions ----------

    /** Edit-bar button order (user screenshot): close, select all, copy,
     *  cut, cursor left, cursor right, paste, clipboard, select mode.
     *  The clipboard button OPENS the clipboard panel; only the paste
     *  button pastes — the two must never be confused. */
    public static final String[] EDIT_BAR_ACTIONS = {
        "close", "selectAll", "copy", "cut", "left", "right",
        "paste", "clipboard", "selectMode"
    };

    public static String editBarAction(int index) {
        return index >= 0 && index < EDIT_BAR_ACTIONS.length
                ? EDIT_BAR_ACTIONS[index] : "";
    }

    /** Whether an edit-bar button is enabled: copy/cut need a selection,
     *  paste needs clipboard content, everything else always works. */
    public static boolean editBarEnabled(int index, boolean hasSelection,
                                         boolean hasClip) {
        String a = editBarAction(index);
        if ("copy".equals(a) || "cut".equals(a)) return hasSelection;
        if ("paste".equals(a)) return hasClip;
        return a.length() > 0;
    }

    /** Edit bar visibility: the saved settings toggle, and only over the
     *  key board itself (panels carry their own copy of the bar). */
    public static boolean editBarVisible(boolean prefOn, boolean panelOpen) {
        return prefOn && !panelOpen;
    }

    /** Toggling the settings tile flips the saved state. */
    public static boolean toggleEditBar(boolean prefOn) { return !prefOn; }

    // ---------- v4.3: sentence completion + distinct edit icons ----------

    /** Edit-bar icon names (Material Symbols), same order as
     *  EDIT_BAR_ACTIONS. Every meaning has its own unmistakable shape:
     *  close = X in a circle, select = dashed rectangle, copy = two
     *  overlapping squares, cut = scissors, paste = squares with a +
     *  (library_add, like the reference), clipboard = board with a
     *  list, edit = pencil on a board. Copy/paste/clipboard can no
     *  longer be confused with each other. */
    public static final String[] EDIT_BAR_ICONS = {
        "cancel", "select_all", "content_copy", "content_cut",
        "chevron_left", "chevron_right", "library_add", "assignment",
        "edit_note"
    };

    public static String editBarIcon(int index) {
        return index >= 0 && index < EDIT_BAR_ICONS.length
                ? EDIT_BAR_ICONS[index] : "";
    }

    // phrase index: normalized trigger (1-3 words) -> completions, ranked
    private static Map<String, List<String>> phraseIndex;
    // collocation index: normalized word -> next words, ranked
    private static Map<String, List<String>> collocationIndex;
    // phrase-prefix index: typed prefix -> full phrase replacements
    private static Map<String, List<String>> phrasePrefixIndex;

    private static void buildPhraseIndexes() {
        if (phraseIndex != null) return;
        phraseIndex = new HashMap<>();
        collocationIndex = new HashMap<>();
        phrasePrefixIndex = new HashMap<>();
        String[][][] allPhrases = {Dict.PHRASES_AR, Dict.PHRASES_EN};
        for (String[][] phrases : allPhrases) {
            for (String[] pair : phrases) {
                String trigger = normalize(pair[0]);
                List<String> list = phraseIndex.get(trigger);
                if (list == null) { list = new ArrayList<>(); phraseIndex.put(trigger, list); }
                if (!list.contains(pair[1])) list.add(pair[1]);
                // collocations derived from the phrase itself
                String[] tw = pair[0].split(" ");
                String[] cw = pair[1].split(" ");
                addCollocation(tw[tw.length - 1], cw[0]);
                for (int i = 0; i + 1 < cw.length; i++)
                    addCollocation(cw[i], cw[i + 1]);
                // prefix of the trigger's first word -> whole phrase
                String first = normalize(tw[0]);
                String full = pair[0] + " " + pair[1];
                for (int len = 3; len < first.length(); len++) {
                    String prefix = first.substring(0, len);
                    List<String> hits = phrasePrefixIndex.get(prefix);
                    if (hits == null) {
                        hits = new ArrayList<>();
                        phrasePrefixIndex.put(prefix, hits);
                    }
                    if (hits.size() < 6 && !hits.contains(full)) hits.add(full);
                }
            }
        }
        String[][] allCollocations = {Dict.COLLOCATIONS_AR, Dict.COLLOCATIONS_EN};
        // explicit collocations rank above phrase-derived ones: rebuild
        // those words' lists with the explicit next word first
        for (String[] collocations : allCollocations) {
            for (int i = collocations.length - 1; i >= 0; i--) {
                String[] pair = collocations[i].split(" ");
                if (pair.length < 2) continue;
                String key = normalize(pair[0]);
                List<String> list = collocationIndex.get(key);
                if (list == null) {
                    list = new ArrayList<>();
                    collocationIndex.put(key, list);
                }
                list.remove(pair[1]);
                list.add(0, pair[1]);
            }
        }
    }

    private static void addCollocation(String word, String next) {
        String key = normalize(word);
        List<String> list = collocationIndex.get(key);
        if (list == null) { list = new ArrayList<>(); collocationIndex.put(key, list); }
        if (!list.contains(next) && list.size() < 8) list.add(next);
    }

    public static int phraseCount() {
        return Dict.PHRASES_AR.length + Dict.PHRASES_EN.length;
    }

    public static int collocationCount() {
        return Dict.COLLOCATIONS_AR.length + Dict.COLLOCATIONS_EN.length;
    }

    /** Word tokens of the text before the cursor, oldest first. */
    public static List<String> tokens(String before) {
        List<String> out = new ArrayList<>();
        if (before == null) return out;
        int i = 0;
        while (i < before.length()) {
            while (i < before.length() && !isWordChar(before.charAt(i))) i++;
            int start = i;
            while (i < before.length() && isWordChar(before.charAt(i))) i++;
            if (i > start) out.add(before.substring(start, i));
        }
        return out;
    }

    /**
     * Phrase completions for the words right before the cursor: the
     * longest matching trigger (3, then 2, then 1 word) wins, so
     * «السلام» offers «عليكم ورحمة الله وبركاته» and «إن شاء» offers
     * «الله». One map lookup per trigger length — no scanning.
     */
    public static List<String> phraseCompletions(String before, int limit) {
        List<String> out = new ArrayList<>();
        if (limit <= 0) return out;
        buildPhraseIndexes();
        List<String> words = tokens(before);
        for (int len = Math.min(3, words.size()); len >= 1; len--) {
            StringBuilder key = new StringBuilder();
            for (int i = words.size() - len; i < words.size(); i++) {
                if (key.length() > 0) key.append(' ');
                key.append(normalize(words.get(i)));
            }
            List<String> hits = phraseIndex.get(key.toString());
            if (hits != null) {
                for (String hit : hits) {
                    if (out.size() >= limit) break;
                    if (!out.contains(hit)) out.add(hit);
                }
                if (!out.isEmpty()) return out;
            }
        }
        return out;
    }

    /** Whole-phrase replacements while typing a trigger's first word:
     *  «السلا» -> «السلام عليكم ورحمة الله وبركاته». */
    public static List<String> phrasePrefixCompletions(String typed, int limit) {
        List<String> out = new ArrayList<>();
        if (typed == null || limit <= 0) return out;
        String norm = normalize(typed);
        if (norm.length() < 3) return out;
        buildPhraseIndexes();
        List<String> hits = phrasePrefixIndex.get(norm);
        if (hits != null) {
            for (String hit : hits) {
                if (out.size() >= limit) break;
                out.add(matchCase(typed, hit));
            }
        }
        return out;
    }

    /**
     * Next-word / next-phrase hints after a space, best first:
     * built-in phrase completion, then what the user actually types
     * after this word (learned bigrams, local only), then common
     * collocations. De-duplicated by normalized form.
     */
    public static List<String> nextHints(String before,
                                         Map<String, Integer> bigrams,
                                         int limit) {
        List<String> out = new ArrayList<>();
        if (limit <= 0) return out;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String hit : phraseCompletions(before, limit))
            addHint(out, seen, hit, limit);
        List<String> words = tokens(before);
        if (!words.isEmpty()) {
            String last = words.get(words.size() - 1);
            for (String hit : nextWords(last, bigrams, limit))
                addHint(out, seen, hit, limit);
            buildPhraseIndexes();
            List<String> collocations = collocationIndex.get(normalize(last));
            if (collocations != null)
                for (String hit : collocations) addHint(out, seen, hit, limit);
        }
        return out;
    }

    private static void addHint(List<String> out, java.util.Set<String> seen,
                                String hit, int limit) {
        if (out.size() >= limit || hit == null || hit.length() == 0) return;
        if (seen.add(normalize(hit))) out.add(hit);
    }

    /** Recent-emoji list with {@code item} first, de-duplicated, capped. */
    public static List<String> recentEmojiAdd(List<String> recent,
                                              String item, int cap) {
        List<String> out = new ArrayList<>();
        if (item == null || item.length() == 0)
            return recent == null ? out : new ArrayList<>(recent);
        out.add(item);
        if (recent != null) {
            for (String e : recent) {
                if (out.size() >= cap) break;
                if (e != null && !e.equals(item)) out.add(e);
            }
        }
        return out;
    }

    /** Emoji for an Arabic keyword chip (حب/ضحك/نار…), or empty. */
    public static List<String> emojiForKeyword(String keyword) {
        List<String> out = new ArrayList<>();
        if (keyword == null) return out;
        String norm = normalize(keyword.trim());
        for (String[] row : Dict.EMOJI_KEYWORDS) {
            if (normalize(row[0]).equals(norm)) {
                for (int i = 1; i < row.length; i++) out.add(row[i]);
                return out;
            }
        }
        return out;
    }

    // ---------- v4.4: size, gestures, shortcut popups, emoji tones ----------

    /** Keyboard size presets (row height dp): small / medium / large.
     *  Medium (52) is the v4.4 default — a little smaller than v4.3. */
    public static final int[] SIZE_PRESETS = {48, 52, 56};
    public static final String[] SIZE_PRESET_NAMES = {"صغير", "متوسط", "كبير"};

    public static int clampRowHeight(int dp) {
        return Math.max(44, Math.min(64, dp));
    }

    /** Board height in dp for a row height: 3 letter rows + bottom row. */
    public static int boardHeightDp(int rowDp) {
        return Math.round(clampRowHeight(rowDp) * (3f + 54f / 56f));
    }

    /** Space-bar swipe decision: a clear horizontal swipe switches the
     *  language exactly once; anything else does nothing. It never
     *  moves the cursor, the keyboard, or writes a space. */
    public static boolean spaceSwipeSwitches(float dxDp, float dyDp,
                                             boolean alreadyFired) {
        return !alreadyFired && Math.abs(dxDp) > 48
                && Math.abs(dxDp) > Math.abs(dyDp) * 1.5f;
    }

    /** Long-press popup for the dot key near Enter, Arabic: full
     *  diacritics (values are the combining marks; labels show them
     *  on a dotted circle). Order follows the reference screenshot. */
    public static final String[] DOT_VALUES_AR = {
        "\u064B", "\u064C", "\u064D", "\u064E", "\u064F", "\u0650",
        "\u0651", "\u0652", "\u0653", "\u0654", "\u0655", "\u0670",
        "\u0640", "\u0671", "\u0622", "\u0623"
    };
    public static final String[] DOT_LABELS_AR = {
        "\u25CC\u064B", "\u25CC\u064C", "\u25CC\u064D", "\u25CC\u064E",
        "\u25CC\u064F", "\u25CC\u0650", "\u25CC\u0651", "\u25CC\u0652",
        "\u25CC\u0653", "\u25CC\u0654", "\u25CC\u0655", "\u25CC\u0670",
        "\u0640", "\u0671", "\u0622", "\u0623"
    };

    /** Long-press popup for the dot key, English: symbols in the
     *  reference screenshot's order. */
    public static final String[] DOT_VALUES_EN = {
        "+", "'", "\"", "/", "(", ")", "_", "#",
        "&", "~", ":", "-", "!", "?", "@", "*"
    };

    /** Long-press on @: mail domains in the reference order. */
    public static final String[] DOMAIN_ALTERNATES = {
        "@hotmail.com", "@live.com", "www.", ".com",
        "@gmail.com", "@yahoo.com"
    };

    private static final String[] SKIN_TONES = {
        "\uD83C\uDFFB", "\uD83C\uDFFC", "\uD83C\uDFFD",
        "\uD83C\uDFFE", "\uD83C\uDFFF"
    };

    /** True for people/hand emoji that accept a skin-tone modifier. */
    public static boolean acceptsSkinTone(String emoji) {
        if (emoji == null || emoji.length() == 0) return false;
        int cp = emoji.codePointAt(0);
        return (cp >= 0x1F446 && cp <= 0x1F450)   // hands
                || (cp >= 0x1F466 && cp <= 0x1F487) // person roles
                || (cp >= 0x1F645 && cp <= 0x1F64F) // person gestures
                || (cp >= 0x1F9D1 && cp <= 0x1F9DD) // people / fantasy
                || cp == 0x270B || cp == 0x270C || cp == 0x261D
                || cp == 0x1F918 || cp == 0x1F919 || cp == 0x1F91A
                || cp == 0x1F91B || cp == 0x1F91C || cp == 0x1F91D
                || cp == 0x1F932 || cp == 0x1F933 || cp == 0x1F9D0;
    }

    /** The five skin-tone variants of an emoji (base + modifier). */
    public static List<String> skinToneVariants(String emoji) {
        List<String> out = new ArrayList<>();
        if (emoji == null) return out;
        String base = emoji.replace("\uFE0F", "");
        // strip an existing tone modifier if present
        for (String tone : SKIN_TONES) base = base.replace(tone, "");
        for (String tone : SKIN_TONES) out.add(base + tone);
        return out;
    }

    // ---------- v4.5: continuous emoji sections ----------

    /** Emoji panel sections in continuous-scroll order (reference
     *  layout): recent, faces & hearts, people/hands/activities,
     *  nature, food, travel, objects & clothes, symbols, flags. */
    public static final String[] EMOJI_SECTION_NAMES = {
        "الأخيرة", "وجوه وقلوب", "أشخاص وأيدي وأنشطة", "طبيعة وحيوانات",
        "طعام وشراب", "سفر ومواصلات", "أشياء وملابس", "رموز", "أعلام"
    };
    public static final String[] EMOJI_SECTION_GLYPHS = {
        "🕐", "😀", "🧑", "🐶", "🍔", "🚗", "👕", "⭐", "🏳️"
    };

    /** Items of one continuous emoji section. Flags keep the Dict
     *  order, which puts Arab countries first. */
    public static List<String> emojiSectionItems(int section,
                                                 List<String> recent) {
        List<String> out = new ArrayList<>();
        switch (section) {
            case 0:
                if (recent != null) out.addAll(recent);
                break;
            case 1: addAllUnique(out, Dict.EMOJI[0]); break;
            case 2:
                addAllUnique(out, Dict.EMOJI[1]);
                addAllUnique(out, Dict.EMOJI[4]); // activities
                break;
            case 3: addAllUnique(out, Dict.EMOJI[2]); break;
            case 4: addAllUnique(out, Dict.EMOJI[3]); break;
            case 5: addAllUnique(out, Dict.EMOJI[5]); break;
            case 6:
                addAllUnique(out, Dict.EMOJI[6]);
                addAllUnique(out, new String[]{
                        "👔", "👖", "🧥", "🧣", "🧤", "👙", "👘", "🥻",
                        "🩱", "🩳", "👠", "👡", "👢", "🎩", "👒", "🎓",
                        "⛑️", "💄", "💍", "👜", "👛", "👝", "🧦", "🩴"});
                break;
            case 7: addAllUnique(out, Dict.EMOJI[7]); break;
            case 8: addAllUnique(out, Dict.EMOJI[8]); break;
            default: break;
        }
        return out;
    }

    private static void addAllUnique(List<String> out, String[] items) {
        for (String item : items) if (!out.contains(item)) out.add(item);
    }

    /** Current emoji section for a scroll position: the last section
     *  whose header top has reached the viewport top (with a small
     *  look-ahead so the bottom bar highlights as a section arrives). */
    public static int emojiSectionAt(int scrollY, int[] sectionTops) {
        if (sectionTops == null || sectionTops.length == 0) return 0;
        int current = 0;
        for (int i = 0; i < sectionTops.length; i++)
            if (sectionTops[i] <= scrollY + 24) current = i;
        return current;
    }

    // ---------- v4.5: bounded popups, unclipped hints, no preview ----------

    /**
     * Bounds for a long-press popup grid, always fully inside the
     * keyboard view. Returns {left, top, cellWidth, cellHeight} for the
     * cells themselves; {@code frame} is the decorative padding drawn
     * around them and is included in the containment calculation.
     *
     * The popup prefers to sit above its key. When the desired height
     * does not fit above (the v4.4 @-domains bug: it flipped below a
     * bottom-row key and ran off the screen), it stays on the roomier
     * side and its cells shrink instead of clipping. The same clamping
     * applies horizontally and in landscape / every keyboard size.
     */
    public static float[] popupBounds(float viewWidth, float viewHeight,
                                      float keyX, float keyY,
                                      float keyWidth, float keyHeight,
                                      int cols, int rows,
                                      float desiredCellWidth,
                                      float desiredCellHeight,
                                      float margin, float gap, float frame) {
        cols = Math.max(1, cols);
        rows = Math.max(1, rows);
        float availW = Math.max(1f, viewWidth - 2f * (margin + frame));
        float cellW = Math.min(desiredCellWidth, availW / cols);
        float availH = Math.max(1f, viewHeight - 2f * (margin + frame));
        float cellH = Math.min(desiredCellHeight, availH / rows);

        float above = keyY - gap - frame - margin;
        float below = viewHeight - margin - frame
                - (keyY + keyHeight + gap);
        float desiredH = cellH * rows;
        boolean placeAbove = above >= desiredH || above >= below;
        float sideSpace = Math.max(1f, placeAbove ? above : below);
        if (desiredH > sideSpace) cellH = sideSpace / rows;

        float popupW = cellW * cols;
        float popupH = cellH * rows;
        float left = keyX + keyWidth / 2f - popupW / 2f;
        left = Math.max(margin + frame,
                Math.min(left, viewWidth - margin - frame - popupW));
        float top = placeAbove
                ? keyY - gap - popupH
                : keyY + keyHeight + gap;
        top = Math.max(margin + frame,
                Math.min(top, viewHeight - margin - frame - popupH));
        return new float[]{left, top, cellW, cellH};
    }

    /**
     * Uniform scale for the suggestion strip: 1 when every measured
     * label already fits the available width, otherwise the exact
     * shrink factor that makes the whole row fit. Labels are never
     * ellipsized; the strip redistributes width by measured text and
     * only then reduces the font.
     */
    public static float suggestionScale(float[] measuredWidths,
                                        float availableWidth) {
        if (measuredWidths == null || measuredWidths.length == 0
                || availableWidth <= 0) return 1f;
        float total = 0f;
        for (float w : measuredWidths) total += Math.max(0f, w);
        if (total <= availableWidth) return 1f;
        return Math.max(0.45f, availableWidth / total);
    }

    /** v4.5: the key-preview bubble / pop effect is off. Press feedback
     *  is a static colour highlight on the key itself only. The stored
     *  preference is migrated off once; this decision keeps the bubble
     *  from ever drawing again. */
    public static boolean keyPreviewBubbleEnabled() {
        return false;
    }

    // ---------- v4.6: organisation, warm-up, bounded learned ----------

    /** In-keyboard settings, grouped so 27 tiles are scannable:
     *  group name first, then tile page ids in display order.
     *  Every tile appears exactly once; the most-used are first. */
    public static final String[][] SETTINGS_GROUPS = {
        {"الأكثر استخدامًا", "correct", "size", "editbar", "toolbar"},
        {"المظهر", "shape", "font", "fontsize", "light", "sound"},
        {"الكتابة والتلميحات", "langs", "numrow", "cursor", "caps", "swipe"},
        {"الأدوات", "numpad", "calc", "translate", "decor", "onehand"},
        {"الحافظة والجمل", "clip", "used"},
        {"حول ومساعدة", "faq", "rate", "follow", "share", "bug", "more"},
    };

    /** Settings search match: normalized substring over label+group. */
    public static boolean settingsMatches(String query, String label, String group) {
        if (query == null || query.trim().length() == 0) return true;
        String q = normalize(query.trim());
        return normalize(label == null ? "" : label).contains(q)
                || normalize(group == null ? "" : group).contains(q);
    }

    /** Build the suggestion indexes ahead of the first keystroke
     *  (called once, after the keyboard is already on screen). */
    public static void warmUp(boolean arabic) {
        prefixIndex(arabic);
        buildPhraseIndexes();
    }

    public static boolean indexesWarm(boolean arabic) {
        return arabic ? prefixArabic != null : prefixEnglish != null;
    }

    /** Most-used learned words, bounded selection (no full sort). */
    public static List<String> topLearned(Map<String, Integer> learned, int limit) {
        List<String> out = new ArrayList<>();
        if (learned == null || limit <= 0) return out;
        List<Map.Entry<String, Integer>> entries =
                new ArrayList<>(learned.entrySet());
        int take = Math.min(limit, entries.size());
        for (int i = 0; i < take; i++) {
            int best = i;
            for (int j = i + 1; j < entries.size(); j++)
                if (entries.get(j).getValue() > entries.get(best).getValue()) best = j;
            if (best != i) Collections.swap(entries, i, best);
            out.add(entries.get(i).getKey());
        }
        return out;
    }

    // ---------- backup format ----------

    public static final int BACKUP_VERSION = 2;

    /** Serialize everything user-owned into one JSON document. */
    public static String backupToJson(Map<String, Object> prefs,
                                      Map<String, String> autoText,
                                      List<String> customDict,
                                      List<String> smileys,
                                      List<String> domains,
                                      Map<String, Integer> learned) {
        return backupToJson(prefs, autoText, customDict, smileys, domains, learned,
                null, null, null, null, null);
    }

    /** v2 backup: also phrases, quick rows, decor row and bigrams.
     *  Clipboard history is deliberately never backed up. */
    public static String backupToJson(Map<String, Object> prefs,
                                      Map<String, String> autoText,
                                      List<String> customDict,
                                      List<String> smileys,
                                      List<String> domains,
                                      Map<String, Integer> learned,
                                      Map<String, List<String>> phrases,
                                      List<String> quickPhrases,
                                      List<String> quickEmoji,
                                      List<String> decor,
                                      Map<String, Integer> bigrams) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "com.defha.keyboard");
        root.put("backupVersion", BACKUP_VERSION);
        root.put("prefs", new LinkedHashMap<>(prefs));
        root.put("autoText", new LinkedHashMap<>(autoText));
        root.put("customDict", new ArrayList<>(customDict));
        root.put("smileys", new ArrayList<>(smileys));
        root.put("domains", new ArrayList<>(domains));
        Map<String, Object> learnedObj = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : learned.entrySet())
            learnedObj.put(e.getKey(), e.getValue());
        root.put("learned", learnedObj);
        if (phrases != null) {
            Map<String, Object> ph = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> e : phrases.entrySet())
                ph.put(e.getKey(), new ArrayList<>(e.getValue()));
            root.put("phrases", ph);
        }
        if (quickPhrases != null) root.put("quickPhrases", new ArrayList<>(quickPhrases));
        if (quickEmoji != null) root.put("quickEmoji", new ArrayList<>(quickEmoji));
        if (decor != null) root.put("decor", new ArrayList<>(decor));
        if (bigrams != null) {
            Map<String, Object> bg = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : bigrams.entrySet())
                bg.put(e.getKey(), e.getValue());
            root.put("bigrams", bg);
        }
        return MiniJson.write(root);
    }

    public static final class Backup {
        public final Map<String, Object> prefs = new LinkedHashMap<>();
        public final Map<String, String> autoText = new LinkedHashMap<>();
        public final List<String> customDict = new ArrayList<>();
        public final List<String> smileys = new ArrayList<>();
        public final List<String> domains = new ArrayList<>();
        public final Map<String, Integer> learned = new LinkedHashMap<>();
        public final Map<String, List<String>> phrases = new LinkedHashMap<>();
        public final List<String> quickPhrases = new ArrayList<>();
        public final List<String> quickEmoji = new ArrayList<>();
        public final List<String> decor = new ArrayList<>();
        public final Map<String, Integer> bigrams = new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static Backup backupFromJson(String json) {
        Map<String, Object> root = MiniJson.parseObject(json);
        Object app = root.get("app");
        if (app != null && !"com.defha.keyboard".equals(app))
            throw new IllegalArgumentException("هذا الملف ليس نسخة احتياطية من كيبوردي");
        Backup b = new Backup();
        Object prefs = root.get("prefs");
        if (prefs instanceof Map) b.prefs.putAll((Map<String, Object>) prefs);
        Object at = root.get("autoText");
        if (at instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) at).entrySet())
                if (e.getValue() != null) b.autoText.put(e.getKey(), String.valueOf(e.getValue()));
        }
        readStringList(root.get("customDict"), b.customDict);
        readStringList(root.get("smileys"), b.smileys);
        readStringList(root.get("domains"), b.domains);
        Object learned = root.get("learned");
        if (learned instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) learned).entrySet()) {
                if (e.getValue() instanceof Number)
                    b.learned.put(e.getKey(), ((Number) e.getValue()).intValue());
            }
        }
        Object phrases = root.get("phrases");
        if (phrases instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) phrases).entrySet()) {
                List<String> list = new ArrayList<>();
                readStringList(e.getValue(), list);
                b.phrases.put(e.getKey(), list);
            }
        }
        readStringList(root.get("quickPhrases"), b.quickPhrases);
        readStringList(root.get("quickEmoji"), b.quickEmoji);
        readStringList(root.get("decor"), b.decor);
        Object bigrams = root.get("bigrams");
        if (bigrams instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) bigrams).entrySet()) {
                if (e.getValue() instanceof Number)
                    b.bigrams.put(e.getKey(), ((Number) e.getValue()).intValue());
            }
        }
        return b;
    }

    private static void readStringList(Object v, List<String> out) {
        if (v instanceof List) {
            for (Object o : (List<?>) v) if (o != null) out.add(String.valueOf(o));
        }
    }

    /** Parse "word=count" lines used for learned-word storage. */
    public static Map<String, Integer> parseLearned(String stored) {
        Map<String, Integer> map = new HashMap<>();
        if (stored == null || stored.length() == 0) return map;
        for (String line : stored.split("\n")) {
            int eq = line.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                map.put(line.substring(0, eq), Integer.parseInt(line.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) { }
        }
        return map;
    }

    public static String formatLearned(Map<String, Integer> learned, int maxEntries) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(learned.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            @Override public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Map.Entry<String, Integer> e : entries) {
            if (count++ >= maxEntries) break;
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
