package com.defha.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Text decoration ("fancy text") styles, created for this app.
* Pure logic, JVM-testable. Arabic styles reshape Arabic text; the
* Latin styles map A-Z/a-z/0-9 onto Unicode alphanumeric blocks. */
public final class Decorate {
private Decorate() {}

public static final String[] STYLE_NAMES = {
"ممدود ـ", "مشكّل", "متباعد", "إطار ✦", "قلوب ♡", "أقواس ",
"مسطّر", "نجوم ★",
"عريض 𝗔", "مائل 𝘈", "عريض مائل 𝘼", "آلة كاتبة 𝙰",
"مزدوج 𝔸", "دوائر Ⓐ", "واسع Ａ", "حروف صغيرة ᴀ"
};

private static final int FIRST_LATIN = 8;

/** Style indices that actually change this text. */
public static List<Integer> stylesFor(String text) {
List<Integer> out = new ArrayList<>();
if (text == null || text.trim().length() == 0) return out;
boolean arabic = Logic.isArabic(text);
boolean latin = false;
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) { latin = true; break;}
}
for (int i = 0; i < STYLE_NAMES.length; i++) {
if (i < FIRST_LATIN) {
// frames/hearts/stars work for any script; the rest need Arabic
if (arabic || i == 3 || i == 4 || i == 5 || i == 7) out.add(i);
} else if (latin) {
out.add(i);
}
}
return out;
}

public static String transform(String text, int style) {
if (text == null) return "";
switch (style) {
case 0: return tatweel(text);
case 1: return diacritics(text);
case 2: return spaced(text);
case 3: return "✦ " + text + " ✦";
case 4: return "♡ " + text + " ♡";
case 5: return "";
case 6: return combining(text, '̲');
case 7: return "★ " + text + " ★";
case 8: return mapLatin(text, 0x1D5D4, 0x1D5EE, 0x1D7EC); // sans bold
case 9: return mapLatin(text, 0x1D608, 0x1D622, -1); // sans italic
case 10: return mapLatin(text, 0x1D63C, 0x1D656, -1); // sans bold italic
case 11: return mapLatin(text, 0x1D670, 0x1D68A, 0x1D7F6); // monospace
case 12: return doubleStruck(text);
case 13: return circled(text);
case 14: return fullwidth(text);
case 15: return smallCaps(text);
default: return text;
}
}

private static boolean isArabicLetter(char c) {
return c >= '؀' && c <= 'ۿ' && Character.isLetter(c);
}

/** Letters that do not connect to the following letter. */
private static boolean nonConnecting(char c) {
return "اأإآٱدذرزوؤةى".indexOf(c) >= 0;
}

private static String tatweel(String text) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
sb.append(c);
if (isArabicLetter(c) &&!nonConnecting(c) && i + 1 < text.length()
&& isArabicLetter(text.charAt(i + 1))) {
sb.append('ـ');
}
}
return sb.toString();
}

private static String diacritics(String text) {
char[] marks = {'َ', 'ُ', 'ِ'};
StringBuilder sb = new StringBuilder();
int n = 0;
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
sb.append(c);
if (isArabicLetter(c) &&!nonConnecting(c)) {
sb.append(marks[n++ % marks.length]);
}
}
return sb.toString();
}

private static String spaced(String text) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
if (i > 0 && c!= ' ' && text.charAt(i - 1)!= ' ') sb.append(' ');
sb.append(c);
}
return sb.toString();
}

private static String combining(String text, char mark) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
sb.append(c);
if (c!= ' ') sb.append(mark);
}
return sb.toString();
}

private static String mapLatin(String text, int upperBase, int lowerBase, int digitBase) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
if (c >= 'A' && c <= 'Z') sb.appendCodePoint(upperBase + (c - 'A'));
else if (c >= 'a' && c <= 'z') sb.appendCodePoint(lowerBase + (c - 'a'));
else if (c >= '0' && c <= '9' && digitBase > 0)
sb.appendCodePoint(digitBase + (c - '0'));
else sb.append(c);
}
return sb.toString();
}

private static String doubleStruck(String text) {
// ℂ ℍ ℕ ℙ ℚ ℝ ℤ live outside the mathematical block
String specials = "CHNPQRZ";
int[] specialPoints = {0x2102, 0x210D, 0x2115, 0x2119, 0x211A, 0x211D, 0x2124};
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
int s = specials.indexOf(c);
if (s >= 0) sb.appendCodePoint(specialPoints[s]);
else if (c >= 'A' && c <= 'Z') sb.appendCodePoint(0x1D538 + (c - 'A'));
else if (c >= 'a' && c <= 'z') sb.appendCodePoint(0x1D552 + (c - 'a'));
else if (c >= '0' && c <= '9') sb.appendCodePoint(0x1D7D8 + (c - '0'));
else sb.append(c);
}
return sb.toString();
}

private static String circled(String text) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
if (c >= 'A' && c <= 'Z') sb.appendCodePoint(0x24B6 + (c - 'A'));
else if (c >= 'a' && c <= 'z') sb.appendCodePoint(0x24D0 + (c - 'a'));
else if (c >= '1' && c <= '9') sb.appendCodePoint(0x2460 + (c - '1'));
else if (c == '0') sb.appendCodePoint(0x24EA);
else sb.append(c);
}
return sb.toString();
}

private static String fullwidth(String text) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = text.charAt(i);
if (c >= 'A' && c <= 'Z') sb.appendCodePoint(0xFF21 + (c - 'A'));
else if (c >= 'a' && c <= 'z') sb.appendCodePoint(0xFF41 + (c - 'a'));
else if (c >= '0' && c <= '9') sb.appendCodePoint(0xFF10 + (c - '0'));
else if (c == ' ') sb.append('　');
else sb.append(c);
}
return sb.toString();
}

private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

private static String smallCaps(String text) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < text.length(); i++) {
char c = Character.toLowerCase(text.charAt(i));
if (c >= 'a' && c <= 'z') sb.append(SMALL_CAPS.charAt(c - 'a'));
else sb.append(text.charAt(i));
}
return sb.toString();
}
}
