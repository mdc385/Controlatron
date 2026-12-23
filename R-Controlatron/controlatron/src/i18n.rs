//! UI languages: Arabic, English, Chinese, Spanish, French, German,
//! Portuguese, Russian, Turkish, Italian and Dutch.
//!
//! Every visible UI string goes through `tr(lang, en, ar)`. Arabic and English
//! use the strings passed by the caller, Chinese uses the `zh_text` lookup,
//! the six languages below use the `other` table and Italian and Dutch use
//! the `i18n_extra` table, both keyed by the English text.

pub const LANG_COUNT: usize = 11;
pub const LANG_AR: usize = 0;
pub const LANG_EN: usize = 1;
pub const LANG_ZH: usize = 2;

/// Native names shown in the language picker.
pub const LANG_NAMES: [&str; LANG_COUNT] = [
    "العربية", "English", "中文", "Español", "Français", "Deutsch", "Português", "Русский", "Türkçe",
    "Italiano", "Nederlands",
];

pub fn rtl(lang: usize) -> bool {
    lang == LANG_AR
}

pub fn is_zh(lang: usize) -> bool {
    lang == LANG_ZH
}

pub fn clamp_lang(lang: i32) -> usize {
    lang.clamp(0, LANG_COUNT as i32 - 1) as usize
}

/// Milliseconds unit shown after the haptic length value.
pub fn ms_suffix(lang: usize) -> &'static str {
    match lang {
        LANG_ZH => " 毫秒",
        7 => " мс",
        _ => " ms",
    }
}

/// Minute unit shown after the idle snooze value.
pub fn min_suffix(lang: usize) -> &'static str {
    match lang {
        LANG_AR => " دقيقة",
        LANG_ZH => " 分钟",
        7 => " мин",
        _ => " min",
    }
}

pub fn tr(lang: usize, en: &'static str, ar: &'static str) -> &'static str {
    match lang {
        LANG_AR => ar,
        LANG_EN => en,
        LANG_ZH => zh_text(en).unwrap_or(en),
        _ => other(lang, en)
            .or_else(|| crate::i18n_extra::lookup(lang, en))
            .unwrap_or(en),
    }
}

/// UI text for the six additional languages, keyed by the English string.
/// Row order: Spanish, French, German, Portuguese, Russian, Turkish.
fn other(lang: usize, en: &str) -> Option<&'static str> {
    let i = lang.checked_sub(3)?;
    if i > 5 {
        return None;
    }
    let row: [&'static str; 6] = match en {
        "MENU" => ["MENÚ", "MENU", "MENÜ", "MENU", "МЕНЮ", "MENÜ"],
        "TAP TO EXIT" => [
            "TOCA PARA SALIR",
            "TOUCHEZ POUR QUITTER",
            "ZUM BEENDEN TIPPEN",
            "TOQUE PARA SAIR",
            "НАЖМИТЕ ДЛЯ ВЫХОДА",
            "ÇIKMAK İÇİN DOKUNUN",
        ],
        "Connected - gamepad ready" => [
            "Conectado: mando listo",
            "Connecté : manette prête",
            "Verbunden – Gamepad bereit",
            "Conectado — controle pronto",
            "Подключено — геймпад готов",
            "Bağlandı — oyun kolu hazır",
        ],
        "Ready - pair from the PC" => [
            "Listo: empareja desde el PC",
            "Prêt : associez depuis le PC",
            "Bereit – am PC koppeln",
            "Pronto — emparelhe pelo PC",
            "Готово — подключите с ПК",
            "Hazır — bilgisayardan eşleştirin",
        ],
        "Starting Bluetooth..." => [
            "Iniciando Bluetooth…",
            "Démarrage du Bluetooth…",
            "Bluetooth wird gestartet…",
            "Iniciando o Bluetooth…",
            "Запуск Bluetooth…",
            "Bluetooth başlatılıyor…",
        ],
        "Disconnected - reconnecting" => [
            "Desconectado: reconectando",
            "Déconnecté : reconnexion",
            "Getrennt – verbinde neu",
            "Desconectado — reconectando",
            "Отключено — переподключение",
            "Bağlantı kesildi — yeniden bağlanıyor",
        ],
        "Bluetooth is off" => [
            "El Bluetooth está desactivado",
            "Le Bluetooth est désactivé",
            "Bluetooth ist aus",
            "O Bluetooth está desligado",
            "Bluetooth выключен",
            "Bluetooth kapalı",
        ],
        "Allow Nearby devices permission" => [
            "Permite el permiso Dispositivos cercanos",
            "Autorisez l’autorisation Appareils à proximité",
            "Erlaube die Berechtigung „Geräte in der Nähe“",
            "Permita a permissão Dispositivos por perto",
            "Разрешите доступ к «Устройствам рядом»",
            "Yakındaki cihazlar iznine izin verin",
        ],
        "Allow Bluetooth permission" => [
            "Permitir permiso de Bluetooth",
            "Autoriser l’autorisation Bluetooth",
            "Bluetooth-Berechtigung erlauben",
            "Permitir permissão de Bluetooth",
            "Разрешить доступ к Bluetooth",
            "Bluetooth iznine izin verin",
        ],
        "PC has no Bluetooth?" => [
            "¿El PC no tiene Bluetooth?",
            "Le PC n’a pas de Bluetooth ?",
            "PC hat kein Bluetooth?",
            "O PC não tem Bluetooth?",
            "На ПК нет Bluetooth?",
            "Bilgisayarda Bluetooth yok mu?",
        ],
        "GOT IT" => [
            "ENTENDIDO",
            "COMPRIS",
            "VERSTANDEN",
            "ENTENDI",
            "ПОНЯТНО",
            "ANLADIM",
        ],
        "Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron." => [
            "Usa un adaptador Bluetooth USB. Windows ya incluye su controlador, así que el PC no necesita software ni app. Conecta el adaptador, toca EMPAREJAR UN PC y en Windows abre Configuración > Bluetooth y dispositivos > Agregar dispositivo y elige Controlatron.",
            "Utilisez une clé Bluetooth USB. Windows intègre son pilote, le PC n’a donc besoin d’aucun logiciel ni d’aucune app. Branchez la clé, touchez ASSOCIER UN PC, puis dans Windows ouvrez Paramètres > Bluetooth et appareils > Ajouter un appareil et choisissez Controlatron.",
            "Nutze einen USB-Bluetooth-Adapter. Windows bringt den Treiber mit, der PC braucht also keine Software und keine App. Stecke den Adapter ein, tippe auf PC KOPPELN, öffne in Windows Einstellungen > Bluetooth und Geräte > Gerät hinzufügen und wähle Controlatron.",
            "Use um adaptador Bluetooth USB. O Windows já tem o driver, então o PC não precisa de software nem app. Conecte o adaptador, toque em EMPARELHAR UM PC e no Windows abra Configurações > Bluetooth e dispositivos > Adicionar dispositivo e escolha Controlatron.",
            "Используйте USB-адаптер Bluetooth. Windows уже содержит его драйвер, поэтому на ПК не нужно ни программ, ни приложений. Вставьте адаптер, нажмите ПОДКЛЮЧИТЬ ПК, затем в Windows откройте Параметры > Bluetooth и устройства > Добавить устройство и выберите Controlatron.",
            "USB Bluetooth adaptörü kullanın. Windows sürücüsünü içerir, bu yüzden bilgisayara yazılım veya uygulama gerekmez. Adaptörü takın, BİLGİSAYAR EŞLEŞTİR düğmesine dokunun, sonra Windows’ta Ayarlar > Bluetooth ve cihazlar > Cihaz ekle bölümünü açıp Controlatron’u seçin.",
        ],
        "Update needs a fresh install" => [
            "La actualización necesita una instalación nueva",
            "La mise à jour demande une nouvelle installation",
            "Das Update braucht eine Neuinstallation",
            "A atualização precisa de uma instalação nova",
            "Для обновления нужна новая установка",
            "Güncelleme yeni bir kurulum gerektirir",
        ],
        "Tap to remove old app" => [
            "Toca para quitar la app vieja",
            "Touchez pour retirer l’ancienne app",
            "Tippen, um die alte App zu entfernen",
            "Toque para remover o app antigo",
            "Нажмите, чтобы удалить старую версию",
            "Eski uygulamayı kaldırmak için dokunun",
        ],
        "The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK." => [
            "La nueva actualización está en Descargas. Android no puede instalarla sobre la versión vieja porque cambió la clave de firma. Toca la fila, confirma la eliminación y luego abre Descargas e instala el APK nuevo.",
            "La nouvelle mise à jour est dans Téléchargements. Android ne peut pas l’installer sur l’ancienne version car la clé de signature a changé. Touchez la ligne, confirmez la suppression, puis ouvrez Téléchargements et installez le nouvel APK.",
            "Das neue Update liegt in Downloads. Android kann es nicht über die alte Version installieren, weil sich der Signaturschlüssel geändert hat. Tippe die Zeile an, bestätige das Entfernen und installiere dann die neue APK aus Downloads.",
            "A nova atualização está em Downloads. O Android não consegue instalá-la sobre a versão antiga porque a chave de assinatura mudou. Toque na linha, confirme a remoção e abra Downloads para instalar o novo APK.",
            "Новое обновление сохранено в папке «Загрузки». Android не может установить его поверх старой версии, так как ключ подписи изменился. Нажмите на строку, подтвердите удаление, затем откройте «Загрузки» и установите новый APK.",
            "Yeni güncelleme İndirilenler klasörüne kaydedildi. İmza anahtarı değiştiği için Android eski sürümün üzerine kuramaz. Satıra dokunun, kaldırmayı onaylayın, ardından İndirilenler klasörünü açıp yeni APK’yı kurun.",
        ],
        "No Bluetooth on this phone" => [
            "Este teléfono no tiene Bluetooth",
            "Ce téléphone n’a pas de Bluetooth",
            "Dieses Telefon hat kein Bluetooth",
            "Este celular não tem Bluetooth",
            "На этом телефоне нет Bluetooth",
            "Bu telefonda Bluetooth yok",
        ],
        "Bluetooth error - retrying" => [
            "Error de Bluetooth: reintentando",
            "Erreur Bluetooth : nouvel essai",
            "Bluetooth-Fehler – neuer Versuch",
            "Erro de Bluetooth — tentando de novo",
            "Ошибка Bluetooth — повтор",
            "Bluetooth hatası — yeniden deneniyor",
        ],
        "Bluetooth HID link is active" => [
            "El enlace HID de Bluetooth está activo",
            "La liaison HID Bluetooth est active",
            "Die Bluetooth-HID-Verbindung ist aktiv",
            "O link HID do Bluetooth está ativo",
            "Связь Bluetooth HID активна",
            "Bluetooth HID bağlantısı etkin",
        ],
        "Open Bluetooth on the PC and pair" => [
            "Abre Bluetooth en el PC y empareja",
            "Ouvrez le Bluetooth sur le PC et associez",
            "Öffne Bluetooth am PC und kopple",
            "Abra o Bluetooth no PC e emparelhe",
            "Включите Bluetooth на ПК и подключитесь",
            "Bilgisayarda Bluetooth’u açıp eşleştirin",
        ],
        "Bluetooth permissions are needed" => [
            "Se necesitan permisos de Bluetooth",
            "Les autorisations Bluetooth sont nécessaires",
            "Bluetooth-Berechtigungen sind nötig",
            "As permissões de Bluetooth são necessárias",
            "Нужны разрешения Bluetooth",
            "Bluetooth izinleri gerekli",
        ],
        "Connection is automatic after pairing" => [
            "La conexión es automática tras emparejar",
            "La connexion est automatique après l’association",
            "Die Verbindung erfolgt nach dem Koppeln automatisch",
            "A conexão é automática após o emparelhamento",
            "После сопряжения подключение автоматическое",
            "Eşleştirmeden sonra bağlantı otomatiktir",
        ],
        "Rust build - pad design matches Java v8.1" => [
            "Versión Rust: el diseño del mando coincide con Java v8.1",
            "Version Rust : le design de la manette correspond à Java v8.1",
            "Rust-Version – Pad-Design entspricht Java v8.1",
            "Versão Rust — o design do controle é igual ao Java v8.1",
            "Сборка Rust — дизайн геймпада как в Java v8.1",
            "Rust sürümü — kol tasarımı Java v8.1 ile aynı",
        ],
        "SETTINGS" => ["AJUSTES", "PARAMÈTRES", "EINSTELLUNGEN", "CONFIGURAÇÕES", "НАСТРОЙКИ", "AYARLAR"],
        "PAIR A PC" => [
            "EMPAREJAR UN PC",
            "ASSOCIER UN PC",
            "PC KOPPELN",
            "EMPARELHAR UM PC",
            "ПОДКЛЮЧИТЬ ПК",
            "BİLGİSAYAR EŞLEŞTİR",
        ],
        "Pad" => ["Mando", "Manette", "Gamepad", "Controle", "Геймпад", "Kol"],
        "Haptics" => ["Vibración", "Vibration", "Vibration", "Vibração", "Вибрация", "Titreşim"],
        "Buttons" => ["Botones", "Boutons", "Tasten", "Botões", "Кнопки", "Düğmeler"],
        "Performance" => [
            "Rendimiento",
            "Réactivité",
            "Leistung",
            "Desempenho",
            "Отклик",
            "Performans",
        ],
        "Look" => ["Aspecto", "Apparence", "Aussehen", "Aparência", "Вид", "Görünüm"],
        "Feel" => ["Tacto", "Sensation", "Gefühl", "Toque", "Ощущения", "His"],
        "System" => ["Sistema", "Système", "System", "Sistema", "Система", "Sistem"],
        "Back" => ["Atrás", "Retour", "Zurück", "Voltar", "Назад", "Geri"],
        "Theme" => ["Tema", "Thème", "Design", "Tema", "Тема", "Tema"],
        "Button style" => [
            "Estilo de botones",
            "Style des boutons",
            "Tastenstil",
            "Estilo dos botões",
            "Стиль кнопок",
            "Düğme stili",
        ],
        "3D buttons (experimental)" => [
            "Botones 3D (experimental)",
            "Boutons 3D (expérimental)",
            "3D-Tasten (experimentell)",
            "Botões 3D (experimental)",
            "Объёмные кнопки (эксперимент)",
            "3D düğmeler (deneysel)",
        ],
        "Experimental - not finished yet. The 3D look is a preview; some shapes are still simple." => [
            "Experimental: aún no está terminado. El aspecto 3D es una vista previa; algunas formas siguen siendo simples.",
            "Expérimental : pas encore terminé. Le rendu 3D est un aperçu ; certaines formes restent simples.",
            "Experimentell – noch nicht fertig. Die 3D-Optik ist eine Vorschau; einige Formen sind noch einfach.",
            "Experimental — ainda não terminado. O visual 3D é uma prévia; algumas formas ainda são simples.",
            "Экспериментально — ещё не готово. Объёмный вид — предварительный; некоторые формы пока простые.",
            "Deneysel — henüz tamamlanmadı. 3D görünüm bir önizlemedir; bazı şekiller hâlâ basittir.",
        ],
        "Stick mode" => ["Modo del stick", "Mode du stick", "Stick-Modus", "Modo do analógico", "Режим стика", "Çubuk modu"],
        "Mobile" => ["Móvil", "Mobile", "Mobil", "Móvel", "Подвижный", "Hareketli"],
        "Fixed" => ["Fijo", "Fixe", "Fest", "Fixo", "Неподвижный", "Sabit"],
        "App" => ["App", "Application", "App", "App", "Приложение", "Uygulama"],
        "All settings" => [
            "Todos los ajustes",
            "Tous les paramètres",
            "Alle Einstellungen",
            "Todas as configurações",
            "Все настройки",
            "Tüm ayarlar",
        ],
        "Settings" => ["Ajustes", "Paramètres", "Einstellungen", "Configurações", "Настройки", "Ayarlar"],
        "Language" => ["Idioma", "Langue", "Sprache", "Idioma", "Язык", "Dil"],
        "Size" => ["Tamaño", "Taille", "Größe", "Tamanho", "Размер", "Boyut"],
        "Pad scale" => [
            "Escala del mando",
            "Échelle de la manette",
            "Pad-Skalierung",
            "Escala do controle",
            "Масштаб геймпада",
            "Kol ölçeği",
        ],
        "Stick size" => ["Tamaño del stick", "Taille du stick", "Stickgröße", "Tamanho do analógico", "Размер стика", "Çubuk boyutu"],
        "Button size" => [
            "Tamaño de botones",
            "Taille des boutons",
            "Tastengröße",
            "Tamanho dos botões",
            "Размер кнопок",
            "Düğme boyutu",
        ],
        "Menu button size" => [
            "Tamaño del botón Menú",
            "Taille du bouton Menu",
            "Menütastengröße",
            "Tamanho do botão Menu",
            "Размер кнопки Меню",
            "Menü düğmesi boyutu",
        ],
        "Stick style" => ["Estilo del stick", "Style du stick", "Stick-Stil", "Estilo do analógico", "Стиль стика", "Çubuk stili"],
        "Auto" => ["Automático", "Automatique", "Automatisch", "Automático", "Авто", "Otomatik"],
        "Style" => ["Estilo", "Style", "Stil", "Estilo", "Стиль", "Stil"],
        "Accent colour" => ["Color de acento", "Couleur d’accent", "Akzentfarbe", "Cor de destaque", "Акцентный цвет", "Vurgu rengi"],
        "Custom colour" => [
            "Color personalizado",
            "Couleur personnalisée",
            "Eigene Farbe",
            "Cor personalizada",
            "Свой цвет",
            "Özel renk",
        ],
        "Stick" => ["Stick", "Stick", "Stick", "Analógico", "Стик", "Çubuk"],
        "Stick travel" => ["Recorrido del stick", "Course du stick", "Stick-Weg", "Curso do analógico", "Ход стика", "Çubuk yolu"],
        "Knob travel" => [
            "Recorrido del pomo",
            "Course du chapeau",
            "Knopf-Weg",
            "Curso do manete",
            "Ход насадки",
            "Başlık yolu",
        ],
        "Invert X" => ["Invertir X", "Inverser X", "X umkehren", "Inverter X", "Инвертировать X", "X’i ters çevir"],
        "Invert Y" => ["Invertir Y", "Inverser Y", "Y umkehren", "Inverter Y", "Инвертировать Y", "Y’yi ters çevir"],
        "Touch haptics" => [
            "Vibración táctil",
            "Retour haptique",
            "Tasten-Vibration",
            "Vibração ao tocar",
            "Вибрация касания",
            "Dokunma titreşimi",
        ],
        "Haptic strength" => [
            "Intensidad de vibración",
            "Intensité du retour",
            "Vibrationsstärke",
            "Intensidade da vibração",
            "Сила вибрации",
            "Titreşim gücü",
        ],
        "Haptic length" => [
            "Duración de vibración",
            "Durée du retour",
            "Vibrationsdauer",
            "Duração da vibração",
            "Длительность вибрации",
            "Titreşim süresi",
        ],
        "Test vibration" => [
            "Probar vibración",
            "Tester la vibration",
            "Vibration testen",
            "Testar vibração",
            "Проверить вибрацию",
            "Titreşimi dene",
        ],
        "Swap A/B and X/Y" => [
            "Intercambiar A/B y X/Y",
            "Inverser A/B et X/Y",
            "A/B und X/Y tauschen",
            "Trocar A/B e X/Y",
            "Поменять A/B и X/Y",
            "A/B ve X/Y yer değiştir",
        ],
        "Swap L/R and ZL/ZR" => [
            "Intercambiar L/R y ZL/ZR",
            "Inverser L/R et ZL/ZR",
            "L/R und ZL/ZR tauschen",
            "Trocar L/R e ZL/ZR",
            "Поменять L/R и ZL/ZR",
            "L/R ve ZL/ZR yer değiştir",
        ],
        "Swap left and right sticks" => [
            "Intercambiar sticks izquierdo y derecho",
            "Inverser sticks gauche et droit",
            "Linken und rechten Stick tauschen",
            "Trocar analógicos esquerdo e direito",
            "Поменять левый и правый стики",
            "Sol ve sağ çubuğu yer değiştir",
        ],
        "Menu button on the left" => [
            "Botón Menú a la izquierda",
            "Bouton Menu à gauche",
            "Menütaste links",
            "Botão Menu à esquerda",
            "Кнопка Меню слева",
            "Menü düğmesi solda",
        ],
        "Deadzone" => ["Zona muerta", "Zone morte", "Totzone", "Zona morta", "Мёртвая зона", "Ölü bölge"],
        "Response curve" => [
            "Curva de respuesta",
            "Courbe de réponse",
            "Antwortkurve",
            "Curva de resposta",
            "Кривая отклика",
            "Tepki eğrisi",
        ],
        "Linear" => ["Lineal", "Linéaire", "Linear", "Linear", "Линейная", "Doğrusal"],
        "Precision" => ["Precisión", "Précision", "Präzise", "Precisão", "Точная", "Hassas"],
        "Responsive" => ["Reactivo", "Réactif", "Reagierend", "Responsivo", "Быстрая", "Duyarlı"],
        "Report rate" => ["Frecuencia de envío", "Fréquence d’envoi", "Melderate", "Taxa de envio", "Частота отчётов", "Rapor hızı"],
        "App language" => [
            "Idioma de la app",
            "Langue de l’application",
            "App-Sprache",
            "Idioma do app",
            "Язык приложения",
            "Uygulama dili",
        ],
        "Startup" => ["Inicio", "Démarrage", "Start", "Início", "Запуск", "Başlangıç"],
        "Show splash screen" => [
            "Mostrar pantalla de inicio",
            "Afficher l’écran de démarrage",
            "Startbildschirm zeigen",
            "Mostrar tela de abertura",
            "Показывать заставку",
            "Açılış ekranını göster",
        ],
        "Keep screen on" => [
            "Mantener la pantalla encendida",
            "Garder l’écran allumé",
            "Bildschirm an lassen",
            "Manter a tela ligada",
            "Не гасить экран",
            "Ekranı açık tut",
        ],
        "Snooze when idle" => [
            "Suspensión en reposo",
            "Veille si inactif",
            "Ruhe bei Inaktivität",
            "Suspensão em repouso",
            "Сон при бездействии",
            "Boştayken uyku",
        ],
        "Snooze after" => [
            "Suspender tras",
            "Veille après",
            "Ruhe nach",
            "Suspender após",
            "Сон через",
            "Uyku süresi",
        ],
        "Snooze - tap to wake" => [
            "Reposo: toca para activar",
            "Veille : touchez pour réveiller",
            "Ruhe – zum Aufwachen tippen",
            "Repouso — toque para acordar",
            "Сон — нажмите, чтобы проснуться",
            "Uyku — uyandırmak için dokun",
        ],
        "Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake." => [
            "La suspensión detiene los informes de entrada cuando no tocas el mando durante un tiempo, para ahorrar batería. Toca la pantalla para activar.",
            "La veille arrête les rapports d’entrée quand vous ne touchez pas la manette pendant un moment, pour économiser la batterie. Touchez l’écran pour réveiller.",
            "Ruhe stoppt Eingabemeldungen, wenn Sie das Gamepad eine Weile nicht berühren, um Akku zu sparen. Tippen Sie auf den Bildschirm, um aufzuwachen.",
            "A suspensão para os relatórios de entrada quando você não toca no controle por um tempo, para economizar bateria. Toque na tela para acordar.",
            "Сон останавливает отправку отчётов, когда вы не трогаете панель некоторое время, чтобы экономить батарею. Нажмите на экран, чтобы проснуться.",
            "Uyku, pil tasarrufu için bir süre panele dokunmadığınızda giriş raporlarını durdurur. Uyandırmak için ekrana dokunun.",
        ],
        "Statistics" => ["Estadísticas", "Statistiques", "Statistiken", "Estatísticas", "Статистика", "İstatistikler"],
        "Reports sent" => [
            "Informes enviados",
            "Rapports envoyés",
            "Gesendete Meldungen",
            "Relatórios enviados",
            "Отправлено отчётов",
            "Gönderilen raporlar",
        ],
        "Send failures" => ["Fallos de envío", "Échecs d’envoi", "Sendefehler", "Falhas de envio", "Ошибки отправки", "Gönderim hataları"],
        "Link" => ["Enlace", "Liaison", "Verbindung", "Link", "Связь", "Bağlantı"],
        "Connected" => ["Conectado", "Connecté", "Verbunden", "Conectado", "Подключено", "Bağlandı"],
        "Ready" => ["Listo", "Prêt", "Bereit", "Pronto", "Готово", "Hazır"],
        "Reconnecting" => ["Reconectando", "Reconnexion", "Verbinde neu", "Reconectando", "Переподключение", "Yeniden bağlanıyor"],
        "Bluetooth off" => ["Bluetooth desactivado", "Bluetooth désactivé", "Bluetooth aus", "Bluetooth desligado", "Bluetooth выключен", "Bluetooth kapalı"],
        "Permission needed" => [
            "Permiso necesario",
            "Autorisation requise",
            "Berechtigung nötig",
            "Permissão necessária",
            "Нужно разрешение",
            "İzin gerekli",
        ],
        "Starting" => ["Iniciando", "Démarrage", "Startet", "Iniciando", "Запуск", "Başlatılıyor"],
        "About" => ["Acerca de", "À propos", "Über", "Sobre", "О приложении", "Hakkında"],
        "Developer" => ["Desarrollador", "Développeur", "Entwickler", "Desenvolvedor", "Разработчик", "Geliştirici"],
        "Publisher" => ["Editorial", "Éditeur", "Herausgeber", "Publicadora", "Издатель", "Yayıncı"],
        "Version" => ["Versión", "Version", "Version", "Versão", "Версия", "Sürüm"],
        "Engine" => ["Motor", "Moteur", "Engine", "Motor", "Движок", "Motor"],
        "Pad design" => ["Diseño del mando", "Design de la manette", "Pad-Design", "Design do controle", "Дизайн геймпада", "Kol tasarımı"],
        "Reset" => ["Restablecer", "Réinitialiser", "Zurücksetzen", "Redefinir", "Сброс", "Sıfırla"],
        "Reset all settings" => [
            "Restablecer todos los ajustes",
            "Réinitialiser tous les paramètres",
            "Alle Einstellungen zurücksetzen",
            "Redefinir todas as configurações",
            "Сбросить все настройки",
            "Tüm ayarları sıfırla",
        ],
        "Reset counters" => [
            "Restablecer contadores",
            "Réinitialiser les compteurs",
            "Zähler zurücksetzen",
            "Redefinir contadores",
            "Сбросить счётчики",
            "Sayaçları sıfırla",
        ],
        "Show tutorial again" => [
            "Mostrar el tutorial de nuevo",
            "Afficher à nouveau le tutoriel",
            "Anleitung erneut zeigen",
            "Mostrar o tutorial novamente",
            "Показать обучение снова",
            "Eğitimi tekrar göster",
        ],
        "Game presets" => [
            "Ajustes de juego",
            "Préréglages de jeu",
            "Spiel-Presets",
            "Predefinições de jogo",
            "Игровые профили",
            "Oyun ön ayarları",
        ],
        "Default" => ["Predeterminado", "Par défaut", "Standard", "Padrão", "По умолчанию", "Varsayılan"],
        "Racing" => ["Carreras", "Course", "Rennen", "Corrida", "Гонки", "Yarış"],
        "Casual" => ["Casual", "Décontracté", "Lässig", "Casual", "Обычный", "Rahat"],
        "Fighting" => ["Lucha", "Combat", "Kampf", "Luta", "Драки", "Dövüş"],
        "Retro" => ["Retro", "Rétro", "Retro", "Retrô", "Ретро", "Retro"],
        "MOBA" => ["MOBA", "MOBA", "MOBA", "MOBA", "MOBA", "MOBA"],
        "Platformer" => ["Plataformas", "Plateforme", "Plattformer", "Plataforma", "Платформер", "Platform"],
        "Profiles" => ["Perfiles", "Profils", "Profile", "Perfis", "Профили", "Profiller"],
        "Slot" => ["Ranura", "Emplacement", "Platz", "Espaço", "Ячейка", "Yuva"],
        "Save" => ["Guardar", "Enregistrer", "Speichern", "Salvar", "Сохранить", "Kaydet"],
        "Load" => ["Cargar", "Charger", "Laden", "Carregar", "Загрузить", "Yükle"],
        "SKIP" => ["OMITIR", "PASSER", "ÜBERSPRINGEN", "PULAR", "ПРОПУСТИТЬ", "ATLA"],
        "NEXT" => ["SIGUIENTE", "SUIVANT", "WEITER", "PRÓXIMO", "ДАЛЕЕ", "İLERİ"],
        "START" => ["EMPEZAR", "COMMENCER", "START", "COMEÇAR", "НАЧАТЬ", "BAŞLA"],
        "Stores theme, look, feel and sizes in a slot. Load brings them back." => [
            "Guarda el tema, el aspecto, el tacto y los tamaños en una ranura. Cargar los recupera.",
            "Enregistre le thème, l’apparence, la sensation et les tailles dans un emplacement. Charger les restaure.",
            "Speichert Design, Aussehen, Gefühl und Größen in einem Platz. Laden stellt sie wieder her.",
            "Salva o tema, a aparência, o toque e os tamanhos em um espaço. Carregar restaura tudo.",
            "Сохраняет тему, оформление, ощущение и размеры в ячейку. Загрузка возвращает их.",
            "Temayı, görünümü, hissi ve boyutları bir yuvaya kaydeder. Yükleme geri getirir.",
        ],
        "Pad scale changes the whole deck. The other sliders resize one part each." => [
            "La escala del mando cambia todo el panel. Los demás deslizadores cambian una parte cada uno.",
            "L’échelle de la manette modifie tout le panneau. Les autres curseurs redimensionnent chacun une partie.",
            "Die Pad-Skalierung ändert das ganze Feld. Die anderen Regler ändern jeweils einen Teil.",
            "A escala do controle muda todo o painel. Os outros controles deslizantes redimensionam uma parte cada.",
            "Масштаб геймпада меняет всю панель. Остальные ползунки меняют размер одной части.",
            "Kol ölçeği tüm alanı değiştirir. Diğer kaydırıcılar birer parçayı yeniden boyutlandırır.",
        ],
        "Accent colour changes buttons, sliders and highlights. The theme gradient stays the same." => [
            "El color de acento cambia los botones, los deslizadores y los resaltados. El degradado del tema no cambia.",
            "La couleur d’accent change les boutons, les curseurs et les reflets. Le dégradé du thème reste identique.",
            "Die Akzentfarbe ändert Tasten, Regler und Hervorhebungen. Der Verlauf des Designs bleibt gleich.",
            "A cor de destaque muda os botões, os controles deslizantes e os realces. O gradiente do tema não muda.",
            "Акцентный цвет меняет кнопки, ползунки и выделение. Градиент темы остаётся прежним.",
            "Vurgu rengi düğmeleri, kaydırıcıları ve vurguları değiştirir. Tema geçişi aynı kalır.",
        ],
        "Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick." => [
            "Móvil coloca la base bajo tu pulgar. Fijo mantiene el anillo en su sitio, como un stick real.",
            "Mobile place la base sous votre pouce. Fixe garde l’anneau en place, comme un vrai stick.",
            "Mobil legt die Basis unter deinen Daumen. Fest lässt den Ring an Ort und Stelle, wie ein echter Stick.",
            "Móvel coloca a base sob o seu polegar. Fixo mantém o anel no lugar, como um analógico de verdade.",
            "Подвижный ставит основание под большой палец. Неподвижный держит кольцо на месте, как настоящий стик.",
            "Hareketli, tabanı başparmağınızın altına koyar. Sabit, halkayı gerçek bir çubuk gibi yerinde tutar.",
        ],
        "Restores the default theme, accent, button style and sizes." => [
            "Restaura el tema, el acento, el estilo de botones y los tamaños predeterminados.",
            "Restaure le thème, l’accent, le style des boutons et les tailles par défaut.",
            "Stellt das Standarddesign, die Akzentfarbe, den Tastenstil und die Größen wieder her.",
            "Restaura o tema, a cor de destaque, o estilo dos botões e os tamanhos padrão.",
            "Возвращает тему, акцент, стиль кнопок и размеры по умолчанию.",
            "Varsayılan temayı, vurgu rengini, düğme stilini ve boyutları geri yükler.",
        ],
        "Presets change stick feel, deadzone, response curve, swaps and report rate. Theme, language and sizes stay the same." => [
            "Los ajustes cambian el tacto del stick, la zona muerta, la curva de respuesta, los intercambios y la frecuencia de envío. El tema, el idioma y los tamaños no cambian.",
            "Les préréglages changent la sensation du stick, la zone morte, la courbe de réponse, les inversions et la fréquence d’envoi. Le thème, la langue et les tailles restent identiques.",
            "Presets ändern das Stickgefühl, die Totzone, die Antwortkurve, die Tauschoptionen und die Melderate. Design, Sprache und Größen bleiben gleich.",
            "As predefinições mudam o toque do analógico, a zona morta, a curva de resposta, as trocas e a taxa de envio. O tema, o idioma e os tamanhos não mudam.",
            "Профили меняют ощущение стика, мёртвую зону, кривую отклика, замены и частоту отчётов. Тема, язык и размеры остаются прежними.",
            "Ön ayarlar çubuk hissini, ölü bölgeyi, tepki eğrisini, takasları ve rapor hızını değiştirir. Tema, dil ve boyutlar aynı kalır.",
        ],
        "Update" => ["Actualización", "Mise à jour", "Update", "Atualização", "Обновление", "Güncelleme"],
        "Check for updates" => [
            "Buscar actualizaciones",
            "Rechercher des mises à jour",
            "Nach Updates suchen",
            "Verificar atualizações",
            "Проверить обновления",
            "Güncellemeleri denetle",
        ],
        "Up to date" => ["Al día", "À jour", "Aktuell", "Atualizado", "Актуально", "Güncel"],
        "Checking for updates" => [
            "Buscando actualizaciones",
            "Recherche de mises à jour",
            "Suche nach Updates",
            "Verificando atualizações",
            "Проверка обновлений",
            "Güncellemeler denetleniyor",
        ],
        "Update available" => [
            "Actualización disponible",
            "Mise à jour disponible",
            "Update verfügbar",
            "Atualização disponível",
            "Доступно обновление",
            "Güncelleme var",
        ],
        "Downloading update" => [
            "Descargando actualización",
            "Téléchargement de la mise à jour",
            "Update wird geladen",
            "Baixando atualização",
            "Загрузка обновления",
            "Güncelleme indiriliyor",
        ],
        "Installing update" => [
            "Instalando actualización",
            "Installation de la mise à jour",
            "Update wird installiert",
            "Instalando atualização",
            "Установка обновления",
            "Güncelleme kuruluyor",
        ],
        "Update failed" => [
            "Error de actualización",
            "Échec de la mise à jour",
            "Update fehlgeschlagen",
            "Falha na atualização",
            "Ошибка обновления",
            "Güncelleme başarısız",
        ],
        "Allow app installs" => [
            "Permitir instalar apps",
            "Autoriser l’installation d’apps",
            "App-Installation erlauben",
            "Permitir instalar apps",
            "Разрешить установку приложений",
            "Uygulama kurulumuna izin ver",
        ],
        "Allow display over other apps" => [
            "Permitir mostrar sobre otras apps",
            "Autoriser l’affichage par-dessus d’autres apps",
            "Über anderen Apps anzeigen erlauben",
            "Permitir exibir sobre outros apps",
            "Разрешить показ поверх других приложений",
            "Diğer uygulamaların üzerinde göstermeye izin ver",
        ],
        "Needed so Controlatron can reopen itself after the update." => [
            "Necesario para que Controlatron se vuelva a abrir tras la actualización.",
            "Nécessaire pour que Controlatron se rouvre après la mise à jour.",
            "Nötig, damit sich Controlatron nach dem Update wieder öffnet.",
            "Necessário para o Controlatron reabrir após a atualização.",
            "Нужно, чтобы Controlatron снова открылся после обновления.",
            "Controlatron’un güncellemeden sonra yeniden açılması için gerekli.",
        ],
        "Tap to open" => [
            "Toca para abrir",
            "Touchez pour ouvrir",
            "Zum Öffnen tippen",
            "Toque para abrir",
            "Нажмите, чтобы открыть",
            "Açmak için dokunun",
        ],
        "Tap to retry" => [
            "Toca para reintentar",
            "Touchez pour réessayer",
            "Zum Wiederholen tippen",
            "Toque para tentar de novo",
            "Нажмите, чтобы повторить",
            "Yeniden denemek için dokunun",
        ],
        "The app downloads the APK that matches this build: universal, arm64 or armv7." => [
            "La app descarga el APK que coincide con esta versión: universal, arm64 o armv7.",
            "L’application télécharge l’APK adapté à cette version : universel, arm64 ou armv7.",
            "Die App lädt das APK passend zu diesem Build: universell, arm64 oder armv7.",
            "O app baixa o APK que corresponde a esta versão: universal, arm64 ou armv7.",
            "Приложение загружает APK, подходящий этой сборке: универсальный, arm64 или armv7.",
            "Uygulama bu yapıya uyan APK’yı indirir: evrensel, arm64 veya armv7.",
        ],
        "Android asks you to confirm the install. Controlatron reopens after the update." => [
            "Android pide confirmar la instalación. Controlatron se vuelve a abrir tras la actualización.",
            "Android demande de confirmer l’installation. Controlatron se rouvre après la mise à jour.",
            "Android fragt nach der Bestätigung. Controlatron öffnet sich nach dem Update wieder.",
            "O Android pede para confirmar a instalação. O Controlatron reabre após a atualização.",
            "Android попросит подтвердить установку. Controlatron снова откроется после обновления.",
            "Android kurulumu onaylamanızı ister. Controlatron güncellemeden sonra yeniden açılır.",
        ],
        "Could not check or download the update. Check the internet connection and tap again." => [
            "No se pudo buscar ni descargar la actualización. Revisa la conexión a internet y toca de nuevo.",
            "Impossible de rechercher ou télécharger la mise à jour. Vérifiez la connexion Internet et touchez de nouveau.",
            "Update konnte nicht gesucht oder geladen werden. Internetverbindung prüfen und erneut tippen.",
            "Não foi possível verificar nem baixar a atualização. Verifique a conexão à internet e toque de novo.",
            "Не удалось проверить или загрузить обновление. Проверьте подключение к интернету и нажмите снова.",
            "Güncelleme denetlenemedi veya indirilemedi. İnternet bağlantınızı kontrol edip yeniden dokunun.",
        ],
        "MOUSE" => ["RATÓN", "SOURIS", "MAUS", "MOUSE", "МЫШЬ", "FARE"],
        "Mouse mode" => [
            "Modo ratón",
            "Mode souris",
            "Mausmodus",
            "Modo mouse",
            "Режим мыши",
            "Fare modu",
        ],
        "Mouse speed" => [
            "Velocidad del ratón",
            "Vitesse de la souris",
            "Mausgeschwindigkeit",
            "Velocidade do mouse",
            "Скорость мыши",
            "Fare hızı",
        ],
        "Mouse" => ["Ratón", "Souris", "Maus", "Mouse", "Мышь", "Fare"],
        "Gamepad" => ["Mando", "Manette", "Gamepad", "Controle", "Геймпад", "Oyun kolu"],
        "Drag to move\nTap: left click\nTwo fingers: scroll\nTwo-finger tap: right click" => [
            "Arrastra para mover\nToque: clic izquierdo\nDos dedos: desplazar\nToque con dos dedos: clic derecho",
            "Glissez pour déplacer\nToucher : clic gauche\nDeux doigts : défiler\nToucher à deux doigts : clic droit",
            "Ziehen zum Bewegen\nTippen: Linksklick\nZwei Finger: scrollen\nZwei-Finger-Tippen: Rechtsklick",
            "Arraste para mover\nToque: clique esquerdo\nDois dedos: rolar\nToque com dois dedos: clique direito",
            "Проведите для движения\nКасание: левый клик\nДва пальца: прокрутка\nКасание двумя пальцами: правый клик",
            "Hareket için sürükleyin\nDokunma: sol tık\nİki parmak: kaydırma\nİki parmakla dokunma: sağ tık",
        ],
        "LEFT CLICK" => [
            "CLIC IZQUIERDO",
            "CLIC GAUCHE",
            "LINKSKLICK",
            "CLIQUE ESQUERDO",
            "ЛЕВЫЙ КЛИК",
            "SOL TIK",
        ],
        "RIGHT CLICK" => [
            "CLIC DERECHO",
            "CLIC DROIT",
            "RECHTSKLICK",
            "CLIQUE DIREITO",
            "ПРАВЫЙ КЛИК",
            "SAĞ TIK",
        ],
        "Edit layout" => [
            "Editar diseño",
            "Modifier la disposition",
            "Layout bearbeiten",
            "Editar layout",
            "Изменить расположение",
            "Düzeni düzenle",
        ],
        "Done" => ["Listo", "Terminé", "Fertig", "Pronto", "Готово", "Tamam"],
        "Drag a button to move it. Select a button, then use - and + to change its size." => [
            "Arrastra un botón para moverlo. Selecciona un botón y usa - y + para cambiar su tamaño.",
            "Glissez un bouton pour le déplacer. Sélectionnez un bouton, puis utilisez - et + pour changer sa taille.",
            "Ziehe einen Knopf, um ihn zu verschieben. Wähle einen Knopf und ändere seine Größe mit - und +.",
            "Arraste um botão para movê-lo. Selecione um botão e use - e + para mudar o tamanho.",
            "Перетащите кнопку, чтобы переместить её. Выберите кнопку и меняйте размер кнопками - и +.",
            "Bir düğmeyi taşımak için sürükleyin. Bir düğme seçin, boyutunu - ve + ile değiştirin.",
        ],
        "Reset layout" => [
            "Restablecer diseño",
            "Réinitialiser la disposition",
            "Layout zurücksetzen",
            "Redefinir layout",
            "Сбросить расположение",
            "Düzeni sıfırla",
        ],
        "Device profiles" => [
            "Perfiles de dispositivos",
            "Profils d’appareils",
            "Geräteprofile",
            "Perfis de dispositivos",
            "Профили устройств",
            "Cihaz profilleri",
        ],
        "Not set" => ["Sin definir", "Non défini", "Nicht festgelegt", "Não definido", "Не задано", "Ayarlanmadı"],
        "A slot saved while a PC is connected remembers that PC and loads when it connects." => [
            "Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta.",
            "Un emplacement enregistré avec un PC connecté retient ce PC et se charge à sa connexion.",
            "Ein Slot, der bei verbundenem PC gespeichert wird, merkt sich diesen PC und lädt beim Verbinden.",
            "Um espaço salvo com um PC conectado lembra desse PC e carrega quando ele se conecta.",
            "Ячейка, сохранённая при подключённом ПК, запоминает его и загружается при подключении.",
            "Bağlı bir bilgisayarla kaydedilen yuva o bilgisayarı hatırlar ve bağlandığında yüklenir.",
        ],
        "FPS" => ["FPS", "FPS", "FPS", "FPS", "FPS", "FPS"],
        "Turbo" => ["Turbo", "Turbo", "Turbo", "Turbo", "Turbo", "Turbo"],
        "Recovered from a crash" => [
            "Recuperado tras un cierre inesperado",
            "Récupéré après un plantage",
            "Nach einem Absturz wiederhergestellt",
            "Recuperado após um erro",
            "Восстановлено после сбоя",
            "Çökmeden sonra kurtarıldı",
        ],
        "The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer." => [
            "La última ejecución se cerró por un error. Se guardó un archivo de registro en la carpeta de la app. Si vuelve a pasar, envía ese registro al desarrollador.",
            "La dernière exécution s’est arrêtée sur une erreur. Un fichier journal a été enregistré dans le dossier de l’app. Si cela se reproduit, envoyez ce journal au développeur.",
            "Der letzte Lauf wurde wegen eines Fehlers beendet. Eine Protokolldatei wurde im App-Ordner gespeichert. Wenn es wieder passiert, sende dieses Protokoll an den Entwickler.",
            "A última execução fechou por causa de um erro. Um arquivo de registro foi salvo na pasta do app. Se acontecer de novo, envie esse registro ao desenvolvedor.",
            "Прошлый запуск завершился из-за ошибки. Файл журнала сохранён в папке приложения. Если это повторится, отправьте этот журнал разработчику.",
            "Son çalışma bir hata nedeniyle kapandı. Uygulama klasörüne bir günlük dosyası kaydedildi. Tekrar olursa bu günlüğü geliştiriciye gönderin.",
        ],
        "Connect" => ["Conectar", "Connecter", "Verbinden", "Conectar", "Подключить", "Bağlan"],
        "Paired PCs" => ["PCs emparejados", "PC jumelés", "Gekoppelte PCs", "PCs emparelhados", "Сопряжённые ПК", "Eşleşmiş bilgisayarlar"],
        "Del" => ["Borrar", "Suppr.", "Löschen", "Excluir", "Удал.", "Sil"],
        "SEND LOG" => ["ENVIAR REGISTRO", "ENVOYER LE JOURNAL", "PROTOKOLL SENDEN", "ENVIAR REGISTRO", "ОТПРАВИТЬ ЖУРНАЛ", "GÜNLÜĞÜ GÖNDER"],
        "Rename profile" => ["Renombrar perfil", "Renommer le profil", "Profil umbenennen", "Renomear perfil", "Переименовать профиль", "Profili yeniden adlandır"],
        "Profile deleted" => ["Perfil eliminado", "Profil supprimé", "Profil gelöscht", "Perfil excluído", "Профиль удалён", "Profil silindi"],
        "Name saved" => ["Nombre guardado", "Nom enregistré", "Name gespeichert", "Nome salvo", "Имя сохранено", "Ad kaydedildi"],
        "Scroll speed" => ["Velocidad de desplazamiento", "Vitesse de défilement", "Scroll-Geschwindigkeit", "Velocidade de rolagem", "Скорость прокрутки", "Kaydırma hızı"],
        "Invert scroll" => ["Invertir desplazamiento", "Inverser le défilement", "Scrollen umkehren", "Inverter rolagem", "Инвертировать прокрутку", "Kaydırmayı ters çevir"],
        "Turbo A" => ["Turbo A", "Turbo A", "Turbo A", "Turbo A", "Турбо A", "Turbo A"],
        "Turbo B" => ["Turbo B", "Turbo B", "Turbo B", "Turbo B", "Турбо B", "Turbo B"],
        "Turbo X" => ["Turbo X", "Turbo X", "Turbo X", "Turbo X", "Турбо X", "Turbo X"],
        "Turbo Y" => ["Turbo Y", "Turbo Y", "Turbo Y", "Turbo Y", "Турбо Y", "Turbo Y"],
        "Turbo speed" => ["Velocidad Turbo", "Vitesse Turbo", "Turbo-Geschwindigkeit", "Velocidade Turbo", "Скорость турбо", "Turbo hızı"],
        "Auto update in background" => [
            "Actualizar automáticamente en segundo plano",
            "Mise à jour auto en arrière-plan",
            "Automatisch im Hintergrund aktualisieren",
            "Atualizar automaticamente em segundo plano",
            "Автообновление в фоне",
            "Arka planda otomatik güncelle",
        ],
        "When a new version is found, the app downloads it and opens the installer." => [
            "Cuando hay una versión nueva, la app la descarga y abre el instalador.",
            "Quand une nouvelle version est trouvée, l’app la télécharge et ouvre l’installateur.",
            "Wenn eine neue Version gefunden wird, lädt die App sie herunter und öffnet den Installer.",
            "Quando há uma versão nova, o app baixa e abre o instalador.",
            "Когда найдена новая версия, приложение скачивает её и открывает установщик.",
            "Yeni sürüm bulununca uygulama indirir ve yükleyiciyi açar.",
        ],
        "MIDDLE CLICK" => ["CLIC CENTRAL", "CLIC MILIEU", "MITTLERE TASTE", "CLIQUE DO MEIO", "СРЕДНИЙ КЛИК", "ORTA TIK"],
        "A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot." => [
            "Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta. Toca un nombre para renombrarlo o Borrar para quitar la ranura.",
            "Un emplacement enregistré avec un PC connecté retient ce PC et se charge à sa connexion. Touchez un nom pour le renommer, ou Suppr. pour retirer l’emplacement.",
            "Ein Slot, der bei verbundenem PC gespeichert wird, merkt sich diesen PC und lädt beim Verbinden. Tippe auf einen Namen zum Umbenennen oder auf Löschen, um den Slot zu entfernen.",
            "Um espaço salvo com um PC conectado lembra desse PC e carrega quando ele se conecta. Toque num nome para renomear ou Excluir para remover o espaço.",
            "Ячейка, сохранённая при подключённом ПК, запоминает его и загружается при подключении. Нажмите на имя, чтобы переименовать, или Удал., чтобы удалить ячейку.",
            "Bağlı bir bilgisayarla kaydedilen yuva o bilgisayarı hatırlar ve bağlandığında yüklenir. Yeniden adlandırmak için bir ada, kaldırmak için Sil’e dokunun.",
        ],
        "PC" => ["PC", "PC", "PC", "PC", "ПК", "PC"],
        "Diagnostics" => ["Diagnóstico", "Diagnostic", "Diagnose", "Diagnóstico", "Диагностика", "Tanılama"],
        "Share diagnostics" => [
            "Compartir diagnóstico",
            "Partager le diagnostic",
            "Diagnose teilen",
            "Compartilhar diagnóstico",
            "Отправить диагностику",
            "Tanılamayı paylaş",
        ],
        "Link time" => [
            "Tiempo de enlace",
            "Durée de liaison",
            "Verbindungszeit",
            "Tempo de conexão",
            "Время связи",
            "Bağlantı süresi",
        ],
        "Latency" => ["Latencia", "Latence", "Latenz", "Latência", "Задержка", "Gecikme"],
        "Reconnects" => [
            "Reconexiones",
            "Reconnexions",
            "Neuverbindungen",
            "Reconexões",
            "Переподключения",
            "Yeniden bağlanmalar",
        ],
        "Mode" => ["Modo", "Mode", "Modus", "Modo", "Режим", "Mod"],
        "No PC connected" => [
            "Ningún PC conectado",
            "Aucun PC connecté",
            "Kein PC verbunden",
            "Nenhum PC conectado",
            "Нет подключённого ПК",
            "Bağlı bilgisayar yok",
        ],
        "Snooze also lets the screen turn off, to save battery." => [
            "La suspensión también deja que la pantalla se apague, para ahorrar batería.",
            "La veille laisse aussi l’écran s’éteindre, pour économiser la batterie.",
            "Ruhe lässt auch den Bildschirm ausschalten, um Akku zu sparen.",
            "A suspensão também deixa a tela desligar, para economizar bateria.",
            "Сон также позволяет экрану выключиться, чтобы экономить батарею.",
            "Uyku, pil tasarrufu için ekranın da kapanmasına izin verir.",
        ],
        _ => return None,
    };
    Some(row[i])
}

/// Simplified Chinese text for an English UI key. Returns None when the key
/// has no translation yet (the English text is shown instead).
pub fn zh_text(en: &str) -> Option<&'static str> {
    Some(match en {
        "MENU" => "菜单",
        "TAP TO EXIT" => "点击退出",
        "Connected - gamepad ready" => "已连接 - 手柄就绪",
        "Ready - pair from the PC" => "就绪 - 请从电脑配对",
        "Starting Bluetooth..." => "正在启动蓝牙...",
        "Disconnected - reconnecting" => "已断开 - 正在重连",
        "Bluetooth is off" => "蓝牙已关闭",
        "Allow Nearby devices permission" => "请允许“附近设备”权限",
        "No Bluetooth on this phone" => "此手机没有蓝牙",
        "Bluetooth error - retrying" => "蓝牙错误 - 正在重试",
        "Bluetooth HID link is active" => "蓝牙 HID 连接已激活",
        "Open Bluetooth on the PC and pair" => "在电脑上打开蓝牙并配对",
        "Bluetooth permissions are needed" => "需要蓝牙权限",
        "Connection is automatic after pairing" => "配对后会自动连接",
        "Rust build - pad design matches Java v8.1" => "Rust 版本 - 按键布局与 Java v8.1 一致",
        "SETTINGS" => "设置",
        "PAIR A PC" => "配对电脑",
        "Pad" => "手柄",
        "Haptics" => "振动",
        "Buttons" => "按键",
        "Performance" => "性能",
        "Look" => "外观",
        "Feel" => "手感",
        "System" => "系统",
        "Back" => "返回",
        "Theme" => "主题",
        "Button style" => "按键样式",
        "3D buttons (experimental)" => "3D 按键（实验性）",
        "Experimental - not finished yet. The 3D look is a preview; some shapes are still simple." => "实验性功能，尚未完成。3D 外观仅为预览，部分按键仍为简单形状。",
        "Stick mode" => "摇杆模式",
        "Mobile" => "移动",
        "Fixed" => "固定",
        "App" => "应用",
        "All settings" => "全部设置",
        "Settings" => "设置",
        "Language" => "语言",
        "Size" => "尺寸",
        "Pad scale" => "手柄缩放",
        "Stick size" => "摇杆大小",
        "Button size" => "按键大小",
        "Menu button size" => "菜单键大小",
        "Stick style" => "摇杆样式",
        "Auto" => "自动",
        "Style" => "样式",
        "Accent colour" => "强调色",
        "Custom colour" => "自定义颜色",
        "Stick" => "摇杆",
        "Stick travel" => "摇杆行程",
        "Knob travel" => "摇杆帽行程",
        "Invert X" => "反转 X 轴",
        "Invert Y" => "反转 Y 轴",
        "Touch haptics" => "触摸振动",
        "Haptic strength" => "振动强度",
        "Haptic length" => "振动时长",
        "Test vibration" => "测试振动",
        "Swap A/B and X/Y" => "交换 A/B 和 X/Y",
        "Swap left and right sticks" => "交换左右摇杆",
        "Swap L/R and ZL/ZR" => "交换 L/R 和 ZL/ZR",
        "Menu button on the left" => "菜单键放在左侧",
        "Deadzone" => "死区",
        "Response curve" => "响应曲线",
        "Linear" => "线性",
        "Precision" => "精准",
        "Responsive" => "灵敏",
        "Turbo" => "极速",
        "Report rate" => "报告率",
        "App language" => "应用语言",
        "Startup" => "启动",
        "Show splash screen" => "显示启动画面",
        "Keep screen on" => "保持屏幕常亮",
        "Snooze when idle" => "空闲时休眠",
        "Snooze after" => "休眠时间",
        "Snooze - tap to wake" => "休眠中 - 点击唤醒",
        "Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake." => "休眠会在一段时间未触摸手柄后停止发送输入报告，以节省电量。点击屏幕即可唤醒。",
        "Statistics" => "统计",
        "Reports sent" => "已发送报告",
        "Send failures" => "发送失败",
        "Link" => "连接",
        "Connected" => "已连接",
        "Ready" => "就绪",
        "Reconnecting" => "正在重连",
        "Bluetooth off" => "蓝牙已关闭",
        "Permission needed" => "需要权限",
        "Starting" => "正在启动",
        "About" => "关于",
        "Developer" => "开发者",
        "Publisher" => "发行商",
        "Version" => "版本",
        "Engine" => "引擎",
        "Pad design" => "按键布局",
        "Reset" => "重置",
        "Reset all settings" => "重置所有设置",
        "Reset counters" => "重置计数",
        "Show tutorial again" => "再次显示教程",
        "Game presets" => "游戏预设",
        "Default" => "默认",
        "FPS" => "FPS",
        "Racing" => "竞速",
        "Casual" => "休闲",
        "Fighting" => "格斗",
        "Retro" => "街机",
        "MOBA" => "MOBA",
        "Platformer" => "平台",
        "Profiles" => "配置档案",
        "Slot" => "档案",
        "Save" => "保存",
        "Load" => "读取",
        "SKIP" => "跳过",
        "NEXT" => "下一步",
        "START" => "开始",
        "Stores theme, look, feel and sizes in a slot. Load brings them back." => {
            "将主题、外观、手感和尺寸保存到档案。读取可恢复这些设置。"
        }
        "Pad scale changes the whole deck. The other sliders resize one part each." => {
            "手柄缩放会改变整个手柄。其他滑块分别调整各个部分。"
        }
        "Accent colour changes buttons, sliders and highlights. The theme gradient stays the same." => {
            "强调色会改变按键、滑块和高亮。主题渐变保持不变。"
        }
        "Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick." => {
            "移动模式会把底座放在拇指下方。固定模式会让圆环保持在原位，像真实摇杆一样。"
        }
        "Restores the default theme, accent, button style and sizes." => {
            "恢复默认主题、强调色、按键样式和尺寸。"
        }
        "Presets change stick feel, deadzone, response curve, swaps and report rate. Theme, language and sizes stay the same." => {
            "预设会改变摇杆手感、死区、响应曲线、交换设置和报告率。主题、语言和尺寸保持不变。"
        }
        "Update" => "更新",
        "Check for updates" => "检查更新",
        "Up to date" => "已是最新",
        "Checking for updates" => "正在检查更新",
        "Update available" => "有可用更新",
        "Downloading update" => "正在下载更新",
        "Installing update" => "正在安装更新",
        "Update failed" => "更新失败",
        "Allow app installs" => "允许安装应用",
        "Allow display over other apps" => "允许显示在其他应用上层",
        "Needed so Controlatron can reopen itself after the update." => {
            "用于在更新后自动重新打开 Controlatron。"
        },
        "Tap to open" => "点按打开",
        "Tap to retry" => "点按重试",
        "The app downloads the APK that matches this build: universal, arm64 or armv7." => {
            "应用会下载与当前版本匹配的 APK：通用版、arm64 或 armv7。"
        }
        "Android asks you to confirm the install. Controlatron reopens after the update." => {
            "Android 会请你确认安装。更新后 Controlatron 会自动重新打开。"
        }
        "Could not check or download the update. Check the internet connection and tap again." => {
            "无法检查或下载更新。请检查网络连接后再点按一次。"
        }
        "MOUSE" => "鼠标",
        "Mouse mode" => "鼠标模式",
        "Mouse speed" => "鼠标速度",
        "Mouse" => "鼠标",
        "Gamepad" => "游戏手柄",
        "Drag to move\nTap: left click\nTwo fingers: scroll\nTwo-finger tap: right click" => {
            "拖动移动光标\n轻点：左键\n双指：滚动\n双指轻点：右键"
        }
        "LEFT CLICK" => "左键",
        "RIGHT CLICK" => "右键",
        "Edit layout" => "编辑布局",
        "Done" => "完成",
        "Drag a button to move it. Select a button, then use - and + to change its size." => {
            "拖动按键可移动。选中按键后，用 - 和 + 调整大小。"
        }
        "Reset layout" => "重置布局",
        "Device profiles" => "设备配置",
        "Not set" => "未设置",
        "A slot saved while a PC is connected remembers that PC and loads when it connects." => {
            "在连接电脑时保存的槽位会记住该电脑，并在它连接时自动加载。"
        }
        "Allow Bluetooth permission" => "允许蓝牙权限",
        "PC has no Bluetooth?" => "电脑没有蓝牙？",
        "GOT IT" => "知道了",
        "Update needs a fresh install" => "更新需要全新安装",
        "Tap to remove old app" => "点按移除旧应用",
        "The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK." => {
            "新更新已保存到“下载”文件夹。由于签名密钥已更换，安卓无法在旧版本上直接安装。点按该行并确认移除，然后打开“下载”安装新的 APK。"
        }
        "Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron." => {
            "请使用 USB 蓝牙适配器。Windows 自带它的驱动，所以电脑不需要安装任何软件或应用。插上适配器，点按“与电脑配对”，然后在 Windows 打开“设置 > 蓝牙和设备 > 添加设备”，选择 Controlatron。"
        }
        "Recovered from a crash" => "已从错误中恢复",
        "The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer." => {
            "上次运行因错误而关闭。应用文件夹中已保存日志文件。如果再次发生，请把该日志发送给开发者。"
        }
        "Connect" => "连接",
        "Paired PCs" => "已配对的电脑",
        "Del" => "删除",
        "SEND LOG" => "发送日志",
        "Rename profile" => "重命名档案",
        "Profile deleted" => "档案已删除",
        "Name saved" => "名称已保存",
        "Scroll speed" => "滚动速度",
        "Invert scroll" => "反转滚动方向",
        "Turbo A" => "连发 A",
        "Turbo B" => "连发 B",
        "Turbo X" => "连发 X",
        "Turbo Y" => "连发 Y",
        "Turbo speed" => "连发速度",
        "Auto update in background" => "后台自动更新",
        "When a new version is found, the app downloads it and opens the installer." => "发现新版本后，应用会自动下载并打开安装程序。",
        "MIDDLE CLICK" => "中键点击",
        "A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot." => "在连接电脑时保存的槽位会记住该电脑，并在它连接时自动加载。点按名称可重命名，点按“删除”可移除槽位。",
        "PC" => "电脑",
        "Diagnostics" => "诊断",
        "Share diagnostics" => "分享诊断",
        "Link time" => "连接时间",
        "Latency" => "延迟",
        "Reconnects" => "重连次数",
        "Mode" => "模式",
        "No PC connected" => "未连接电脑",
        "Snooze also lets the screen turn off, to save battery." => "睡眠模式也会让屏幕自动关闭，以节省电量。",
        _ => return None,
    })
}

// ---- themes and button styles -----------------------------------------------

pub const THEME_NAMES_ES: [&str; 8] = [
    "Medianoche", "Océano", "Sakura", "Bosque", "Luz de día", "Atardecer", "Uva", "Carbón",
];
pub const THEME_NAMES_FR: [&str; 8] = [
    "Minuit", "Océan", "Sakura", "Forêt", "Clair", "Coucher", "Raisin", "Carbone",
];
pub const THEME_NAMES_DE: [&str; 8] = [
    "Mitternacht", "Ozean", "Sakura", "Wald", "Tageslicht", "Sonnenuntergang", "Traube", "Kohle",
];
pub const THEME_NAMES_PT: [&str; 8] = [
    "Meia-noite", "Oceano", "Sakura", "Floresta", "Luz do dia", "Pôr do sol", "Uva", "Carvão",
];
pub const THEME_NAMES_RU: [&str; 8] = [
    "Полночь", "Океан", "Сакура", "Лес", "Дневной", "Закат", "Виноград", "Уголь",
];
pub const THEME_NAMES_TR: [&str; 8] = [
    "Gece yarısı", "Okyanus", "Sakura", "Orman", "Gündüz", "Gün batımı", "Üzüm", "Karbon",
];
pub const THEME_NAMES_IT: [&str; 8] = [
    "Mezzanotte", "Oceano", "Sakura", "Foresta", "Luce del giorno", "Tramonto", "Uva", "Carbone",
];
pub const THEME_NAMES_NL: [&str; 8] = [
    "Middernacht", "Oceaan", "Sakura", "Bos", "Daglicht", "Zonsondergang", "Druif", "Koolstof",
];

pub fn theme_names(lang: usize) -> &'static [&'static str; crate::config::THEME_COUNT] {
    match lang {
        0 => &crate::config::THEME_NAMES_AR,
        2 => &crate::config::THEME_NAMES_ZH,
        3 => &THEME_NAMES_ES,
        4 => &THEME_NAMES_FR,
        5 => &THEME_NAMES_DE,
        6 => &THEME_NAMES_PT,
        7 => &THEME_NAMES_RU,
        8 => &THEME_NAMES_TR,
        9 => &THEME_NAMES_IT,
        10 => &THEME_NAMES_NL,
        _ => &crate::config::THEME_NAMES,
    }
}

pub fn button_style_name(lang: usize, idx: usize) -> &'static str {
    let i = idx.min(2);
    match lang {
        0 => crate::config::BUTTON_STYLE_AR[i],
        2 => crate::config::BUTTON_STYLE_ZH[i],
        _ => crate::config::BUTTON_STYLE_NAMES[i],
    }
}

// ---- tutorial ---------------------------------------------------------------

pub fn tutorial_pages(lang: usize) -> [(&'static str, &'static str); 4] {
    match lang {
        0 => [
            ("أهلاً", "هذا الهاتف صار يد لعبة."),
            ("العب", "اليد تملأ الشاشة. زر MENU الدائري يفتح القائمة."),
            ("الاقتران", "المس «اربط حاسوباً»، ثم أضف اليد في بلوتوث ويندوز أو أندرويد أو لينكس."),
            (
                "اجعله لك",
                "8 سمات، 8 إعدادات لعب جاهزة، 3 ملفات محفوظة، 11 لغة، وتحكم كامل في الحجم والإحساس.",
            ),
        ],
        2 => [
            ("欢迎", "这部手机现在是一个游戏手柄。"),
            ("游玩", "手柄铺满屏幕。圆形 MENU 按钮可打开此菜单。"),
            ("配对", "点击“配对电脑”，然后在 Windows、Android 或 Linux 的蓝牙中添加手柄。"),
            (
                "个性化",
                "8 款主题、8 种游戏预设、3 个已保存档案、11 种语言，以及完整的尺寸和手感控制。",
            ),
        ],
        3 => [
            ("Bienvenido", "Este teléfono ya es un mando de juegos."),
            ("Juega", "El mando llena la pantalla. El botón redondo MENÚ abre este panel."),
            (
                "Empareja",
                "Toca EMPAREJAR UN PC y luego añade el mando en el Bluetooth de Windows, Android o Linux.",
            ),
            (
                "Hazlo tuyo",
                "8 temas, 8 ajustes de juego, 3 perfiles guardados, 11 idiomas y control total del tamaño y del tacto.",
            ),
        ],
        4 => [
            ("Bienvenue", "Ce téléphone est maintenant une manette de jeu."),
            ("Jouer", "La manette remplit l’écran. Le bouton rond MENU ouvre ce panneau."),
            (
                "Associer",
                "Touchez ASSOCIER UN PC, puis ajoutez la manette dans le Bluetooth de Windows, Android ou Linux.",
            ),
            (
                "À votre goût",
                "8 thèmes, 8 préréglages de jeu, 3 profils enregistrés, 11 langues et un contrôle total de la taille et de la sensation.",
            ),
        ],
        5 => [
            ("Willkommen", "Dieses Telefon ist jetzt ein Gamepad."),
            ("Spielen", "Das Pad füllt den Bildschirm. Die runde MENÜ-Taste öffnet dieses Menü."),
            (
                "Koppeln",
                "Tippe auf PC KOPPELN und füge das Pad dann im Bluetooth von Windows, Android oder Linux hinzu.",
            ),
            (
                "Mach es zu deinem",
                "8 Designs, 8 Spiel-Presets, 3 gespeicherte Profile, 11 Sprachen und volle Kontrolle über Größe und Gefühl.",
            ),
        ],
        6 => [
            ("Bem-vindo", "Este celular agora é um controle de jogos."),
            ("Jogar", "O controle preenche a tela. O botão redondo MENU abre este painel."),
            (
                "Emparelhar",
                "Toque em EMPARELHAR UM PC e adicione o controle no Bluetooth do Windows, Android ou Linux.",
            ),
            (
                "Do seu jeito",
                "8 temas, 8 predefinições de jogo, 3 perfis salvos, 11 idiomas e controle total do tamanho e do toque.",
            ),
        ],
        7 => [
            ("Добро пожаловать", "Теперь этот телефон — игровой геймпад."),
            (
                "Игра",
                "Геймпад занимает весь экран. Круглая кнопка МЕНЮ открывает эту панель.",
            ),
            (
                "Подключение",
                "Нажмите «ПОДКЛЮЧИТЬ ПК», затем добавьте геймпад в Bluetooth Windows, Android или Linux.",
            ),
            (
                "Настройте под себя",
                "8 тем, 8 игровых профилей, 3 сохранённых профиля, 11 языков и полный контроль размера и ощущений.",
            ),
        ],
        8 => [
            ("Hoş geldiniz", "Bu telefon artık bir oyun kolu."),
            ("Oyna", "Kol ekranı kaplar. Yuvarlak MENÜ düğmesi bu paneli açar."),
            (
                "Eşleştir",
                "BİLGİSAYAR EŞLEŞTİR’e dokunun, sonra kolu Windows, Android veya Linux Bluetooth’una ekleyin.",
            ),
            (
                "Kendine göre yap",
                "8 tema, 8 oyun ön ayarı, 3 kayıtlı profil, 11 dil ve boyut ile his üzerinde tam kontrol.",
            ),
        ],
        9 => [
            ("Benvenuto", "Questo telefono ora è un controller per giochi."),
            (
                "Gioca",
                "Il controller riempie lo schermo. Il pulsante rotondo MENU apre questo pannello.",
            ),
            (
                "Associa",
                "Tocca ASSOCIA UN PC, poi aggiungi il controller nel Bluetooth di Windows, Android o Linux.",
            ),
            (
                "Personalizzalo",
                "8 temi, 8 preimpostazioni di gioco, 3 profili salvati, 11 lingue e controllo totale di dimensioni e sensazioni.",
            ),
        ],
        10 => [
            ("Welkom", "Deze telefoon is nu een gamecontroller."),
            (
                "Spelen",
                "De controller vult het scherm. De ronde knop MENU opent dit paneel.",
            ),
            (
                "Koppelen",
                "Tik op PC KOPPELEN en voeg de controller toe in Bluetooth van Windows, Android of Linux.",
            ),
            (
                "Maak het van jou",
                "8 thema’s, 8 spelvoorinstellingen, 3 opgeslagen profielen, 11 talen en volledige controle over grootte en gevoel.",
            ),
        ],
        _ => [
            ("Welcome", "This phone is now a gamepad."),
            ("Play", "The pad fills the screen. The round MENU button opens this drawer."),
            (
                "Pair",
                "Tap PAIR A PC, then add the pad in Windows, Android or Linux Bluetooth.",
            ),
            (
                "Make it yours",
                "8 themes, 8 game presets, 3 saved profiles, 11 languages, and full control of size and feel.",
            ),
        ],
    }
}

// ---- toasts -----------------------------------------------------------------

pub fn toast_saved(lang: usize, slot: usize) -> String {
    match lang {
        0 => format!("تم حفظ الملف {slot}"),
        2 => format!("已保存档案 {slot}"),
        3 => format!("Perfil {slot} guardado"),
        4 => format!("Profil {slot} enregistré"),
        5 => format!("Profil {slot} gespeichert"),
        6 => format!("Perfil {slot} salvo"),
        7 => format!("Профиль {slot} сохранён"),
        8 => format!("Profil {slot} kaydedildi"),
        9 => format!("Profilo {slot} salvato"),
        10 => format!("Profiel {slot} opgeslagen"),
        _ => format!("Profile {slot} saved"),
    }
}

pub fn toast_loaded(lang: usize, slot: usize) -> String {
    match lang {
        0 => format!("تم تحميل الملف {slot}"),
        2 => format!("已载入档案 {slot}"),
        3 => format!("Perfil {slot} cargado"),
        4 => format!("Profil {slot} chargé"),
        5 => format!("Profil {slot} geladen"),
        6 => format!("Perfil {slot} carregado"),
        7 => format!("Профиль {slot} загружен"),
        8 => format!("Profil {slot} yüklendi"),
        9 => format!("Profilo {slot} caricato"),
        10 => format!("Profiel {slot} geladen"),
        _ => format!("Profile {slot} loaded"),
    }
}

pub fn toast_empty(lang: usize) -> &'static str {
    match lang {
        0 => "لا يوجد ملف محفوظ",
        2 => "此档案为空",
        3 => "No hay ningún perfil guardado en esta ranura",
        4 => "Aucun profil enregistré dans cet emplacement",
        5 => "Kein gespeichertes Profil in diesem Platz",
        6 => "Nenhum perfil salvo neste espaço",
        7 => "В этой ячейке нет сохранённого профиля",
        8 => "Bu yuvada kayıtlı profil yok",
        9 => "Nessun profilo salvato in questo slot",
        10 => "Geen opgeslagen profiel in deze sleuf",
        _ => "No saved profile in this slot",
    }
}

/// Extra language-specific items for the tutorial buttons.
pub fn tutorial_skip(lang: usize) -> &'static str {
    tr(lang, "SKIP", "تخطي")
}

pub fn tutorial_next(lang: usize, last: bool) -> &'static str {
    if last {
        tr(lang, "START", "ابدأ")
    } else {
        tr(lang, "NEXT", "التالي")
    }
}
