# سجل التغييرات / Changelog

## v4.6
- جولة تحسين وترتيب: إعدادات الكيبورد بمجموعات واضحة (الأكثر استخدامًا، المظهر، الكتابة والتلميحات، الأدوات، الحافظة والجمل، حول ومساعدة) مع شرائح قفز سريع، وتطبيق الإعدادات بنفس المجموعات مع بحث فوري، وزر «جرّب الكتابة» يركز الحقل ويظهر الكيبورد.
- Organisation round: in-keyboard settings grouped (Most used, Appearance, Writing & suggestions, Tools, Clipboard & phrases, About & help) with jump chips; the settings app uses the same groups with instant search; "Try typing" focuses the field and shows the keyboard.
- سلاسة: رسم مفاتيح بلا تخصيصات لكل مفتاح، لوحات غير متغيرة لا تُبنى من جديد (فتح فوري وحفظ تمرير)، تعلّم كلمات يُحفظ على دفعات مؤجلة، تسخين فهارس التلميحات بعد ظهور الكيبورد، واختيار أفضل التلميحات بلا فرز كامل (~34µs/استعلام مضيفًا، 283 اختبار JVM).
- Smoothness: allocation-free key drawing, unchanged panels kept instead of rebuilt (instant open, scroll preserved), word learning persisted in deferred batches, suggestion indexes warmed after the keyboard shows, top suggestions selected without a full sort (~34 µs/query on host, 283 JVM tests).
- ترقيم أذكى: العلامة تلتصق بكلمتها، لا مسافة بداية سطر/مكررة، ولا مسافة تلقائية داخل الأعداد العشرية والأوقات والنطاقات والبريد.
- Smarter punctuation: marks hug their word, no leading/duplicate spaces, no auto-space inside decimals, times, domains or e-mail.
- ثبات: حماية انهيار حول اللوحات والمفاتيح، حفظ التعلّم عند الإغلاق، وإعادة بناء اللوحات عند التدوير. إصلاح نص تقرير أخطاء قديم ووصف النطاقات وتمييز أيقونة الأرقام الكبيرة عن صف الأرقام.
- Stability: crash guards around panels and keys, learning flushed on close, panels rebuilt on rotation. Fixed stale bug-report text and domains description; big-number-pad icon now differs from number-row.

## v4.5
- نوافذ الضغط المطول كلها (نطاقات @، تشكيل النقطة، رموز الإنجليزي، بدائل الحروف) محكومة بحدود داخل منطقة الكيبورد: تظهر كاملة فوق المفتاح وتصغر خلاياها بدل أن تُقص عند أي حافة، بكل أحجام الكيبورد والاتجاهين. أصلح قص نافذة النطاقات أسفل الشاشة.
- Every long-press popup (@ domains, dot diacritics, English symbols, letter alternates) is bounded inside the keyboard area: fully visible above its key, cells shrinking instead of clipping at any edge, at every keyboard size and orientation. Fixes the domains popup clipping off the bottom.
- شريط التلميحات يوزع العرض بقياس النص الفعلي ويصغّر الخط عند الحاجة؛ لا اقتراح مقصوص بنقاط أبدًا.
- The suggestion strip redistributes width by measured text and shrinks the font when needed; no suggestion is ever ellipsized.
- أُلغيت فقاعة معاينة الحرف وتأثير حركتها نهائيًا (ترحيل يطفئ الإعداد القديم)؛ إبراز المفتاح المضغوط لوني ثابت فقط.
- The key-preview bubble and its pop effect are removed entirely (migration turns the old setting off); press feedback is a static colour highlight only.
- لوحة الإيموجي بتمرير عمودي مستمر يكمل التصنيفات وراء بعضها عند السحب لتحت (الأخيرة، وجوه وقلوب، أشخاص وأيدي وأنشطة، طبيعة وحيوانات، طعام وشراب، سفر ومواصلات، أشياء وملابس، رموز، أعلام والدول العربية أولًا) بلا صفحات منفصلة، مع شريط أيقونات تصنيفات سفلي يقفز لقسمه ويُبرز القسم الحالي أثناء التمرير، وتبويبات علوية إيموجي | وجوه نصية | تحيات مزخرفة، وبحث عربي وحذف ورجوع للكيبورد وإعدادات، وشبكة 8 أعمدة كبيرة. لا رسم ولا ملصقات مدّعاة.
- Emoji panel is one continuous vertical scroll through the categories (recent, faces & hearts, people/hands/activities, nature, food, travel, objects & clothes, symbols, flags with Arab countries first), no separate pages, with a bottom category icon bar that jumps to a section and highlights the current one while scrolling, top tabs Emoji | Kaomoji | Decorated greetings, Arabic search, delete, back-to-keyboard and settings, and a large 8-column grid. No drawing or sticker pack is claimed.
- حُدّث نص الواجهة الرئيسية لوصف النسخة الحالية.
- Main-screen text updated to describe the current version.

## v4.4
- تلميحات بقاموس تردد حقيقي: 9,000 كلمة عربية و7,000 إنجليزية مرتبة بالتردد من FrequencyWords/OpenSubtitles 2018 (CC BY-SA 4.0، انظر NOTICE.md) فوق كلمات التطبيق وعباراته، بفهرس بادئات وتصحيح قريب وإكمال جملة وتعلّم محلي. جودة مقاسة: المقصودة ضمن أول 3 في 49/53 عربية يومية و51/52 إنجليزية؛ سرعة نحو 33 ميكروثانية/استعلام.
- Frequency-dictionary suggestions: 9,000 Arabic + 7,000 English frequency-ranked words from FrequencyWords/OpenSubtitles 2018 (CC BY-SA 4.0, see NOTICE.md) over the app's own words/phrases, prefix-indexed with near-miss correction, sentence completion and local learning. Measured: intended word in top 3 for 49/53 everyday Arabic and 51/52 English words; ~33 µs/query.
- إيموجي بنظام واتساب العالمي: تبويبات سفلية (الأخيرة، وجوه، أشخاص وأيدي، طبيعة، طعام، أنشطة، سفر، أشياء، رموز، أعلام، وجوه نصية)، بحث عربي، ألوان بشرة بالضغط المطول، حذف ورجوع بمكانهما.
- WhatsApp-style emoji system: bottom tabs (recent, faces, people & hands, nature, food, activities, travel, objects, symbols, flags, text faces), Arabic search, long-press skin tones, delete/back in their usual places.
- حجم أصغر افتراضيًا (52dp) وأحجام صغير/متوسط/كبير 48/52/56 مع ضبط دقيق يطبق فورًا على كل اللوحات. إلغاء إيماءات السحب المحركة للشاشة افتراضيًا؛ سحب المسافة يبدّل اللغة مرة واحدة فقط، لا مؤشر ولا حركة ولا مسافة زائدة، واليد الواحدة إعداد صريح فقط.
- Smaller default size (52dp) with small/medium/large presets 48/52/56 and fine adjustment applied instantly to every panel. Screen-moving swipe gestures off by default; space swipe switches language exactly once — no cursor, no movement, no extra space; one-handed is an explicit settings choice only.
- ضغط مطول على النقطة قرب الإنتر: نافذة ذهبية كبيرة بتشكيل عربي كامل على دوائر منقطة، أو رموز إنجليزية بترتيب المرجع (+ ' " / ( ) _ # & ~ : - ! ? @ *). ضغط مطول على @: النطاقات بترتيب المرجع (@hotmail.com، @live.com، www.، .com، @gmail.com، @yahoo.com). الإفلات خارج النافذة يغلقها دون إدراج.
- Long-press the dot near Enter: big gold popup with full Arabic diacritics on dotted circles, or English symbols in the reference order. Long-press @: mail domains in the reference order. Releasing outside closes without inserting.

## v4.3
- أيقونات شريط التحرير مميزة فورًا وكلها Material Symbols مستوردة رسميًا: إغلاق X داخل دائرة، تحديد مستطيل متقطع، نسخ مربعان متداخلان، قص مقص، لصق مربعان عليهما + (`library_add` مثل مرجع المستخدم)، حافظة لوح بقائمة، تحرير قلم على لوح؛ ونفس التمييز في بلاطات الأدوات. النسخ/القص يؤكدان بوميض ذهبي وتسمية «تم النسخ ✓» وبضغطة واحدة.
- Edit-toolbar icons are now unmistakable, all officially imported Material Symbols: X-in-circle close, dashed-rectangle select, two-squares copy, scissors cut, squares-with-+ paste (`library_add`, like the user's reference), board-with-list clipboard, pencil-on-board edit; same distinction in the tools tiles. Copy/cut confirm with a gold flash and a “تم النسخ ✓” label in one tap.
- شريط التلميحات مثل لقطة المرجع: زر إيموجي ذهبي دائري على الطرف، اقتراحات ذهبية كبيرة بلا صناديق بينها فواصل عمودية رفيعة، الأقوى أبرز، والعربي من اليمين، وعرض الخانة يتبع طول الاقتراح حتى تظهر العبارة كاملة.
- Suggestion strip like the reference screenshot: gold circular emoji button on the edge, large gold suggestions with no boxes and thin vertical dividers, strongest first and boldest, Arabic right-to-left, and slot width follows label length so a full phrase fits.
- محرك تلميحات مفهرس يكمّل الجملة (فهرس بادئات + فهرس عبارات/تراكيب، بلا مسح خطي): أكثر من 140 عبارة و100 تركيب عربي/إنجليزي شائع من تأليف التطبيق — السلام ← عليكم ورحمة الله وبركاته بضغطة، صباح ← الخير، كيف ← حالك، إن شاء ← الله، بارك الله ← فيك، شكرا ← جزيلًا — مع إكمال الكلمة الحالية والعبارة التالية بعد مسافة وتعلّم محلي. قياس مضيف: نحو 12–13 ميكروثانية للاستعلام في 60 ألف استعلام. خانات الشريط معاد استخدامها بلا تخصيص Views لكل ضغطة.
- Indexed sentence-completion engine (prefix index + phrase/collocation indexes, no linear scan): 140+ common Arabic/English phrases and 100+ collocations written for the app — السلام → عليكم ورحمة الله وبركاته in one tap, صباح → الخير, كيف → حالك, إن شاء → الله — plus current-word completion, next-phrase prediction after a space, and local learning. Host measurement: ~12–13 µs/query over 60,000 queries. Strip slots are pooled, with no view allocation per keystroke.
- إيموجي غنية مصنفة: الأخيرة أولًا ثم وجوه/قلوب/أيدي/طبيعة وحيوانات/طعام/أنشطة/سفر وأماكن/أشياء/رموز/أعلام/وجوه نصية، بحث بشرائح كلمات عربية (حب/ضحك/نار/دعاء)، إدراج بضغطة وحفظ الأخيرة محليًا. لا GIF أونلاين (لا صلاحية إنترنت).
- Rich categorized emoji: recents first, then faces/hearts/hands/nature/food/activities/travel/objects/symbols/flags/text faces, Arabic keyword-chip search (حب/ضحك/نار/دعاء), one-tap insert with local recents. No online GIF (no INTERNET permission).

## v4.2
- شريط التحرير يطلع بزر «شريط التحرير» في شبكة إعدادات الكيبورد: يظهر فوق الحروف بحالة محفوظة ويختفي بضغطة ثانية أو بزر الإغلاق، بشكله الأسود ذي الإطار الذهبي الدائري وأيقونات ذهبية موحدة وحالات تعطيل واضحة (نسخ/قص بلا تحديد، لصق بلا محتوى). زر الحافظة فيه يفتح لوحة الحافظة ولا يلصق أبدًا — اللصق بزر اللصق وحده.
- The edit toolbar now toggles from its “شريط التحرير” settings tile: it appears above the letters with saved state and hides on a second tap or its close button, in the black pill shape with thin gold frame, uniform gold icons and clear disabled states (copy/cut without a selection, paste with an empty clipboard). Its clipboard button opens the clipboard panel and never pastes — only the paste button pastes.
- دبوس التثبيت بالحافظة يتميّز فورًا: المثبت دبوس ممتلئ ذهبي غامق وصف بإطار ذهبي وخلفية أدفأ، وغير المثبت دبوس مفرّغ باهت.
- Pinned clipboard items now stand out at a glance: filled dark-gold push-pin plus a gold-framed warmer row, versus a hollow faded pin when unpinned.
- مفتاح 123 بالصف السفلي يدخل لوحة الأرقام الكبيرة بضغطة عادية مباشرة (لا ضغط مطول ولا صفحة رموز أولًا)؛ الرموز من @؟!، ومن لوحة الأرقام @؟! للرموز وابج/ABC للحروف.
- The bottom-row 123 key now opens the big number pad with a plain tap (no long-press, no symbols page first); symbols stay on @؟!, and from the pad @؟! goes to symbols and ابج/ABC back to letters.
- تدقيق بصري شامل بنظام مقاسات واحد (حشوة جانبية 6dp، فجوات 3dp، شريط 46dp، أيقونات شريط 24dp وبلاطات 32dp، زوايا 12dp): إصلاح قص حروف ض/ش على الصفوف الضيقة، أسماء بلاطات الإعدادات، فيض لوحة الأرقام والحاسبة عن مساحتهما، وتوحيد الحشوات والأيقونات بكل اللوحات.
- Full visual audit under one sizing system (6dp side padding, 3dp gaps, 46dp bars, 24dp bar icons, 32dp tile icons, 12dp corners): fixed ض/ش letter clipping on narrow rows, settings tile labels, number-pad and calculator overflow, and unified padding/icons across panels.

## v4.1
- لوحة أرقام كبيرة: عمود رموز جانبي قابل للتمرير، أرقام كبيرة، عمود ذهبي (حذف متكرر، ١٢٣٤ لتبديل الأرقام عربية/غربية، مسافة، @؟!، زر بحث/إدخال) وفقاعة معاينة. الدخول بضغط مطول على 123 أو من الإعدادات أو زر «أرقام» بصفحة الرموز.
- Big number pad: scrollable side symbol column, large digits, gold action column (repeating delete, ١٢٣٤ Arabic/Western digit toggle, space, @؟!, search/enter action) and a preview bubble. Open by long-pressing 123, from settings, or the symbols-page button.
- الإعدادات شبكة بلاطات ذهبية كبيرة داخل الكيبورد نفسه، كل بلاطة تضبط إعدادها داخل اللوحة (شكل/خط/حجم/صوت/إضاءة/لغات/صف أرقام/مؤشر/شريط أدوات/تصحيح/زخرفة/حرف كبير/تمرير/يد واحدة/أسئلة/قيمنا/تابعنا/مشاركة/تقرير أخطاء) و«المزيد من الإعدادات» وحده يفتح التطبيق. حاسبة داخل اللوحة نتيجتها تُدرج.
- Settings are a large gold tile grid inside the keyboard itself; every tile adjusts its setting in-panel (shape/font/size/sound/light/languages/number row/cursor/toolbar/correction/decoration/caps/swipe/one-hand/FAQ/rate/follow/share/bug report) and only “more settings” opens the app. Built-in calculator whose result can be inserted.
- الحافظة بتبويبات (الحافظة/الجمل المستخدمة/جمل مزخرفة/المفضلة) مع تثبيت وقائمة عنصر (لصق/تعديل/حذف) وشريط سفلي (حذف الكل بتأكيد والمثبت يبقى، إعدادات، قفل يوقف الحفظ، إضافة جملة، رجوع). شريط التحرير يظهر داخل اللوحات، وشاشة الحروف تبقى شريطًا واحدًا.
- Clipboard tabs (history/used sentences/decorated/favourites) with pinning, per-item paste/edit/delete, and a bottom bar (confirmed clear-all keeping pinned items, settings, save lock, add sentence, back). The edit toolbar shows inside panels; the letters screen keeps one top bar.
- حدود صادقة: الترجمة مشاركة نص لتطبيق يختاره المستخدم (لا إنترنت)، والتمرير انزلاق يبدّل الحرف لا كتابة كلمة بسحبة واحدة، ولا بلاطة كيبورد متحرك.
- Honest limits: translation shares text to an app the user picks (no internet), swipe is slide-to-replace-letter not full glide typing, and there is no moving-keyboard tile.

## v4.0
- إعادة بناء الواجهة بتناسب الكيبوردات الحقيقية: شريط علوي واحد (~46dp) بقائمة أدوات وثلاث خانات اقتراحات وإيموجي وميكروفون، بدل شريطي أدوات + شريط اقتراحات.
- Rebuilt to real-keyboard proportions: one top bar (~46dp) with a tools menu, three suggestion slots, emoji and microphone, replacing two toolbars plus a suggestion strip.
- صفوف حروف ~56dp وصف سفلي ~54dp وحروف كبيرة عريضة؛ الارتفاع الكلي ~268dp. لوحة أدوات مؤقتة تحل محل المفاتيح (تحرير/حافظة/عبارات/زخرفة/تشكيل/وجوه/إعدادات) وزر رجوع للحروف.
- Letter rows ~56dp, bottom row ~54dp, large bold letters; ~268dp total. A temporary tools panel replaces the keys (editing/clipboard/phrases/decoration/diacritics/faces/settings) with a back-to-letters button.
- صف سفلي بسيط بمسافة واسعة جدًا وكرة لغة، بلا سهمي مؤشر؛ مفاتيح بتدرج لامع وظل وحد ذهبي أوضح، وفقاعة معاينة حرف أكبر.
- Simple bottom row with a very wide space bar and globe key, no cursor arrows; glossy gradient keys with shadow and clearer gold borders, larger key-preview bubble.
- سحب المسافة يمينًا/يسارًا يبدّل اللغة عربي ⇄ English مرة واحدة لكل سحبة (اسم اللغة مكتوب على المسافة)، بلا تحريك مؤشر وبلا زر توسيع/تجميع ظاهر؛ الكيبورد ثابت مكانه.
- Swiping the space bar switches Arabic ⇄ English once per swipe (language name shown on the space bar); no cursor-drag, no visible expand/one-hand button, the keyboard never moves.

## v3.1
- أيقونات واجهة حقيقية مستوردة من مكتبة Material Symbols الرسمية من Google (الأسلوب المستدير، Apache-2.0) بدل الأشكال المرسومة بالكود: شريطا التحرير والأدوات والمفاتيح الخاصة وزر التوسيع وأزرار اللوحات.
- Real interface icons imported from Google's Material Symbols library (rounded, Apache-2.0) replacing hand-drawn shapes: edit/tools toolbars, special keys, expand button and panel buttons.
- حجم أيقونات موحد وذهبي أهدأ ووهج خطوط وحدود أخف لراحة العين، بلا تغيير في التخطيطات أو المميزات أو السلوك.
- Uniform icon size, calmer gold and softer sheen/borders for eye comfort; no layout, feature or behaviour change.

## v3.0
- ثيم «أسود ذهبي فاخر» افتراضيًا وتخطيط عربي 11/11/10 مع تلميحات أرقام وبدائل بالضغط المطول.
- Royal black/gold theme by default and an 11/11/10 Arabic layout with digit hints and long-press alternates.
- شريط تحرير علوي (تحديد الكل، نسخ، قص، لصق، أسهم مؤشر، سجل حافظة، وضع تحديد) وشريط أدوات (إعدادات، وجوه مدمجة، إيموجي، تشكيل، زخرفة، تبديل لغة En/ع).
- Edit toolbar (select all, copy, cut, paste, cursor arrows, clipboard history, select mode) and tools toolbar (settings, built-in faces, emoji, diacritics, decoration, En/ع language switch).
- صفحتا رموز جديدتان وميكروفون على المسافة بالضغط المطول؛ الثيمات والتخطيطات القديمة باقية في الإعدادات.
- Two new symbol pages and a space-bar microphone on long press; old themes and layouts remain in settings.

## v2.1
- قسم «معلوماتي» في الرئيسية: واتساب وتيليغرام وإنستغرام ويوتيوب وقناة تيليغرام وGitHub بأيقونات ملونة.
- “My info” section on the home screen: WhatsApp, Telegram, Instagram, YouTube, Telegram channel and GitHub with coloured icons.

## v2.0
- ترتيب حروف الجوال 10/10/9 افتراضيًا وكتابة فورية عند اللمس.
- Mobile 10/10/9 layout by default and type-on-touch-down.
- اقتراح الكلمة التالية، حافظة محلية، صفوف عبارات وزخارف قابلة للتحرير.
- Next-word suggestions, local clipboard, editable phrase/decoration rows.
- مقاسات قابلة للضبط ووضع يد واحدة.
- Adjustable sizing and one-handed mode.

## v1.0
- أول إصدار: كيبورد عربي/إنجليزي يعمل بالكامل على الجهاز.
- First release: Arabic/English keyboard, fully on-device.
