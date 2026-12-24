package com.mouha.switchpad;

import android.content.Context;
import android.graphics.Typeface;

import java.util.HashMap;

/**
 * Controlatron language layer: 11 languages, same list as R-Controlatron.
 *
 * Order: Arabic, English, Chinese, Spanish, French, German, Portuguese,
 * Russian, Turkish, Italian, Dutch. The English text is the key, so a
 * missing translation falls back to English instead of showing a raw key.
 * Arabic uses Tajawal and the whole UI flips to RTL. Chinese uses Noto Sans SC.
 */
final class Strings {

    static final String[] CODES = { "ar", "en", "zh", "es", "fr", "de", "pt",
            "ru", "tr", "it", "nl" };
    static final String[] NAMES = { "\u0627\u0644\u0639\u0631\u0628\u064a\u0629",
            "English", "\u4e2d\u6587", "Espa\u00f1ol", "Fran\u00e7ais", "Deutsch",
            "Portugu\u00eas", "\u0420\u0443\u0441\u0441\u043a\u0438\u0439",
            "T\u00fcrk\u00e7e", "Italiano", "Nederlands" };

    /** 0 ar, 1 en, 2 zh, 3 es, 4 fr, 5 de, 6 pt, 7 ru, 8 tr, 9 it, 10 nl. */
    static int lang = 1;
    static boolean arabic = false;

    private Strings() { }

    private static final HashMap<String, String> AR = new HashMap<>();

    static int indexOf(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return i;
        return 1;
    }

    static String codeOf(int index) {
        if (index < 0 || index >= CODES.length) return "en";
        return CODES[index];
    }

    static String t(String en) {
        if (en == null || lang == 1) return en;
        if (lang == 0) {
            String a = AR.get(en);
            return a != null ? a : en;
        }
        String v = LangTables.tr(lang, en);
        return v != null ? v : en;
    }

    /** Arabic and Chinese UI faces. Null means the system face (Latin). */
    static Typeface face(Context context, boolean bold) {
        if (lang != 0 && lang != 2) return null;
        try {
            if (lang == 2) {
                return context.getResources().getFont(
                        bold ? R.font.notosanssc_bold : R.font.notosanssc_regular);
            }
            return context.getResources().getFont(
                    bold ? R.font.tajawal_bold : R.font.tajawal_regular);
        } catch (Throwable ignored) {
            return Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    static void load(Context context) {
        try {
            lang = indexOf(context.getSharedPreferences("switchpad", 0)
                    .getString("lang", "en"));
        } catch (Throwable ignored) {
            lang = 1;
        }
        arabic = lang == 0;
    }

    static {
        /* ---- menu -------------------------------------------------------- */
        AR.put("Play", "اللعب");
        AR.put("Customize", "التخصيص");
        AR.put("Connection", "الاتصال");
        AR.put("PLAY", "العب");
        AR.put("Back to the pad", "ارجع إلى الأزرار");
        AR.put("PAIR A PC", "اربط حاسوباً");
        AR.put("CONNECTED", "متصل");
        AR.put("SETTINGS", "الإعدادات");
        AR.put("Look, feel, layout", "المظهر والإحساس والتخطيط");
        AR.put("Theme", "السمة");
        AR.put("Background picture", "صورة الخلفية");
        AR.put("On", "مفعّل");
        AR.put("Off", "متوقف");
        AR.put("Move controls", "حرّك الأزرار");
        AR.put("Drag to place", "اسحب لتضع");
        AR.put("Layout profiles", "ملفات التخطيط");
        AR.put("Link to phone", "اربط بهاتف");
        AR.put("Pair another phone", "اربط هاتفاً آخر");
        AR.put("Rename controller", "غيّر اسم اليد");
        AR.put("FORGET THIS PC", "انسَ هذا الحاسوب");
        AR.put("FORGET SAVED PC", "انسَ الحاسوب المحفوظ");
        AR.put("RELEASE ALL INPUTS", "حرّر كل الأزرار");
        AR.put("Rust core active", "نواة Rust تعمل");
        AR.put("Java fallback", "وضع Java");
        AR.put("haptics on", "الاهتزاز مفعّل");
        AR.put("haptics off", "الاهتزاز متوقف");
        AR.put("theme", "سمة");
        AR.put("Already connected. Use FORGET to link another PC.",
                "متصل الآن. استخدم «انسَ» لربط حاسوب آخر.");

        /* ---- settings shell --------------------------------------------- */
        AR.put("Settings", "الإعدادات");
        AR.put("Pad", "اليد");
        AR.put("Look", "المظهر");
        AR.put("System", "النظام");
        AR.put("Performance", "الأداء");
        AR.put("Feel", "الإحساس");
        AR.put("Size", "الحجم");
        AR.put("Layouts", "التخطيطات");
        AR.put("Feedback", "التغذية الراجعة");
        AR.put("Screen", "الشاشة");
        AR.put("Reset", "إعادة الضبط");
        AR.put("Language", "اللغة");
        AR.put("About", "حول التطبيق");

        /* ---- pad page ---------------------------------------------------- */
        AR.put("Locked low latency", "زمن استجابة منخفض ومقفل");
        AR.put("linear stick", "عصا خطية");
        AR.put("RE-APPLY OPTIMAL SETTINGS", "أعد أفضل الإعدادات");
        AR.put("Stick mode", "نمط العصا");
        AR.put("Mobile", "متحرك");
        AR.put("Fixed", "ثابت");
        AR.put("Stick travel", "مدى العصا");
        AR.put("Deadzone", "المنطقة الميتة");
        AR.put("Stick size", "حجم العصا");
        AR.put("Button size", "حجم الأزرار");
        AR.put("MOVE CONTROLS", "حرّك الأزرار");
        AR.put("RESET LAYOUT", "أعد التخطيط");
        AR.put("Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick.",
                "«متحرك» يضع القاعدة تحت إبهامك. «ثابت» يبقي الحلقة في مكانها مثل عصا حقيقية.");
        AR.put("Tap one control in MOVE CONTROLS, then SIZE - / SIZE + to change only that control (60-160%).",
                "المس زراً في «حرّك الأزرار»، ثم «أصغر» أو «أكبر» لتغيير هذا الزر فقط (60-160%).");
        AR.put("Tap a control, then drag it. It snaps to the grid and shows guide lines when it lines up with another button.",
                "المس زراً ثم اسحبه. يثبت على الشبكة ويظهر خطوط دليل عند محاذاته لزر آخر.");

        /* ---- look page --------------------------------------------------- */
        AR.put("CUSTOM COLOUR...", "لون مخصص...");
        AR.put("CHANGE PICTURE", "غيّر الصورة");
        AR.put("CHOOSE PICTURE", "اختر صورة");
        AR.put("Dim", "التعتيم");
        AR.put("REMOVE PICTURE", "احذف الصورة");
        AR.put("The picture is copied into the app, so it keeps working after the gallery closes. Dim keeps the controls easy to read.",
                "تُنسخ الصورة داخل التطبيق، فتعمل بعد إغلاق المعرض. التعتيم يبقي الأزرار واضحة.");
        AR.put("Button style", "شكل الأزرار");
        AR.put("Style", "الشكل");
        AR.put("Nintendo", "نينتندو");
        AR.put("Xbox", "إكس بوكس");
        AR.put("PlayStation", "بلايستيشن");

        /* ---- system page ------------------------------------------------- */
        AR.put("RECONNECT NOW", "أعد الاتصال الآن");
        AR.put("MAKE DISCOVERABLE (5 MIN)", "اجعلها ظاهرة (5 دقائق)");
        AR.put("FORGET SAVED HOST", "انسَ المضيف المحفوظ");
        AR.put("Touch haptics", "اهتزاز اللمس");
        AR.put("Strength", "القوة");
        AR.put("Soft", "خفيف");
        AR.put("Medium", "متوسط");
        AR.put("Strong", "قوي");
        AR.put("PC rumble (game)", "اهتزاز اللعبة");
        AR.put("TEST VIBRATION", "اختبر الاهتزاز");
        AR.put("Keep screen on", "أبقِ الشاشة مضاءة");
        AR.put("Show latency", "أظهر زمن الاستجابة");
        AR.put("PC / Steam", "الحاسوب / ستيم");
        AR.put("STEAM + MK1 SETUP", "إعداد ستيم");
        AR.put("SHARE LAST CRASH LOG", "أرسل آخر سجل خطأ");
        AR.put("RESET EVERYTHING", "أعد ضبط كل شيء");
        AR.put("DONE   -   BACK TO GAME", "تم   -   ارجع للعبة");
        AR.put("Silksong reads the pad directly. Mortal Kombat 1 needs Steam Input in the middle - one setting, done once.",
                "Silksong يقرأ اليد مباشرة. Mortal Kombat 1 يحتاج Steam Input في الوسط - إعداد واحد مرة واحدة.");
        AR.put("Detected host", "المضيف المكتشف");
        AR.put("None yet", "لا شيء بعد");
        AR.put("Allowed", "مسموح");
        AR.put("Needed", "مطلوب");
        AR.put("Bluetooth permissions", "أذونات البلوتوث");
        AR.put("GRANT PERMISSIONS", "امنح الأذونات");

        /* ---- about ------------------------------------------------------- */
        AR.put("About Controlatron", "حول Controlatron");
        AR.put("A phone turned into a real Bluetooth gamepad.", "هاتف يتحول إلى يد لعبة بلوتوث حقيقية.");
        AR.put("Developer", "المطوّر");
        AR.put("Version", "الإصدار");
        AR.put("Device", "الجهاز");
        AR.put("Android", "أندرويد");
        AR.put("Native core", "النواة الأصلية");
        AR.put("Report", "التقرير");
        AR.put("No internet permission. No ads. No tracking.", "لا إذن إنترنت. لا إعلانات. لا تتبع.");
        AR.put("Protocol: Bluetooth HID gamepad, 7-byte report id 1.", "البروتوكول: يد HID بلوتوث، تقرير 7 بايت رقم 1.");
        AR.put("Made by Xoventic", "صنعها Xoventic");

        /* ---- link page ---------------------------------------------------- */
        AR.put("LINK TO PHONE", "اربط بهاتف");
        AR.put("This phone is the controller. The other phone is the host, exactly like a PC over Bluetooth.",
                "هذا الهاتف هو اليد. الهاتف الآخر هو المضيف، تماماً مثل حاسوب عبر البلوتوث.");
        AR.put("Status", "الحالة");
        AR.put("WAITING FOR A HOST", "في انتظار مضيف");
        AR.put("Pair it with the other phone", "اربطه بالهاتف الآخر");
        AR.put("OPEN BLUETOOTH SETTINGS", "افتح إعدادات البلوتوث");
        AR.put("DISCONNECT THIS HOST", "افصل هذا المضيف");
        AR.put("PAIRING MODE", "وضع الاقتران");
        AR.put("Start pairing mode. Windows: Settings > Bluetooth > Add device. Android: Settings > Bluetooth > Pair new device. Linux: bluetoothctl > scan on > pair.",
                "ابدأ وضع الاقتران. ويندوز: الإعدادات > البلوتوث > إضافة جهاز. أندرويد: الإعدادات > البلوتوث > اقتران جهاز جديد. لينكس: bluetoothctl ثم scan on ثم pair.");
        AR.put("PAIR WITH A PC OR PHONE", "اقترن بحاسوب أو هاتف");
        AR.put("Pairing mode is on. Look for the pad in the Bluetooth list of the other device.",
                "وضع الاقتران مفعّل. ابحث عن اليد في قائمة البلوتوث بالجهاز الآخر.");
        AR.put("FORGET HOST", "انسَ المضيف");
        AR.put("BACK", "رجوع");

        /* ---- dialogs ------------------------------------------------------ */
        AR.put("Controller name", "اسم اليد");
        AR.put("Windows will show this name when pairing. Use any name you like.",
                "سيظهر هذا الاسم في ويندوز عند الاقتران. استخدم أي اسم تريد.");
        AR.put("Use this name", "استخدم هذا الاسم");
        AR.put("Cancel", "إلغاء");
        AR.put("Save", "حفظ");
        AR.put("Delete", "حذف");
        AR.put("Rename", "غيّر الاسم");
        AR.put("New layout", "تخطيط جديد");
        AR.put("Layout name", "اسم التخطيط");
        AR.put("Create", "أنشئ");
        AR.put("Close", "إغلاق");
        AR.put("Share crash log", "أرسل سجل الخطأ");
        AR.put("This phone reported no vibrator.", "هذا الهاتف بلا محرك اهتزاز.");
        AR.put("Allow Nearby devices to pair the pad", "اسمح بالأجهزة القريبة لاقتران اليد");
        AR.put("Allow Nearby devices to make the pad discoverable", "اسمح بالأجهزة القريبة لتكون اليد ظاهرة");
        AR.put("Opening Bluetooth HID...", "فتح بلوتوث HID...");
        AR.put("Bluetooth permission not granted", "إذن البلوتوث غير ممنوح");
        AR.put("Bluetooth is off - turn it on to play", "البلوتوث متوقف - شغّله للعب");
        AR.put("Bluetooth on - opening HID...", "البلوتوث يعمل - فتح HID...");
        AR.put("No Bluetooth adapter on this phone", "لا يوجد بلوتوث في هذا الهاتف");
        AR.put("HID service lost - reconnecting...", "فُقدت خدمة HID - إعادة الاتصال...");
        AR.put("HID registration lost - retrying...", "فُقد تسجيل HID - إعادة المحاولة...");
        AR.put("HID registerApp failed - retrying...", "فشل تسجيل HID - إعادة المحاولة...");
        AR.put("HID registration timed out - retrying...", "انتهى وقت تسجيل HID - إعادة المحاولة...");
        AR.put("Link lost - reconnecting...", "انقطع الاتصال - إعادة الاتصال...");
        AR.put("Disconnected - reconnecting automatically...", "انفصل - إعادة الاتصال تلقائياً...");
        AR.put("Cable unplugged - reconnecting...", "انفصل الكيبل - إعادة الاتصال...");
        AR.put("PC did not answer - use PAIRING MODE", "الحاسوب لم يجب - استخدم وضع الاقتران");
        AR.put("Restarting HID with new name...", "إعادة تشغيل HID بالاسم الجديد...");
        AR.put("Starting...", "يبدأ...");

        /* ---- devices drawer ----------------------------------------------- */
        AR.put("Close menu", "أغلق القائمة");
        AR.put("Devices", "الأجهزة");
        AR.put("Saved devices", "الأجهزة المحفوظة");
        AR.put("Tap a device to connect. The star makes it the favourite. Block stops auto-connect.",
                "المس جهازاً للاتصال. النجمة تجعله المفضّل. الحجب يوقف الاتصال التلقائي.");
        AR.put("No saved devices yet. Pair one and it appears here.",
                "لا توجد أجهزة محفوظة بعد. اقرن واحداً وسيظهر هنا.");
        AR.put("PAIR A NEW DEVICE", "اقرن جهازاً جديداً");
        AR.put("Blocked devices never connect again until you unblock them.",
                "الأجهزة المحجوبة لا تتصل مرة أخرى حتى ترفع الحجب.");
        AR.put("Favorite", "مفضّل");
        AR.put("Saved", "محفوظ");
        AR.put("Blocked", "محجوب");
        AR.put("Connected", "متصل");
        AR.put("Not linked", "غير مرتبط");
        AR.put("duration", "المدة");
        AR.put("CONNECT", "اتصل");
        AR.put("DISCONNECT", "افصل");
        AR.put("EXIT APP", "أغلق التطبيق");
        AR.put("Block", "احجب");
        AR.put("Remove", "احذف");
        AR.put("None yet", "لا يوجد بعد");
        AR.put("device", "جهاز");
        AR.put("devices", "أجهزة");

        /* ---- v7.0 look, sound and security ------------------------------- */
        AR.put("Free stick travel", "حرية تحرك العصا");
        AR.put("3D buttons (experimental)", "أزرار مجسمة (تجريبي)");
        AR.put("Free travel", "مدى الحرية");
        AR.put("Vibrate on buttons", "اهتزاز عند الأزرار");
        AR.put("Vibrate on stick move", "اهتزاز عند تحريك العصا");
        AR.put("Menu sounds", "أصوات القائمة");
        AR.put("Connection sounds", "أصوات الاتصال");
        AR.put("Screen edge", "حدود الشاشة");
        AR.put("Use the camera cutout area", "استخدام منطقة الكاميرا الأمامية");
        AR.put("Focus mode (locked full screen)", "وضع التركيز (شاشة كاملة مقفلة)");
        AR.put("Focus mode is off", "وضع التركيز مغلق");
        AR.put("Focus mode: hold MENU for 3 seconds to leave",
                "وضع التركيز: اضغط MENU ثلاث ثوانٍ للخروج");
        AR.put("Cutout on draws the pad behind the selfie camera. Focus mode hides the system bars; hold the MENU button for 3 seconds to leave it.",
                "تشغيل الكاميرا يرسم اليد خلف الكاميرا الأمامية. وضع التركيز يخفي أشرطة النظام؛ اضغط MENU ثلاث ثوانٍ للخروج.");
        AR.put("Mobile puts the base under your thumb. Fixed keeps the ring in place. Free travel lets the cap ride a little outside the ring.",
                "الجوال يضع القاعدة تحت إبهامك. الثابت يبقي الحلقة في مكانها. حرية التحرك تسمح للقبضة بالخروج قليلاً عن الحلقة.");
        AR.put("A layout code carries your placement, sizes, theme and button style. Send the code to a friend and the pad looks the same.",
                "رمز التخطيط يحمل أماكن الأزرار وأحجامها والسمة وشكل الأزرار. أرسل الرمز لصديق ليحصل على نفس اليد.");
        AR.put("Layout code copied", "تم نسخ رمز التخطيط");
        AR.put("Import layout code", "إدخال رمز التخطيط");
        AR.put("Paste the code from another Controlatron phone.",
                "الصق الرمز من هاتف Controlatron آخر.");
        AR.put("Apply", "طبّق");
        AR.put("Layout applied", "تم تطبيق التخطيط");
        AR.put("Invalid code", "الرمز غير صالح");
        AR.put("Share", "مشاركة");
        AR.put("COPY LAYOUT CODE", "انسخ رمز التخطيط");
        AR.put("IMPORT LAYOUT CODE", "أدخل رمز التخطيط");
        AR.put("Security", "الأمان");
        AR.put("Security check", "فحص الأمان");
        AR.put("SECURITY CHECK", "فحص الأمان");
        AR.put("Checks the installed file: signing certificate, installer and debug flag. A changed certificate means the app was rebuilt by someone else.",
                "يفحص الملف المثبّت: شهادة التوقيع والمثبّت وعلامة التصحيح. تغيّر الشهادة يعني أن أحداً أعاد بناء التطبيق.");
        AR.put("Signature", "التوقيع");
        AR.put("Status", "الحالة");
        AR.put("pinned now, no change", "تم التثبيت الآن، لا تغيير");
        AR.put("signature unchanged", "التوقيع لم يتغير");
        AR.put("SIGNATURE CHANGED", "التوقيع تغيّر");
        AR.put("Debug build", "نسخة تصحيح");
        AR.put("yes", "نعم");
        AR.put("no", "لا");
        AR.put("Installer", "المثبّت");
        AR.put("Package", "الحزمة");
        AR.put("Version", "الإصدار");
        AR.put("Check failed", "فشل الفحص");
        AR.put("Could not build the code", "تعذّر بناء الرمز");

        /* ---- tutorial ----------------------------------------------------- */
        AR.put("Welcome", "أهلاً");
        AR.put("This phone is now a gamepad.", "هذا الهاتف صار يد لعبة.");
        AR.put("Play", "العب");
        AR.put("The pad fills the screen. The round MENU button opens this drawer.", "اليد تملأ الشاشة. زر MENU الدائري يفتح القائمة.");
        AR.put("Pair", "الاقتران");
        AR.put("Tap PAIR A PC, then add the pad in Windows, Android or Linux Bluetooth.", "المس «اربط حاسوباً»، ثم أضف اليد في بلوتوث ويندوز أو أندرويد أو لينكس.");
        AR.put("Make it yours", "اجعله لك");
        AR.put("NEXT", "التالي");
        AR.put("SKIP", "تخطي");
        AR.put("START", "ابدأ");
        AR.put("Powered by Xoventic", "بدعم من Xoventic");

        /* ---- theme names ------------------------------------------------- */
        AR.put("Midnight", "منتصف الليل");
        AR.put("Ocean", "المحيط");
        AR.put("Sunset", "الغروب");
        AR.put("Forest", "الغابة");
        AR.put("Graphite", "الجرافيت");
        AR.put("Sakura", "ساكورا");
        AR.put("Cyber", "سايبر");
        AR.put("Solar", "الشمس");
        AR.put("Emerald", "الزمرد");
        AR.put("Vapor", "البخار");
        AR.put("Crimson", "القرمزي");
        AR.put("Glacier", "الجليد");
        AR.put("Lime", "الليموني");
        AR.put("Teal", "الأزرق المخضر");
        AR.put("Indigo", "النيلي");
        AR.put("Copper", "النحاسي");
        AR.put("Paper", "الورق");
        AR.put("Daylight", "ضوء النهار");
        AR.put("Custom", "مخصص");

        /* ---- tutorial / intro --------------------------------------------- */
        AR.put("SKIP", "تخطي");
        AR.put("NEXT", "التالي");
        AR.put("START", "ابدأ");

    /* ---- v8.0 additions: identity, photo crop, security and profiles ---- */
    AR.put("MENU", "القائمة");
    AR.put("ADJUST PICTURE...", "اضبط الصورة...");
    AR.put("Adjust background", "اضبط الخلفية");
    AR.put("Preview background", "معاينة الخلفية");
    AR.put("Horizontal position", "الموضع الأفقي");
    AR.put("Vertical position", "الموضع الرأسي");
    AR.put("Zoom", "تكبير");
    AR.put("Background picture saved", "تم حفظ صورة الخلفية");
    AR.put("Could not read that picture", "تعذّرت قراءة الصورة");
    AR.put("This phone has no picture picker", "لا يوجد تطبيق لاختيار الصور على هذا الهاتف");
    AR.put("Choose a background", "اختر خلفية");
    AR.put("JPG, PNG, WebP, HEIC and BMP are accepted. The picture is copied into the app, so it keeps working after the gallery closes. Zoom and the position sliders are applied before saving; Dim keeps the controls readable.", "تُقبل صور JPG وPNG وWebP وHEIC وBMP. تُنسخ الصورة داخل التطبيق لتبقى بعد إغلاق المعرض. يُطبّق التكبير وموضع الصورة قبل الحفظ، ويُبقي التعتيم الأزرار واضحة.");
    AR.put("The whole app flips to right-to-left in Arabic, including this drawer, the settings arrows and the pad menu button.", "ينقلب التطبيق كاملاً إلى الاتجاه من اليمين إلى اليسار بالعربية، بما في ذلك هذه القائمة وأسهم الإعدادات وزر القائمة في لوحة الأزرار.");
    AR.put("Pick the glyphs you know: Nintendo shows X Y A B, Xbox and PlayStation show their own letters and colours.", "اختر الرموز التي تعرفها: نينتندو تعرض X Y A B، وإكس بوكس وبلايستيشن يعرضان حروفهما وألوانهما.");
    AR.put("Android cannot send a USB vendor id. Windows reads the HID product name, so changing the button style unregisters the old device and pairs the new name automatically. Some XInput-only games still need the Windows bridge.", "لا يستطيع أندرويد إرسال معرّف USB للشركة. يقرأ ويندوز اسم منتج HID، لذا عند تغيير نمط الأزرار يُلغى تسجيل الجهاز القديم ويُقرن الاسم الجديد تلقائياً. بعض ألعاب XInput فقط تحتاج جسر ويندوز.");
    AR.put("REPUBLISH IDENTITY", "أعد نشر الهوية");
    AR.put("Switching the PC identity to", "جارٍ تحويل هوية الحاسوب إلى");
    AR.put("Config seal", "ختم الإعدادات");
    AR.put("Debugger", "المصحّح");
    AR.put("Root files", "ملفات الروت");
    AR.put("Secure window", "نافذة محمية");
    AR.put("Secure window (no screenshots)", "نافذة محمية (بلا لقطات شاشة)");
    AR.put("Tactile menu press", "نقرة لمسية للقائمة");
    AR.put("Match the selected button style", "طابق نمط الأزرار المحدد");
    AR.put("PC identity", "هوية الحاسوب");
    AR.put("intact", "سليم");
    AR.put("CHANGED - layout reset", "تغيّر - أُعيد ضبط التخطيط");
    AR.put("found", "موجود");
    AR.put("not found", "غير موجود");
    AR.put("on", "مفعّل");
    AR.put("off", "متوقف");
    AR.put("CREATE NEW FROM CURRENT", "أنشئ جديداً من الحالي");
    AR.put("Copies the current layout and settings into a named profile.", "ينسخ التخطيط والإعدادات الحالية إلى ملف باسم.");
    AR.put("LOAD SELECTED", "حمّل المحدد");
    AR.put("SAVE TO SELECTED", "احفظ في المحدد");
    AR.put("RENAME SELECTED", "أعد تسمية المحدد");
    AR.put("Rename profile", "أعد تسمية الملف");
    AR.put("New layout profile", "ملف تخطيط جديد");
    AR.put("Only the name changes - the saved layout stays the same.", "الاسم فقط يتغير، ويبقى التخطيط المحفوظ كما هو.");
    AR.put("A layout code carries your placement, sizes, theme and button style.", "يحمل رمز التخطيط مواضع الأزرار وأحجامها والسمة ونمط الأزرار.");
    AR.put("BACK TO SETTINGS", "ارجع إلى الإعدادات");
    AR.put("APPLY COLOUR", "طبّق اللون");
    AR.put("HID is not ready yet", "HID غير جاهز بعد");
    AR.put("Looking for the last host...", "جارٍ البحث عن آخر جهاز...");
    AR.put("Pair with Windows", "اقرن مع ويندوز");
    AR.put("Pair with another phone", "اقرن بهاتف آخر");
    AR.put("Re-opening Bluetooth HID...", "جارٍ إعادة فتح Bluetooth HID...");
    AR.put("Steam / MK1 setup", "إعداد Steam وMK1");
    AR.put("TAP A CONTROL", "المس زراً");
    AR.put("OK", "حسناً");
    AR.put("Disconnected", "انقطع الاتصال");
    AR.put("sent", "أُرسل");
    AR.put("fail", "فشل");
    AR.put("retry", "إعادة");
    AR.put("connected", "متصل");
    AR.put("peak", "الذروة");
    AR.put("Discoverable as '", "ظاهر باسم ");
    AR.put("HID gamepad '", "يد اللعب HID ");
    AR.put("Paired with ", "تم الاقتران مع ");
    AR.put("Reconnecting to ", "جارٍ إعادة الاتصال بـ ");
    AR.put("Connecting to ", "جارٍ الاتصال بـ ");
    AR.put("CONNECTED to ", "متصل بـ ");
    AR.put("PC forgotten - use PAIRING MODE to link again", "نُسي الحاسوب - استخدم وضع الاقتران للربط مجدداً");
    AR.put("Bluetooth permissions: Needed", "أذونات البلوتوث: مطلوبة");
    AR.put("deadzone", "منطقة ميتة");
    AR.put("Adapter", "المحوّل");
    AR.put("Bluetooth", "بلوتوث");
    AR.put("registered", "مسجّل");
    AR.put("not registered", "غير مسجّل");
    AR.put("Host", "المضيف");
    AR.put("Last host", "آخر مضيف");
    AR.put("none", "لا يوجد");
    AR.put("missing", "غير موجود");
    AR.put("LAYOUT PROFILES", "ملفات التخطيط");
    AR.put("SAVED DEVICES", "الأجهزة المحفوظة");
    AR.put("COLOUR PICKER", "منتقي اللون");
    AR.put("Starts from the current surface. Apply to save.", "يبدأ من السطح الحالي. اضغط تطبيق للحفظ.");
    AR.put("Details", "التفاصيل");
    AR.put("Privacy", "الخصوصية");
    AR.put("Preview", "معاينة");
    AR.put("Channels", "القنوات");
    AR.put("Hue", "درجة اللون");
    AR.put("Saturation", "التشبّع");
    AR.put("Brightness", "السطوع");
    AR.put("Exit", "خروج");
    AR.put("Saved layouts", "التخطيطات المحفوظة");
    AR.put("Selected profile", "الملف المحدد");
    AR.put("DELETE SELECTED", "احذف المحدد");
    AR.put("Named setups", "إعدادات مسمّاة");
    AR.put("active", "النشط");
    AR.put("(ACTIVE)", "(نشط)");
    AR.put("Profile", "ملف");
    AR.put("Default", "الافتراضي");
    AR.put("Keep at least one profile", "أبقِ ملفاً واحداً على الأقل");
    AR.put("e.g. Mario Kart", "مثال: ماريو كارت");
    AR.put("Honest limits", "حدود بصراحة");
    AR.put("GOT IT", "فهمت");
    AR.put("Open Settings > Bluetooth on the PC.", "افتح الإعدادات > البلوتوث على الحاسوب.");
    AR.put("Choose Add device / Add Bluetooth device.", "اختر «إضافة جهاز» أو «إضافة جهاز بلوتوث».");
    AR.put("Select", "اختر");
    AR.put("Keep Controlatron open while pairing. After the first pair, it reconnects automatically.", "أبقِ كونترولاترون مفتوحاً أثناء الاقتران. بعد الاقتران الأول يعيد الاتصال تلقائياً.");
    AR.put("Second phone: Settings > Bluetooth.", "الهاتف الثاني: الإعدادات > البلوتوث.");
    AR.put("Add device, choose", "أضف جهازاً واختر");
    AR.put("Keep Controlatron in front while pairing.", "أبقِ كونترولاترون في المقدمة أثناء الاقتران.");
    AR.put("It appears under gamepads. Games with controller support pick it up automatically - no app on the second phone.", "يظهر ضمن أذرع اللعب. الألعاب الداعمة تلتقطه تلقائياً - بلا تطبيق على الهاتف الثاني.");
    AR.put("On the other phone open Settings > Bluetooth.", "افتح الإعدادات > البلوتوث على الهاتف الآخر.");
    AR.put("Pair the pad", "اقرن اليد");
    AR.put("Android lists it as a gamepad, not as a headset or speaker.", "يعرضه أندرويد كذراع لعب، لا كسماعة أو مكبر صوت.");
    AR.put("Keep this app in front while pairing, then start the game.", "أبقِ هذا التطبيق في المقدمة أثناء الاقتران ثم ابدأ اللعبة.");
    AR.put("The second phone needs no app, no cable and no PC. Anything it can do with a Bluetooth controller, it can do with this phone.", "الهاتف الثاني لا يحتاج تطبيقاً ولا كبلاً ولا حاسوباً. كل ما يمكنه فعله بذراع بلوتوث يمكنه فعله بهذا الهاتف.");
    AR.put("The game must read controllers. Touch-only mobile games will not see this pad - they need screen-touch mapping, which is a different mechanism and is not part of this build.\n\nIf the other phone finds the pad but the game ignores it, the game is touch-only: check its controller support first, not the pad.", "يجب أن تقرأ اللعبة أذرع التحكم. ألعاب الجوال التي تعتمد على اللمس فقط لن ترى هذه اليد - تحتاج تخطيط اللمس على الشاشة، وهي آلية مختلفة وليست ضمن هذه النسخة.\n\nإذا وجد الهاتف الآخر اليد لكن اللعبة تجاهلتها، فاللعبة لمس فقط: تحقق من دعمها لأذرع التحكم أولاً، لا من اليد.");
    AR.put("1.  Pair the pad (PAIR). Windows lists it as \"Controlatron\".", "1.  اقرن اليد (PAIR). يعرضها ويندوز باسم «Controlatron».");
    AR.put("2.  Steam  >  Settings  >  Controller  >  enable \"Generic Gamepad Configuration Support\" and \"Xbox Configuration Support\".", "2.  Steam > الإعدادات > وحدة التحكم > فعّل «Generic Gamepad Configuration Support» و«Xbox Configuration Support».");
    AR.put("3.  Same page  >  Test controller. Move a stick / press A. If nothing lights up, open Steam in Big Picture, Controller settings, and map the axes and buttons once - Steam then presents an Xbox 360 pad to games.", "3.  الصفحة نفسها > اختبار وحدة التحكم. حرّك العصا أو اضغط A. إذا لم يضئ شيء، افتح Steam في Big Picture ثم إعدادات وحدة التحكم واربط المحاور والأزرار مرة واحدة - عندها يقدّم Steam يد Xbox 360 للألعاب.");
    AR.put("4.  Library  >  Mortal Kombat 1  >  Properties  >  Controller  >  \"Enable Steam Input\". Without this MK1 ignores every HID gamepad.", "4.  المكتبة > Mortal Kombat 1 > الخصائص > وحدة التحكم > «Enable Steam Input». بدون هذا يتجاهل MK1 كل أذرع HID.");
    AR.put("5.  Connect the pad first, then launch MK1.", "5.  صل اليد أولاً، ثم شغّل MK1.");
    AR.put("Why Silksong worked: it reads the pad itself (DirectInput), so it never needed Steam in the middle.", "لماذا نجح Silksong: يقرأ اليد بنفسه (DirectInput)، فلم يحتج Steam في الوسط.");
    AR.put("Could not use that picture", "تعذّر استخدام هذه الصورة");
    AR.put("Controlatron 9.17  ·  report id 1  ·  7 bytes", "Controlatron 9.17  ·  تقرير رقم 1  ·  7 بايت");
    AR.put("Recovered from a crash", "تم التعافي من خطأ");
    AR.put("The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer.", "أُغلق التشغيل السابق بسبب خطأ. حُفظ ملف سجل في مجلد التطبيق. إن تكرر الأمر فأرسل ذلك السجل إلى المطوّر.");
    AR.put("8 themes, a photo background, 11 languages, and a grid to align the buttons.", "8 سمات، وخلفية صورة، و11 لغة، وشبكة لمحاذاة الأزرار.");
        /* ---- v9.16: swaps, turbo, haptics, snooze, updater ---------------- */
        AR.put("Swap A/B and X/Y", "بدّل A/B و X/Y");
        AR.put("Swap left and right sticks", "بدّل العصا اليسرى واليمنى");
        AR.put("Swap L/R and ZL/ZR", "بدّل L/R و ZL/ZR");
        AR.put("Menu button on the left", "زر القائمة على اليسار");
        AR.put("Turbo A", "توربو A");
        AR.put("Turbo B", "توربو B");
        AR.put("Turbo X", "توربو X");
        AR.put("Turbo Y", "توربو Y");
        AR.put("Turbo speed", "سرعة التوربو");
        AR.put("Haptic strength", "قوة الاهتزاز");
        AR.put("Haptic length", "مدة الاهتزاز");
        AR.put("Idle snooze", "الوضع الخفيف");
        AR.put("Snooze when idle", "الوضع الخفيف عند الخمول");
        AR.put("Snooze after", "الخمول بعد");
        AR.put("Snooze - tap to wake", "الوضع الخفيف - اضغط للإيقاظ");
        AR.put("Update", "التحديث");
        AR.put("Check for updates", "تحقق من التحديثات");
        AR.put("Checking for updates", "جارٍ التحقق من التحديثات");
        AR.put("You have the latest version", "لديك أحدث إصدار");
        AR.put("Update available", "يتوفر تحديث");
        AR.put("Downloading update", "جارٍ تنزيل التحديث");
        AR.put("Installing update", "جارٍ تثبيت التحديث");
        AR.put("Allow installing unknown apps, then tap again", "اسمح بتثبيت التطبيقات المجهولة ثم اضغط مجدداً");
        AR.put("Allow display over other apps, then tap again", "اسمح بالعرض فوق التطبيقات الأخرى ثم اضغط مجدداً");
        AR.put("Uninstall the old version, then install the downloaded APK", "أزل الإصدار القديم ثم ثبّت ملف APK الذي تم تنزيله");
        AR.put("Could not check or download the update. Check the internet connection and tap again.", "تعذّر التحقق من التحديث أو تنزيله. تحقق من اتصال الإنترنت واضغط مجدداً.");
    AR.put("7 bytes  ·  id 1", "7 بايت  ·  رقم 1");
    AR.put("WINDOWS", "ويندوز");
    AR.put("ANDROID", "أندرويد");
    AR.put("LINUX", "لينكس");
    AR.put("AUDIO", "صوت");
    AR.put("HOST", "مضيف");

    /* ---- v8.1: editor, accent picker and the new customisation ------- */
    AR.put("SIZE -", "أصغر");
    AR.put("SIZE +", "أكبر");
    AR.put("RESET", "تصفير");
    AR.put("DONE", "تم");
    AR.put("LEFT STICK", "العصا اليسرى");
    AR.put("RIGHT STICK", "العصا اليمنى");
    AR.put("D-PAD UP", "أعلى");
    AR.put("D-PAD RIGHT", "يمين");
    AR.put("D-PAD DOWN", "أسفل");
    AR.put("D-PAD LEFT", "يسار");
    AR.put("HOME", "الرئيسية");
    AR.put("CAPTURE", "التقاط");
    AR.put("CONTROL", "زر");
    AR.put("TAP A CONTROL FIRST", "المس زراً أولاً");
    AR.put("English", "الإنجليزية");
    AR.put("8 themes, a photo background, Arabic or English, and a grid to align the buttons.",
            "ثماني سمات، صورة خلفية، عربي أو إنجليزي، وشبكة لمحاذاة الأزرار.");
    AR.put("Invert X", "اعكس المحور الأفقي");
    AR.put("Invert Y", "اعكس المحور الرأسي");
    AR.put("Stick curve", "منحنى العصا");
    AR.put("Linear", "خطي");
    AR.put("Precision", "دقيق");
    AR.put("Responsive", "سريع");
    AR.put("Turbo", "تيربو");
    AR.put("Pad scale", "مقاس اليد");
    AR.put("Menu button size", "حجم زر القائمة");
    AR.put("Show pad title", "أظهر عنوان اليد");
    AR.put("Connection glow", "وهج الاتصال");
    AR.put("Accent colour", "لون التمييز");
    AR.put("PICK AN ACCENT", "اختر لون التمييز");
    AR.put("Starts from the current accent. Apply to save.",
            "يبدأ من لون التمييز الحالي. اضغط «طبّق» للحفظ.");
    AR.put("RESET ACCENT", "أعد لون التمييز");
    AR.put("Accent reset to the theme colour", "أُعيد لون التمييز إلى لون السمة");
    AR.put("Accent colour changes buttons, sliders and highlights. The theme keeps its gradient.",
            "يغيّر لون التمييز الأزرار والشرائط والخطوط. تحتفظ السمة بتدرّجها.");
    AR.put("Blue", "أزرق");
    AR.put("Green", "أخضر");
    AR.put("Pink", "وردي");
    AR.put("Orange", "برتقالي");
    AR.put("Purple", "بنفسجي");
    AR.put("Red", "أحمر");
    AR.put("Cyan", "سماوي");
    AR.put("Gold", "ذهبي");
    AR.put("min", "د");
    AR.put("sec", "ث");
    AR.put("Stick art", "شكل العصا");
    AR.put("Stick style", "شكل العصا");
    AR.put("App", "التطبيق");
    AR.put("All settings", "كل الإعدادات");
    AR.put("Stick", "العصا");
    AR.put("Vibration", "الاهتزاز");
    AR.put("Sound", "الصوت");
    AR.put("Match buttons", "مطابق للأزرار");
    AR.put("Controller presets", "إعدادات جاهزة");
    AR.put("layout", "تخطيط");
    AR.put("APPLY", "طبّق");
    AR.put("Preset applied", "تم تطبيق الإعداد");
    AR.put("Maximum 9 profiles", "الحد الأقصى 9 ملفات");
    AR.put("Profiles", "الملفات");
    AR.put("This copy is signed with a different key. It was not built by Xoventic.",
            "هذه النسخة موقّعة بمفتاح مختلف. لم تبنها Xoventic.");
    AR.put("The curve shapes how fast the stick reaches full range. Precision is slow at the start, Turbo is quick.",
            "يشكّل المنحنى سرعة وصول العصا إلى المدى الكامل. «دقيق» بطيء في البداية، و«تيربو» سريع.");
    AR.put("Pad scale changes the whole deck. Menu button size changes only the round MENU button.",
            "مقاس اليد يغيّر اللوحة كلها. حجم زر القائمة يغيّر الزر الدائري MENU فقط.");

    /* ---- v9.14: 8 themes and diagnostics ----------------------------- */
    AR.put("Grape", "العنب");
    AR.put("Carbon", "الكربون");
    AR.put("Diagnostics", "التشخيص");
    AR.put("Link state", "حالة الاتصال");
    AR.put("Link time", "مدة الاتصال");
    AR.put("Latency", "زمن الاستجابة");
    AR.put("Mode", "الوضع");
    AR.put("Gamepad", "يد التحكم");
    AR.put("Report rate", "معدل الإرسال");
    AR.put("Reports sent", "التقارير المرسلة");
    AR.put("Send failures", "فشل الإرسال");
    AR.put("Reconnects", "إعادة الاتصال");
    AR.put("SHARE DIAGNOSTICS", "شارك التشخيص");
    AR.put("Share diagnostics", "مشاركة التشخيص");
    AR.put("RESET COUNTERS", "صفّر العدادات");
    AR.put("Counters reset", "صُفّرت العدادات");
}

    /** Translate a status sentence, including the dynamic ones that embed a
        device name. Prefixes are replaced first, then a trailing clause. */
    public static String tStatus(String en) {
        /* The prefix table is Arabic only. Without this guard an English menu
           showed one Arabic line as soon as a host name was in the status. */
        if (!arabic || en == null) return en;
        String direct = t(en);
        if (direct != null && !direct.equals(en)) return direct;
        String[][] pre = {
            { "Discoverable as '", "\u0638\u0627\u0647\u0631 \u0628\u0627\u0633\u0645 \u00AB" },
            { "Connecting to ", "\u062c\u0627\u0631\u064d \u0627\u0644\u0627\u062a\u0635\u0627\u0644 \u0628\u0640 " },
            { "Paired with ", "\u062a\u0645 \u0627\u0644\u0627\u0642\u062a\u0631\u0627\u0646 \u0645\u0639 " },
            { "HID gamepad '", "\u064a\u062f \u0627\u0644\u0644\u0639\u0628 HID \u062c\u0627\u0647\u0632\u0629 \u0628\u0627\u0633\u0645 \u00AB" },
            { "CONNECTED to ", "\u0645\u062a\u0635\u0644 \u0628\u0640 " },
            { "Registering HID gamepad '", "\u062c\u0627\u0631\u064d \u062a\u0633\u062c\u064a\u0644 \u064a\u062f \u0627\u0644\u0644\u0639\u0628 HID \u00AB" },
            { "Switching the PC identity to ", "\u062c\u0627\u0631\u064d \u062a\u062d\u0648\u064a\u0644 \u0647\u0648\u064a\u0629 \u0627\u0644\u062d\u0627\u0633\u0648\u0628 \u0625\u0644\u0649 " },
            { "Reconnecting to ", "\u062c\u0627\u0631\u064d \u0625\u0639\u0627\u062f\u0629 \u0627\u0644\u0627\u062a\u0635\u0627\u0644 \u0628\u0640 " }
        };
        String out = en;
        for (String[] p : pre) {
            if (out.startsWith(p[0])) {
                out = p[1] + out.substring(p[0].length());
                break;
            }
        }
        String[][] suf = {
            { " for 5 minutes", "\u00BB \u0644\u0645\u062f\u0629 5 \u062f\u0642\u0627\u0626\u0642" },
            { " - connecting...", " - \u062c\u0627\u0631\u064d \u0627\u0644\u0627\u062a\u0635\u0627\u0644..." },
            { " ready - pair from PC", "\u00BB - \u0627\u0642\u0631\u0646 \u0645\u0646 \u0627\u0644\u062d\u0627\u0633\u0648\u0628" },
            { "] - gamepad ready", "] - \u064a\u062f \u0627\u0644\u0644\u0639\u0628 \u062c\u0627\u0647\u0632\u0629" }
        };
        for (String[] q : suf) {
            if (out.endsWith(q[0])) {
                out = out.substring(0, out.length() - q[0].length()) + q[1];
                break;
            }
        }
        out = out.replace(" [WINDOWS]", " [ويندوز]").replace(" [ANDROID]", " [أندرويد]")
                 .replace(" [LINUX]", " [لينكس]").replace(" [AUDIO]", " [صوت]")
                 .replace(" [HOST]", " [مضيف]");
        return out;
    }

}
