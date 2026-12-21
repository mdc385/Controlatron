<div align="center" dir="rtl">

<img src="res/drawable-nodpi/app_icon.png" alt="Controlatron" width="150" />

# Controlatron

**حوّل هاتف أندرويد إلى يد تحكم ألعاب Bluetooth HID سريعة الاستجابة — مكتوبة بلغة Rust ومملوكة لك.**

[![آخر إصدار](https://img.shields.io/badge/release-v9.3--rust-6C5CE7?style=for-the-badge&logo=github)](https://github.com/mdc385/Controlatron/releases/tag/v9.3-rust)
[![المنصة](https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-التحميل)
[![المحرك](https://img.shields.io/badge/engine-Rust%20%C2%B7%20tiny--skia%20%C2%B7%20rustybuzz-FF7043?style=for-the-badge&logo=rust&logoColor=white)](docs/ARCHITECTURE.md)
[![اللغات](https://img.shields.io/badge/languages-9-00B894?style=for-the-badge&logo=googletranslate&logoColor=white)](#-اللغات)
[![الرخصة](https://img.shields.io/badge/license-Source--Available%20%C2%B7%20No%20Resale-E17055?style=for-the-badge)](LICENSE)
[![المالك](https://img.shields.io/badge/owner-Mouhamed%20Dhia%20Chemkhi%20%C2%B7%20Xoventic-2D3436?style=for-the-badge)](https://github.com/mdc385)

[English](README.md) · **العربية**

</div>

---

<div dir="rtl">

## 📸 معاينة

<table>
<tr>
<td align="center"><img src="docs/images/screenshots/pad.png" alt="شاشة اليد" width="420" /><br/><b>🎮 اليد</b><br/><sub>يد تحكم بأسلوب أجهزة الألعاب مطابقة بالبكسل لنسخة Java v8.1</sub></td>
<td align="center"><img src="docs/images/screenshots/menu.png" alt="القائمة الجانبية" width="420" /><br/><b>📂 القائمة</b><br/><sub>حالة الاتصال والإعدادات الجاهزة والاختصارات</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/themes.png" alt="السمات" width="420" /><br/><b>🎨 السمات</b><br/><sub>5 سمات متدرجة وألوان تمييز</sub></td>
<td align="center"><img src="docs/images/screenshots/feel.png" alt="إعدادات الإحساس" width="420" /><br/><b>🎛️ الإحساس</b><br/><sub>المنطقة الميتة والمنحنيات والتبديل ومعدل الإرسال</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/screenshots/languages.png" alt="قائمة اللغات" width="420" /><br/><b>🌍 اللغات</b><br/><sub>9 لغات مع دعم كامل للعربية من اليمين لليسار</sub></td>
<td align="center"><img src="docs/images/screenshots/system.png" alt="تبويب النظام" width="420" /><br/><b>⚙️ النظام</b><br/><sub>بدء التشغيل والاهتزاز وحول التطبيق والملكية</sub></td>
</tr>
</table>

> الصور مأخوذة من محاكي أندرويد (API 35، 2400×1080).

---

## ✨ ما هو Controlatron؟

يحوّل Controlatron هاتف أندرويد إلى **يد تحكم ألعاب Bluetooth HID**
لاسلكية يراها أي كمبيوتر أو لعبة أو محاكي كيد تحكم عادية. الواجهة كاملة —
اليد والقوائم والإعدادات والنصوص — مرسومة بلغة Rust باستخدام `tiny-skia`
ومُشكَّلة بـ `rustybuzz`، بدون إطار واجهة Java وبدون WebView وبدون إعلانات.
اليد نسخة مطابقة بالتصميم والقياسات لتطبيق Java v8.1، وتم التحقق منها بكسلًا
ببكسل.

<table>
<tr>
<td width="33%" valign="top">

### 🎮 يد تحكم HID حقيقية
يعمل كجهاز Bluetooth HID قياسي مع تقرير رقم 1 وتقرير خرج للاهتزاز
وتقرير ميزة 3. التقرير من 7 بايت يمنح الكمبيوتر يد تحكم حقيقية — بدون
أي برنامج تعريف على الكمبيوتر.

</td>
<td width="33%" valign="top">

### ⚡ استجابة فائقة
معدل إرسال 125 / 250 / 500 هرتز، وإطار كل 8 ملي ثانية، وطبقة ثابتة
مخزّنة مؤقتًا وإعادة رسم المناطق المتغيّرة فقط. تُرسل حركة العصا عند
تغيّرها والأزرار فورًا.

</td>
<td width="33%" valign="top">

### 🎨 تصميم متقن
5 سمات متدرجة، وأشكال أزرار Nintendo
وXbox وPlayStation، وعصي متناسقة، وأزرار مجسّمة اختيارية.

</td>
</tr>
<tr>
<td valign="top">

### 🕹️ مضبوطة لكل لعبة
8 إعدادات جاهزة — Default وFPS وRacing وCasual وFighting وRetro وMOBA
وPlatformer — تغيّر إحساس العصا والمنطقة الميتة والمنحنى والتبديل ومعدل
الإرسال بلمسة واحدة.

</td>
<td valign="top">

### 🌍 9 لغات
العربية · English · 中文 · Español · Français · Deutsch · Português ·
Русский · Türkçe. العربية كاملة من اليمين إلى اليسار مع شاشة بداية
بخط عربي خطّي جميل.

</td>
<td valign="top">

### 🔄 تحديث تلقائي
عند نشر إصدار جديد على GitHub Releases يظهر صف **التحديث** في الإعدادات ←
النظام — بدون أي نافذة تقاطع اللعب. بلمسة واحدة ينزّل التطبيق ملف APK
المطابق للنسخة المثبّتة (شامل أو arm64 أو armv7)، ويفتح مثبّت أندرويد،
ويعيد فتح التطبيق بعد التحديث.

</td>
</tr>
</table>

---

## 📥 التحميل

احصل على أحدث ملفات APK من [**إصدار v9.3-rust**](https://github.com/mdc385/Controlatron/releases/tag/v9.3-rust).
كل إصدار يتضمّن **ثلاثة ملفات APK**:

| الملف | المكتبات الأصلية | يُستخدم على |
| --- | --- | --- |
| [**Controlatron-Rust-v9.3.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.3-rust/Controlatron-Rust-v9.3.apk) | `arm64-v8a` + `armeabi-v7a` + `x86_64` | كل الهواتف والمحاكيات — **موصى به** |
| [**Controlatron-Rust-v9.3-arm64.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.3-rust/Controlatron-Rust-v9.3-arm64.apk) | `arm64-v8a` | الهواتف الحديثة 64-بت (حجم أصغر) |
| [**Controlatron-Rust-v9.3-armv7.apk**](https://github.com/mdc385/Controlatron/releases/download/v9.3-rust/Controlatron-Rust-v9.3-armv7.apk) | `armeabi-v7a` | الهواتف القديمة 32-بت |

كل ملف موقّع (v1 + v2 + v3) بمفتاح إصدار Controlatron ومُحاذى بـ
`zipalign -P 16`.

**المتطلبات:** أندرويد 10 (API 29) أو أحدث، وبلوتوث، وكمبيوتر أو جهاز
يقبل يد تحكم Bluetooth HID.

### التثبيت

1. نزّل ملف APK المناسب لهاتفك (أو النسخة الشاملة إن لم تكن متأكدًا).
2. افتحه على الهاتف واسمح بالتثبيت من هذا المصدر.
3. شغّل **Controlatron** واسمح بإذن الأجهزة القريبة / البلوتوث.
4. اضغط **اقترن بجهاز كمبيوتر** ثم اقترن بـ "Controlatron" من إعدادات
   البلوتوث في الكمبيوتر. سيعيد الاتصال تلقائيًا في المرة القادمة.

> **إذا كنت على v9.2 أو أقدم:** الإصدار v9.3 يستخدم مفتاح توقيع جديدًا.
> احذف التطبيق القديم مرة واحدة ثم ثبّت ملف APK الجديد. التحديثات القادمة
> تعمل عاديًا؛ وإذا تغيّر المفتاح مرة أخرى، يحفظ التطبيق ملف APK الجديد في
> التنزيلات ويعرض إزالة النسخة القديمة.

---

## 🧩 الميزات

### 🎮 اليد
- 18 عنصر تحكم: A/B/X/Y وD-pad وL/R وZL/ZR وL3/R3 وPLUS وMINUS وHOME
  وCAPTURE وMENU مع عصاين تناظريتين.
- لمس متعدد بإصبع واحد لكل عنصر تحكم — لا يمكن لإصبع ثانٍ سحب العصا أو
  الزر.
- عصا متحركة (تتبع الإصبع داخل دائرة محدودة) أو ثابتة، مع ضبط مدى العصا
  ومدى المقبض والمنطقة الميتة.
- وضع التركيز يخفي العناصر غير الضرورية لشاشة نظيفة.
- يمكن نقل زر MENU إلى اليسار لتناسب اليد اليمنى أو اليسرى.
- أحجام قابلة للضبط للوحة والعصا والأزرار وزر القائمة.

### 🎨 المظهر
- 5 سمات متدرجة.
- أشكال Nintendo وXbox وPlayStation للأزرار والتسميات، مع شكل عصا تلقائي
  أو مخصص.
- أزرار مجسّمة مع حركة ضغط في القائمة والإعدادات؛ وأزرار لوحة مجسّمة
  اختيارية (تجريبي).
- ضبط حجم الأزرار وحجم اللوحة وحجم الواجهة.

### 🎛️ الإحساس
- منطقة ميتة 0–30٪ و4 منحنيات استجابة: خطي، دقيق، سريع، توربو.
- عكس المحور الأفقي/العمودي، وتبديل A/B وX/Y، وتبديل L/R وZL/ZR، وتبديل
  العصوين.
- معدل الإرسال: 125 هرتز أو 250 هرتز أو 500 هرتز.
- اهتزاز اللمس بقوة ومدة قابلتين للضبط، واهتزاز الهاتف من الكمبيوتر، وزر
  **اختبار الاهتزاز**.
- 8 إعدادات ألعاب جاهزة: Default وFPS وRacing وCasual وFighting وRetro
  وMOBA وPlatformer.

### 🔄 التحديثات
- تحقق صامت عند كل تشغيل للتطبيق من أحدث إصدار على GitHub؛
  فشل التحقق لا يقاطع المستخدم أبدًا.
- الإعدادات ← النظام يعرض **يتوفر تحديث** مع الإصدار الجديد ونوع الملف
  (`universal` أو `arm64` أو `armv7`).
- يكتشف التطبيق نوع APK المثبّت حاليًا (شامل أو arm64 فقط أو armv7 فقط)
  وينزّل نفس النوع للإصدار الجديد.
- تظهر نسبة التنزيل في الصف. عند جاهزية الملف يطلب أندرويد تأكيد التثبيت.
  وبعد التثبيت يعيد التطبيق فتح نفسه تلقائيًا.
- **التحقق من التحديثات** يعيد الفحص في أي وقت؛ **محدّث** تعني أن لديك
  أحدث إصدار.
- قبل أول تحديث قد يطلب الصف **تثبيت تطبيقات غير معروفة** و**العرض فوق
  التطبيقات الأخرى**. يحتاج أندرويد إلى الإذنين: الأولى لبدء التثبيت،
  والثانية ليسمح لـ Controlatron بإعادة فتح نفسه بعد التحديث. التطبيق لا
  يرسم أي شيء فوق التطبيقات الأخرى.
- إذا صدر إصدار بمفتاح توقيع جديد يتحوّل صف التحديث إلى **التحديث يحتاج
  تثبيتًا جديدًا**. يُحفظ ملف APK في التنزيلات، والضغط على الصف يفتح نافذة
  حذف التطبيق القديم؛ بعدها ثبّت الملف من التنزيلات.

<div align="center">
<img src="docs/images/screenshots/update.png" alt="صف التحديث في الإعدادات" width="640" />
</div>

### ⚙️ النظام
- 9 لغات مع تبديل فوري ودعم كامل للعربية من اليمين إلى اليسار.
- إبقاء الشاشة مضاءة، مكان زر القائمة، إظهار شاشة البداية، إعادة الشرح.
- إحصائيات مباشرة: التقارير المرسلة، فشل الإرسال، حالة الرابط.
- حول التطبيق: المطوّر **Mouhamed Dhia Chemkhi**، الناشر **Xoventic**،
  الإصدار، المحرك، ومصدر التصميم.

### 🔗 رابط Bluetooth HID
- يسجّل التطبيق كجهاز Bluetooth HID، ويصبح قابلًا للاقتران، ويعيد الاتصال
  بالكمبيوتر المقترن.
- يرسل تقرير 7 بايت (بنفس حساب المحاور والمنطقة الميتة والمنحنى المستخدم
  في النواة الأصلية) بالمعدل المختار مع نبضة كل ثانية.
- الأزرار تُرسل فورًا دون انتظار معدل الإرسال.
- تقرير الاهتزاز من الكمبيوتر يشغّل محرك الاهتزاز في الهاتف.
- حالات واضحة في القائمة: قيد التشغيل، جاهز، متصل، منقطع، البلوتوث مغلق،
  إذن مطلوب، إعادة المحاولة.
- زر **اسمح بإذن البلوتوث** في القائمة الجانبية عندما يمنع أندرويد نافذة
  الأجهزة القريبة؛ وبعد رفضين يفتح صفحة إعدادات التطبيق.

### 🌍 اللغات
| | | | |
| --- | --- | --- | --- |
| 🇸🇦 العربية (RTL) | 🇬🇧 English | 🇨🇳 中文 | 🇪🇸 Español |
| 🇫🇷 Français | 🇩🇪 Deutsch | 🇵🇹 Português | 🇷🇺 Русский |
| 🇹🇷 Türkçe | | | |

تُشكَّل النصوص العربية وتُرتَّب من اليمين إلى اليسار داخل Rust؛ وتستخدم
الصينية مجموعات فرعية مضمّنة من خط Noto Sans SC، وتستخدم الروسية خط النظام
الاحتياطي.

---

## 🏗️ البنية

```text
app/controlatron/src
  lib.rs       حلقة NativeActivity وتوزيع اللمس وإعادة الرسم
  config.rs    الإعدادات و5 سمات والإعدادات الجاهزة وملف الحفظ
  geom.rs      هندسة اليد (معادلات Java v8.1)
  art.rs       صور PNG المضمّنة
  text.rs      rustybuzz + fontdue: العربية والصينية والروسية والتسميات
  input.rs     اختبار اللمس والعصي وملكية الإصبع
  pad.rs       طبقة اليد الثابتة المخزّنة + الطبقة الديناميكية
  ui.rs        القائمة الجانبية و4 تبويبات إعدادات والعناصر
  hid.rs       مُرمِّز تقرير HID من 7 بايت (منطقة ميتة ومنحنى)
  platform.rs  ملء الشاشة عبر JNI
  i18n.rs      جدول النصوص لـ 9 لغات
```

```text
Controlatron/
├── app/                       تطبيق أندرويد (Rust)
│   ├── AndroidManifest.xml
│   ├── build.ps1              يبني ثلاثة ملفات APK: شامل + arm64 + armv7
│   ├── android/…/HidBridge.java   جسر Bluetooth HID عبر JNI
│   └── controlatron/          حزمة Rust (src/ وCargo.toml)
├── res/                       موارد أندرويد المشتركة (أيقونات وخطوط وأصوات)
├── assets/                    أصول مشتركة (خطوط وصور الأيقونة)
├── tools/                     مولّدات الأيقونات والرسومات والخطوط
├── docs/                      البنية وسجل التطوير والتصميم والصور
├── CHANGELOG.md
├── SECURITY.md
├── THIRD_PARTY_NOTICES.md
├── LICENSE                    رخصة Controlatron لمصدر متاح
└── README.md / README.ar.md
```

تفاصيل أكثر: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## 🛠️ البناء من المصدر

**المتطلبات**

- حزمة Android SDK مع platform 35/36 وNDK (تُكتشف عبر `ANDROID_SDK_ROOT`
  أو مجلدات التثبيت القياسية)
- JDK 17 (`JAVA_HOME`)
- Rust مع الأهداف `aarch64-linux-android` و`armv7-linux-androideabi`
  و`x86_64-linux-android`
- ملف `switchpad.keystore` في جذر المشروع، وكلمة المرور في متغيّر بيئة —
  وليس في أي ملف:

```powershell
$env:SWITCHPAD_KS_PASS = '<keystore password>'
powershell -NoProfile -ExecutionPolicy Bypass -File app\build.ps1
```

يبني السكربت حزمة Rust لثلاث معماريات، ويترجم `HidBridge.java` عبر
`javac` + `d8`، ويربط الموارد عبر `aapt2`، ثم يحزم ويحاذي (`zipalign -P 16`)
ويوقّع ويتحقق من ثلاثة ملفات APK في مجلد `release/`:

- `Controlatron-Rust-v9.3.apk` (شامل)
- `Controlatron-Rust-v9.3-arm64.apk`
- `Controlatron-Rust-v9.3-armv7.apk`

بدون Gradle.

---

## 🔐 الخصوصية والأمان

- **الشبكة للتحديثات فقط.** يتصل التطبيق بـ `api.github.com` لقراءة أحدث
  إصدار وينزّل ملف APK الرسمي من `github.com`. لا يوجد أي اتصال آخر.
- **بدون حسابات أو إعلانات أو تحليلات أو متتبّعات.**
- **إعدادات محلية.** تُحفظ الإعدادات في مجلد التطبيق الخاص
  (`controlatron-rust.cfg`).
- **إذنا المثبّت وإعادة الفتح.** يُستخدم `REQUEST_INSTALL_PACKAGES` فقط
  لتسليم التحديث الرسمي المنزَّل إلى مثبّت أندرويد (يطلب أندرويد التأكيد
  دائمًا). ويُستخدم `SYSTEM_ALERT_WINDOW` («العرض فوق التطبيقات الأخرى»)
  فقط ليسمح أندرويد لـ Controlatron بإعادة فتح نفسه بعد التحديث؛ التطبيق
  لا يرسم أي نوافذ فوق التطبيقات.
- **بدون أسرار في المستودع.** تُستثنى المفاتيح وكلمات المرور والمسارات
  الشخصية؛ راجع [SECURITY.md](SECURITY.md).

---

## 📄 الرخصة

**رخصة Controlatron لمصدر متاح، الإصدار 1.0** — © 2026 Mouhamed Dhia
Chemkhi (Xoventic). جميع الحقوق محفوظة.

| مسموح | ممنوع |
| --- | --- |
| ✅ قراءة الكود المصدري ودراسته | ❌ بيع المشروع أو تأجيره أو الربح منه |
| ✅ تعديله للاستخدام الشخصي فقط | ❌ نشر المشروع أو النسخ المعدلة أو توزيعها |
| ✅ استخدام النسخ الرسمية للاستخدام الشخصي | ❌ استخدامه في أي منتج أو مشروع لم يُنشئه المالك |
| ✅ مشاركة رابط المستودع | ❌ الاستخدام التجاري أو لصالح عميل |
| ✅ الحفاظ على اسم المالك | ❌ ادّعاء الملكية أو إزالة الإشعارات |

النص الكامل: [LICENSE](LICENSE). تبقى المكوّنات مفتوحة المصدر تحت تراخيصها
الخاصة — راجع [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## 👤 المالك

<div align="center">

### Mouhamed Dhia Chemkhi
**المطوّر والمالك · Xoventic**

[![GitHub](https://img.shields.io/badge/GitHub-mdc385-181717?style=flat-square&logo=github)](https://github.com/mdc385)

جميع الأكواد والرسومات والأيقونات والأصوات والتصميم والوثائق الأصلية في
هذا المشروع ملك لـ Mouhamed Dhia Chemkhi (Xoventic).

</div>

---

<div align="center">
<sub>Controlatron v9.3-rust · صُنع بلغة Rust · <a href="README.md">Read in English</a></sub>
</div>

</div>
