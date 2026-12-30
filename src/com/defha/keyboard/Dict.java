package com.defha.keyboard;

/** Built-in starter dictionaries (common everyday words, written for this app).
 *  Order matters: earlier words rank higher in suggestions. */
public final class Dict {
    private Dict() {}

    public static final String[] ARABIC = (
        "السلام عليكم ورحمة الله وبركاته شكرا جزيلا مرحبا أهلا وسهلا صباح الخير مساء النور " +
        "كيف حالك أنا بخير الحمد لله إن شاء الله ما شاء الله بإذن الله الحمدلله " +
        "نعم لا من فضلك لو سمحت آسف عفوا تمام حسنا طيب ماشي حاضر أكيد طبعا ممكن " +
        "اليوم غدا أمس الآن بعدين قبل بعد عندما إذا لكن لأن حتى أيضا كمان جدا كثير قليل " +
        "هذا هذه ذلك تلك هو هي نحن أنتم هم أنت أنا عندي عندك معي معك فيه فيها عليه عليها " +
        "البيت العمل المدرسة الجامعة السوق الشارع المدينة القرية البلد الوقت الساعة اليوم " +
        "الأسبوع الشهر السنة الصباح المساء الليل الظهر العصر المغرب الفجر " +
        "أريد أحتاج أقدر أستطيع أعرف أفهم أقول أكتب أقرأ أذهب آتي أرجع أنام أصحى آكل أشرب " +
        "كتاب قلم هاتف جوال كمبيوتر سيارة باب نافذة غرفة مطبخ حمام مكتب كرسي طاولة سرير " +
        "ماء قهوة شاي عصير خبز أرز لحم دجاج سمك فاكهة خضار حليب سكر ملح " +
        "كبير صغير جديد قديم سريع بطيء جميل حلو زين ممتاز رائع سهل صعب مهم ضروري " +
        "أخي أختي أمي أبي صديقي صديقتي زوجي زوجتي ابني بنتي عائلتي أهلي الناس الرجل المرأة الولد البنت " +
        "الله محمد رسول القرآن الإسلام الصلاة المسجد الدعاء الجنة النار " +
        "المال الفلوس السعر رخيص غالي مجانا خصم شراء بيع حساب بنك " +
        "الرقم العنوان الاسم العمر التاريخ الموعد الاجتماع الدرس الامتحان النتيجة النجاح " +
        "السفر الرحلة الطائرة المطار الفندق الحجز التذكرة الجواز " +
        "الصحة الطبيب المستشفى الدواء المرض الألم التعب الراحة النوم " +
        "الحب القلب الروح الحياة الموت الفرح الحزن السعادة الضحك البكاء " +
        "الأول الثاني الثالث الأخير كل بعض أي شيء كل شيء لا شيء أحد " +
        "يمين يسار فوق تحت أمام خلف جنب داخل خارج قريب بعيد هنا هناك أين متى لماذا كيف كم ماذا من " +
        "واحد اثنان ثلاثة أربعة خمسة ستة سبعة ثمانية تسعة عشرة مئة ألف " +
        "أحب أكره أفضل أتمنى أرجو أعتقد أظن يمكن لازم يجب المفروض " +
        "رسالة صورة فيديو ملف رابط موقع تطبيق برنامج لعبة أغنية فيلم خبر " +
        "كلام كلمة جملة سؤال جواب معنى ترجمة لغة عربي إنجليزي " +
        "مشكلة حل سبب نتيجة طريقة شكل نوع جزء بداية نهاية وسط " +
        "قوة ضعف نور ظلام أرض سماء بحر جبل نهر شمس قمر نجم مطر ريح " +
        "أحمر أزرق أخضر أصفر أبيض أسود وردي ذهبي فضي بنفسجي برتقالي رمادي بني " +
        "سعيد حزين غاضب خائف متفاجئ متعب جوعان عطشان مريض مشغول فاضي جاهز " +
        "تفضل ادخل اخرج اجلس قم انتظر اسمع انظر تكلم اسكت ساعدني " +
        "مبروك بالتوفيق حظ سعيد عيد ميلاد سنة جديدة رمضان كريم تقبل الله " +
        "تصبح على خير إلى اللقاء مع السلامة وداعا أراك قريبا انتبه لنفسك " +
        "والله بالله يا رب آمين سبحان الله الله أكبر لا إله إلا الله استغفر الله " +
        "يعني بس خلاص يعني تمام التمام على طول دائما أبدا أحيانا غالبا نادرا " +
        "شوي شوية بسرعة بهدوء مع بعض لوحدي سويا جميعا واحد واحد " +
        "أمسك خذ أعطني هات جيب وديني وصلني قابلني كلمني ارسل لي " +
        "فكرة موضوع قصة حكاية مثال مثل غير آخر نفس ذات عين " +
        "حقيقة كذب صدق خطأ صح غلط حق باطل عدل ظلم خير شر"
    ).split(" ");

    public static final String[] ENGLISH = (
        "the of and a to in is you that it he was for on are as with his they i at be this have from or one had by words but not what all were we when your can said there use an each which she do how their if will up other about out many then them these so some her would make like him into time has look two more write go see number no way could people my than first water been call who oil its now find long down day did get come made may part " +
        "hello hi thanks thank you please sorry yes no okay ok good morning night today tomorrow yesterday now later soon " +
        "love like want need know think feel see hear speak talk say tell ask help work play eat drink sleep wake " +
        "home house work school phone computer car book money time day week month year people man woman child friend family " +
        "happy sad good bad big small new old fast slow easy hard important beautiful great nice fine ready busy free " +
        "what where when why how who which can could would should will shall may might must " +
        "i you he she we they me him her us them my your his our their mine yours " +
        "and but or if because so then than too very just also only even still already always never sometimes often " +
        "one two three four five six seven eight nine ten hundred thousand first second third last " +
        "red blue green yellow white black pink gold silver purple orange gray brown " +
        "food water coffee tea bread rice meat chicken fish fruit milk sugar " +
        "go come get take give make do say see know think want look use find tell become leave feel put bring begin keep hold write stand hear let mean set meet run pay sit speak lie lead read grow lose fall send build understand draw break spend cut rise drive buy wear choose " +
        "message photo video file link site app game song movie news word question answer language english arabic " +
        "problem solution reason result way kind part start end middle right left up down front back inside outside near far here there " +
        "congratulations welcome goodbye see you soon take care good luck happy birthday " +
        "really actually maybe probably definitely certainly exactly almost quite rather pretty " +
        "something anything nothing everything someone anyone everyone nobody somebody " +
        "about above across after against along among around before behind below beside between beyond during inside into like near off onto over past through under until upon within without"
    ).split(" ");

    /** Common quick-fix replacements applied when the user finishes a word. */
    public static final String[][] QUICK_FIXES = {
        {"teh", "the"}, {"adn", "and"}, {"taht", "that"}, {"wiht", "with"},
        {"recieve", "receive"}, {"adress", "address"}, {"seperate", "separate"},
        {"occured", "occurred"}, {"definately", "definitely"}, {"enviroment", "environment"},
        {"goverment", "government"}, {"untill", "until"}, {"wich", "which"},
        {"thier", "their"}, {"freind", "friend"}, {"beleive", "believe"},
        {"انشاء", "إن شاء"}, {"ان شاء الله", "إن شاء الله"}, {"ماشاء", "ما شاء"},
        {"الحمدالله", "الحمد لله"}, {"جزاك الله خير", "جزاك الله خيرًا"},
        {"شكرن", "شكرًا"}, {"اهلا", "أهلًا"}, {"مرحبن", "مرحبًا"},
    };

    public static final String[] DEFAULT_SMILEYS = {
        "😀","😁","😂","🤣","😊","😍","😘","😎","🤔","😴","😢","😭","😡","🥺","😱","🤯",
        "👍","👎","👏","🙏","💪","🔥","❤️","💔","✨","⭐","🎉","🎁","🌹","☕","🍰","⚽",
        ":-)",";-)",":-D",":-P",":-O",":-(",":-*",":-|","<3","^_^","T_T","o_O",":-)","xD","B-)",":-S",
        "🌙","☀️","🌧️","❄️","🌸","🍎","🚗","✈️","🏠","📱","💻","📚","✏️","⏰","💰","✅"
    };

    public static final String[] DEFAULT_DOMAINS = {
        ".com", ".net", ".org", ".info", ".edu", ".gov", ".io", ".me",
        "@gmail.com", "@hotmail.com", "@yahoo.com", "@outlook.com", ".sa", ".ye", ".eg", ".ae"
    };

    public static final String[][] DEFAULT_AUTOTEXT = {
        {"سس", "السلام عليكم ورحمة الله وبركاته"},
        {"وع", "وعليكم السلام ورحمة الله وبركاته"},
        {"شك", "شكرًا جزيلًا لك"},
        {"جز", "جزاك الله خيرًا"},
        {"انش", "إن شاء الله"},
        {"مش", "ما شاء الله"},
        {"صب", "صباح الخير"},
        {"مس", "مساء الخير"},
        {"brb", "be right back"},
        {"omw", "on my way"},
        {"thx", "thanks a lot"},
        {"gm", "good morning"},
    };

    public static final String[] EMOJI_CATEGORIES = {
        "وجوه", "إيماءات", "قلوب ورموز", "طبيعة", "طعام", "أشياء"
    };

    public static final String[][] EMOJI = {
        {"😀","😁","😂","🤣","😃","😄","😅","😆","😉","😊","😋","😎","😍","😘","🥰","😗",
         "🙂","🤗","🤩","🤔","🤨","😐","😑","🙄","😏","😣","😥","😮","🤐","😯","😪","😫",
         "🥱","😴","😌","😛","😜","😝","🤤","😒","😓","😔","😕","🙃","🤑","😲","☹️","🙁",
         "😖","😞","😟","😤","😢","😭","😦","😧","😨","😩","🤯","😬","😰","😱","🥵","🥶",
         "😳","🤪","😵","😡","😠","🤬","😷","🤒","🤕","🤢","🤮","🥴","😇","🥳","🥺","🤠"},
        {"👍","👎","👌","✌️","🤞","🤟","🤘","👏","🙌","👐","🤲","🤝","🙏","✍️","💪","🦾",
         "👈","👉","👆","👇","☝️","✋","🤚","🖐️","🖖","👋","🤙","👀","👁️","🧠","🦷","👂"},
        {"❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕","💞","💓","💗","💖",
         "💘","💝","💟","☮️","✝️","☪️","🕉️","☸️","✡️","🔯","🕎","☯️","☦️","🛐","⛎","♈",
         "⭐","🌟","✨","⚡","🔥","💥","💫","💦","💨","🎉","🎊","🎈","🎁","🏆","🥇","🎖️"},
        {"🌸","🌹","🌺","🌻","🌼","🌷","🌱","🌿","🍀","🌳","🌴","🌵","🍁","🍂","🍃","🌍",
         "🌙","⭐","☀️","⛅","☁️","🌧️","⛈️","🌩️","❄️","☃️","🔥","💧","🌊","🐶","🐱","🐭",
         "🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🐔","🐧","🐦","🦉","🦋"},
        {"🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍒","🍑","🥭","🍍","🥥","🥝","🍅",
         "🥑","🍆","🥔","🥕","🌽","🌶️","🥒","🥬","🧄","🧅","🍞","🥐","🍔","🍟","🍕","🌭",
         "🍗","🍖","🍤","🍣","🍦","🍰","🎂","🍫","🍬","☕","🍵","🥤","🍺","🍷","🥛","🍯"},
        {"⚽","🏀","🏈","⚾","🎾","🏐","🎱","🏓","🏸","🥅","🏆","🎮","🎲","🎯","🎸","🎹",
         "🚗","🚕","🚌","🚑","🚒","🚓","✈️","🚀","🚁","🚲","🏠","🏢","🏥","🏦","🏨","⛪",
         "⌚","📱","💻","⌨️","🖥️","📷","📺","🔋","💡","🔦","📚","✏️","✂️","🔑","💰","💎"}
    };

    // ---- v2.0: quick rows + decorated phrases (written for this app) ----

    public static final String[] DEFAULT_QUICK_PHRASES = {
        "السلام عليكم 🌿", "صباح النور ☀️", "مساء الورد 🌙", "شكرًا من القلب 🤍",
        "إن شاء الله", "ما شاء الله ✨", "تمام التمام 👍", "ههههه 😂",
        "أهلًا وسهلًا", "تصبح على خير 🌙"
    };

    public static final String[] DEFAULT_QUICK_EMOJI = {
        "😂", "❤️", "🔥", "👍", "🙏", "😍", "😭", "🤔", "👏", "✨", "🌹", "☕"
    };

    public static final String[] DEFAULT_DECOR = {
        "ـ✦ـ", "ـ❀ـ", "ـ♡ـ", "ـ✿ـ", "ـ☾ـ", "ـ★ـ", "ـ❋ـ", "ـ۞ـ", "ـ✧ـ", "ـ❁ـ"
    };

    public static final String[] PHRASE_CATEGORIES = {
        "سلام وترحيب", "ضحك ووناسة", "حب ومشاعر", "حالات ودعاء"
    };

    public static final String[][] DEFAULT_PHRASES = {
        {"ـ✦ السلام عليكم ورحمة الله ✦ـ", "أهلًا وسهلًا بكم 🌿", "صباحكم نور وسرور ☀️",
         "مساؤكم ورد وياسمين 🌙", "حيّاكم الله جميعًا 🤍"},
        {"هههههه ضحكتني 😂", "يا ساتر 😂🔥", "تمام التمام 👍✨",
         "خلاص فصلت 🤣", "أحلى وناسة معكم 🎉"},
        {"من القلب للقلب 🤍", "وجودك يفرق كثيرًا 🌹", "أنت الأجمل دائمًا ✨",
         "كل الحب والتقدير 💐", "قلبي معك دائمًا ♡"},
        {"الحمد لله على كل حال 🌿", "يا رب توفيقك ورضاك 🤲", "إن شاء الله خير ✨",
         "الصبر مفتاح الفرج 🌙", "الله يبارك فيكم جميعًا 🤍"}
    };
}
