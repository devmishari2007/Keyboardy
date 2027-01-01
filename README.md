# كيبوردي — Keyboardy

**لوحة مفاتيح عربية/إنجليزية خفيفة لأندرويد، تعمل بالكامل على الجهاز**
**A lightweight Arabic/English Android keyboard that works entirely on-device**

كيبوردي خدمة إدخال (InputMethodService) بكود واسم وأيقونة خاصة بالمشروع،
وأيقونات واجهة مستوردة من مكتبة Material Symbols الرسمية (Apache-2.0). كل البيانات محلية على هاتفك، والصلاحية الوحيدة
هي الاهتزاز.

Keyboardy is an input method service with its own code, name and icon,
using interface icons imported from Google's Material Symbols library
(Apache-2.0). All data stays on your phone, and its only permission is
vibration.

## المزايا / Features

- **أيقونات Material Symbols حقيقية في v3.1** بدل الأشكال المرسومة،
  بحجم موحد وذهبي أهدأ ووهج أخف لراحة العين، بلا تغيير في السلوك.
- **Real Material Symbols icons in v3.1** replacing hand-drawn shapes,
  uniform size, calmer gold and softer glow for eye comfort.
- **ثيم أسود ذهبي فاخر وتخطيط عربي 11/11/10** افتراضيًا، مع
  شريط تحرير (نسخ/قص/لصق/تحديد/مؤشر) وشريط أدوات (وجوه، إيموجي، تشكيل،
  زخرفة، En/ع) وصفحتي رموز. الثيمات والتخطيطات القديمة باقية في الإعدادات.
- **Royal black/gold theme and 11/11/10 Arabic layout** by default, with an edit toolbar, a tools toolbar and two symbol pages. Old
  themes and layouts remain in settings.

- **ترتيب حروف الجوال 10/10/9** افتراضيًا، مع خيار قياسي 101، والحروف
  الناقصة والأرقام بالضغط المطول.
- **Mobile 10/10/9 letter layout** by default, optional standard 101 layout,
  missing letters and digits on long press.
- **كتابة فورية عند لمس الحرف** مع انزلاق بين المفاتيح، وحذف متكرر
  متسارع يتحول لحذف كلمات.
- **Type on touch-down** with slide-between-keys, and accelerating repeat
  delete that grows into word delete.
- **اقتراحات تتعلم محليًا** بما فيها اقتراح الكلمة التالية، وحافظة بسجل
  محلي اختياري أثناء الاستخدام فقط.
- **Suggestions that learn locally**, including next-word prediction, and an
  optional local clipboard history active only while typing.
- **صفوف اختيارية**: عبارات سريعة، إيموجي، زخارف عربية/إنجليزية قابلة
  للتحرير، وزر زخرفة يبدل النمط كل ضغطة.
- **Optional rows**: quick phrases, emoji, editable Arabic/English
  decorations, and a decorate button that cycles styles per tap.
- **مقاسات قابلة للضبط**: ارتفاع الصفوف والفجوات وحجم الشريط وخطوط
  الحروف، ووضع يد واحدة يمين/يسار.
- **Adjustable sizing**: row height, gaps, suggestion-bar size and key
  fonts, plus one-handed mode for either side.
- **إدخال صوتي** عبر متعرف النظام، وصورة خلفية ونسخ احتياطي عبر منتقي
  ملفات النظام — بلا صلاحية ميكروفون أو تخزين.
- **Voice input** through the system recognizer, background image and
  backup through the system file picker — no microphone or storage
  permission.

## الخصوصية / Privacy

- الصلاحية الوحيدة: `VIBRATE`. لا إنترنت، لا إعلانات، لا تتبع.
- Only permission: `VIBRATE`. No internet, no ads, no tracking.
- ما تكتبه لا يغادر هاتفك؛ التعلم والحافظة محليان ويمكن مسحهما.
- Nothing you type leaves your phone; learning and clipboard data are local
  and can be cleared.

## البناء / Building

المتطلبات: JDK 17 وAndroid SDK (build-tools 34). البناء بدون Gradle:

Requirements: JDK 17 and the Android SDK (build-tools 34). No Gradle:

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
./build.sh            # ينتج Keyboardy.apk / produces Keyboardy.apk
./tests/run-tests.sh  # اختبارات المنطق / logic tests
```

عند أول بناء يولّد السكربت مفتاح توقيع خاصًا بك (`keyboard-release.p12`
و`signing.properties`) — احتفظ بهما خارج Git ولا تشاركهما؛ بدونهما لا
يمكن تحديث نسخة مثبتة بمفتاح مختلف.

On first build the script generates your own signing key
(`keyboard-release.p12` and `signing.properties`) — keep both out of Git
and never share them; without them an installed copy cannot be updated
under a different key.

## المطور والتواصل / Developer & contact

**Dev Mishari** — واتساب [WhatsApp](https://wa.me/967784419191) · تيليغرام [@TheLoneSpider](https://t.me/TheLoneSpider) · [قناة تيليغرام / Telegram channel](https://t.me/TheLoneSpiderDev) · إنستغرام [@dev_mishari](https://instagram.com/dev_mishari) · يوتيوب [@thelonespiderdev](https://youtube.com/@thelonespiderdev) · GitHub [devmishari2007/Keyboardy](https://github.com/devmishari2007/Keyboardy)

## الرخصة / License

MIT — انظر [LICENSE](LICENSE). أيقونات Material Symbols من Google بموجب
Apache-2.0 — انظر [NOTICE.md](NOTICE.md).
MIT — see [LICENSE](LICENSE). Material Symbols icons by Google under
Apache-2.0 — see [NOTICE.md](NOTICE.md).
