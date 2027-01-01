# Third-party notices / إشعارات الطرف الثالث

## Material Symbols icons

The interface icons in `res/drawable/ic_ms_*.xml` are Material Symbols
(rounded style) by Google, imported from the official repository
https://github.com/google/material-design-icons
(`symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg`) and converted
to Android VectorDrawable format. They are used under the Apache License
2.0; the full license text is in `licenses/Apache-2.0.txt`.

Icons used (53): add, add_reaction, assignment, auto_awesome, backspace, bug_report, calculate, cancel, chevron_left, chevron_right, close, content_copy, content_cut, content_paste, content_paste_search, delete, edit_note, favorite, font_download, format_quote, format_size, gesture, globe, height, help, keyboard, keyboard_capslock, keyboard_hide, keyboard_return, language, library_add, light_mode, lock, lock_open, menu, mic, more_vert, numbers, open_in_full, palette, push_pin, search, select_all, sentiment_satisfied, settings, share, shift, spellcheck, star, text_select_start, translate, tune, volume_up.

أيقونات الواجهة في `res/drawable/ic_ms_*.xml` هي أيقونات Material Symbols
(الأسلوب المستدير) من Google، مستوردة من المستودع الرسمي أعلاه ومحوّلة
إلى صيغة VectorDrawable، ومستخدمة بموجب رخصة Apache 2.0 (النص الكامل في
`licenses/Apache-2.0.txt`).

## Word-frequency dictionary (v4.4)

`src/com/defha/keyboard/FreqDict.java` contains frequency-ranked Arabic
(9,000 words) and English (7,000 words) word lists derived from the
FrequencyWords project by Hermit Dave
(https://github.com/hermitdave/FrequencyWords), generated from the
OpenSubtitles 2018 corpus via OPUS (https://www.opensubtitles.org/).
The FrequencyWords content is licensed under Creative Commons
Attribution-ShareAlike 4.0 International (CC BY-SA 4.0,
https://creativecommons.org/licenses/by-sa/4.0/). This derived list —
filtered to plain letter words, de-duplicated by normalized form, top
ranks only — is shared under the same CC BY-SA 4.0 license. The app's
own code and its hand-written phrases are not covered by this notice.

قائمة الكلمات مرتبة بالتردد في `FreqDict.java` مشتقة من مشروع
FrequencyWords (Hermit Dave) المولّد من مدونة OpenSubtitles 2018،
ومحتواه مرخص CC BY-SA 4.0، والقائمة المشتقة هنا بنفس الرخصة مع النسبة.
