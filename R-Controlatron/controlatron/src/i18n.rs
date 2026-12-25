//! UI languages: Arabic, English, Chinese, Spanish and French.
//!
//! Every visible UI string goes through `tr(lang, en, ar)`. Arabic and English
//! use the strings passed by the caller, Chinese uses the `zh_text` lookup,
//! Spanish and French use the `other` table, keyed by the English text.

pub const LANG_COUNT: usize = 5;
pub const LANG_AR: usize = 0;
pub const LANG_EN: usize = 1;
pub const LANG_ZH: usize = 2;

/// Native names shown in the language picker.
pub const LANG_NAMES: [&str; LANG_COUNT] = ["العربية", "English", "中文", "Español", "Français"];

pub fn rtl(lang: usize) -> bool {
    lang == LANG_AR
}

pub fn is_zh(lang: usize) -> bool {
    lang == LANG_ZH
}

/// Old configs may hold a removed language (5..10); they fall back to English.
pub fn clamp_lang(lang: i32) -> usize {
    if lang < 0 {
        LANG_AR
    } else if lang as usize >= LANG_COUNT {
        LANG_EN
    } else {
        lang as usize
    }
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
        _ => other(lang, en).unwrap_or(en),
    }
}

/// UI text for Spanish and French, keyed by the English string.
fn other(lang: usize, en: &str) -> Option<&'static str> {
    let i = lang.checked_sub(3)?;
    if i > 1 {
        return None;
    }
    let row: [&'static str; 2] = match en {

        "MENU" => ["MENÚ", "MENU"],
        "TAP TO EXIT" => ["TOCA PARA SALIR", "TOUCHEZ POUR QUITTER"],
        "Connected - gamepad ready" => ["Conectado: mando listo", "Connecté : manette prête"],
        "Ready - pair from the PC" => ["Listo: empareja desde el PC", "Prêt : associez depuis le PC"],
        "Starting Bluetooth..." => ["Iniciando Bluetooth…", "Démarrage du Bluetooth…"],
        "Disconnected - reconnecting" => ["Desconectado: reconectando", "Déconnecté : reconnexion"],
        "Bluetooth is off" => ["El Bluetooth está desactivado", "Le Bluetooth est désactivé"],
        "Allow Nearby devices permission" => ["Permite el permiso Dispositivos cercanos", "Autorisez l’autorisation Appareils à proximité"],
        "Allow Bluetooth permission" => ["Permitir permiso de Bluetooth", "Autoriser l’autorisation Bluetooth"],
        "PC has no Bluetooth?" => ["¿El PC no tiene Bluetooth?", "Le PC n’a pas de Bluetooth ?"],
        "GOT IT" => ["ENTENDIDO", "COMPRIS"],
        "Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron." => ["Usa un adaptador Bluetooth USB. Windows ya incluye su controlador, así que el PC no necesita software ni app. Conecta el adaptador, toca EMPAREJAR UN PC y en Windows abre Configuración > Bluetooth y dispositivos > Agregar dispositivo y elige Controlatron.", "Utilisez une clé Bluetooth USB. Windows intègre son pilote, le PC n’a donc besoin d’aucun logiciel ni d’aucune app. Branchez la clé, touchez ASSOCIER UN PC, puis dans Windows ouvrez Paramètres > Bluetooth et appareils > Ajouter un appareil et choisissez Controlatron."],
        "Update needs a fresh install" => ["La actualización necesita una instalación nueva", "La mise à jour demande une nouvelle installation"],
        "Tap to remove old app" => ["Toca para quitar la app vieja", "Touchez pour retirer l’ancienne app"],
        "The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK." => ["La nueva actualización está en Descargas. Android no puede instalarla sobre la versión vieja porque cambió la clave de firma. Toca la fila, confirma la eliminación y luego abre Descargas e instala el APK nuevo.", "La nouvelle mise à jour est dans Téléchargements. Android ne peut pas l’installer sur l’ancienne version car la clé de signature a changé. Touchez la ligne, confirmez la suppression, puis ouvrez Téléchargements et installez le nouvel APK."],
        "No Bluetooth on this phone" => ["Este teléfono no tiene Bluetooth", "Ce téléphone n’a pas de Bluetooth"],
        "Bluetooth error - retrying" => ["Error de Bluetooth: reintentando", "Erreur Bluetooth : nouvel essai"],
        "Bluetooth HID link is active" => ["El enlace HID de Bluetooth está activo", "La liaison HID Bluetooth est active"],
        "Open Bluetooth on the PC and pair" => ["Abre Bluetooth en el PC y empareja", "Ouvrez le Bluetooth sur le PC et associez"],
        "Bluetooth permissions are needed" => ["Se necesitan permisos de Bluetooth", "Les autorisations Bluetooth sont nécessaires"],
        "Connection is automatic after pairing" => ["La conexión es automática tras emparejar", "La connexion est automatique après l’association"],
        "Rust build - pad design matches Java v8.1" => ["Versión Rust: el diseño del mando coincide con Java v8.1", "Version Rust : le design de la manette correspond à Java v8.1"],
        "SETTINGS" => ["AJUSTES", "PARAMÈTRES"],
        "PAIR A PC" => ["EMPAREJAR UN PC", "ASSOCIER UN PC"],
        "Pad" => ["Mando", "Manette"],
        "Haptics" => ["Vibración", "Vibration"],
        "Buttons" => ["Botones", "Boutons"],
        "Performance" => ["Rendimiento", "Réactivité"],
        "Look" => ["Aspecto", "Apparence"],
        "Feel" => ["Tacto", "Sensation"],
        "System" => ["Sistema", "Système"],
        "Back" => ["Atrás", "Retour"],
        "Theme" => ["Tema", "Thème"],
        "Button style" => ["Estilo de botones", "Style des boutons"],
        "3D buttons (experimental)" => ["Botones 3D (experimental)", "Boutons 3D (expérimental)"],
        "Experimental - not finished yet. The 3D look is a preview; some shapes are still simple." => ["Experimental: aún no está terminado. El aspecto 3D es una vista previa; algunas formas siguen siendo simples.", "Expérimental : pas encore terminé. Le rendu 3D est un aperçu ; certaines formes restent simples."],
        "Stick mode" => ["Modo del stick", "Mode du stick"],
        "Mobile" => ["Móvil", "Mobile"],
        "Fixed" => ["Fijo", "Fixe"],
        "App" => ["App", "Application"],
        "All settings" => ["Todos los ajustes", "Tous les paramètres"],
        "Settings" => ["Ajustes", "Paramètres"],
        "Language" => ["Idioma", "Langue"],
        "Size" => ["Tamaño", "Taille"],
        "Pad scale" => ["Escala del mando", "Échelle de la manette"],
        "Stick size" => ["Tamaño del stick", "Taille du stick"],
        "Button size" => ["Tamaño de botones", "Taille des boutons"],
        "Menu button size" => ["Tamaño del botón Menú", "Taille du bouton Menu"],
        "Stick style" => ["Estilo del stick", "Style du stick"],
        "Auto" => ["Automático", "Automatique"],
        "Style" => ["Estilo", "Style"],
        "Accent colour" => ["Color de acento", "Couleur d’accent"],
        "Custom colour" => ["Color personalizado", "Couleur personnalisée"],
        "Stick" => ["Stick", "Stick"],
        "Stick travel" => ["Recorrido del stick", "Course du stick"],
        "Knob travel" => ["Recorrido del pomo", "Course du chapeau"],
        "Invert X" => ["Invertir X", "Inverser X"],
        "Invert Y" => ["Invertir Y", "Inverser Y"],
        "Touch haptics" => ["Vibración táctil", "Retour haptique"],
        "Haptic strength" => ["Intensidad de vibración", "Intensité du retour"],
        "Haptic length" => ["Duración de vibración", "Durée du retour"],
        "Test vibration" => ["Probar vibración", "Tester la vibration"],
        "Swap A/B and X/Y" => ["Intercambiar A/B y X/Y", "Inverser A/B et X/Y"],
        "Swap L/R and ZL/ZR" => ["Intercambiar L/R y ZL/ZR", "Inverser L/R et ZL/ZR"],
        "Swap left and right sticks" => ["Intercambiar sticks izquierdo y derecho", "Inverser sticks gauche et droit"],
        "Menu button on the left" => ["Botón Menú a la izquierda", "Bouton Menu à gauche"],
        "Deadzone" => ["Zona muerta", "Zone morte"],
        "Response curve" => ["Curva de respuesta", "Courbe de réponse"],
        "Linear" => ["Lineal", "Linéaire"],
        "Precision" => ["Precisión", "Précision"],
        "Responsive" => ["Reactivo", "Réactif"],
        "Report rate" => ["Frecuencia de envío", "Fréquence d’envoi"],
        "App language" => ["Idioma de la app", "Langue de l’application"],
        "Startup" => ["Inicio", "Démarrage"],
        "Show splash screen" => ["Mostrar pantalla de inicio", "Afficher l’écran de démarrage"],
        "Keep screen on" => ["Mantener la pantalla encendida", "Garder l’écran allumé"],
        "Snooze when idle" => ["Suspensión en reposo", "Veille si inactif"],
        "Snooze after" => ["Suspender tras", "Veille après"],
        "Snooze - tap to wake" => ["Reposo: toca para activar", "Veille : touchez pour réveiller"],
        "Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake." => ["La suspensión detiene los informes de entrada cuando no tocas el mando durante un tiempo, para ahorrar batería. Toca la pantalla para activar.", "La veille arrête les rapports d’entrée quand vous ne touchez pas la manette pendant un moment, pour économiser la batterie. Touchez l’écran pour réveiller."],
        "Statistics" => ["Estadísticas", "Statistiques"],
        "Reports sent" => ["Informes enviados", "Rapports envoyés"],
        "Send failures" => ["Fallos de envío", "Échecs d’envoi"],
        "Link" => ["Enlace", "Liaison"],
        "Connected" => ["Conectado", "Connecté"],
        "Ready" => ["Listo", "Prêt"],
        "Reconnecting" => ["Reconectando", "Reconnexion"],
        "Bluetooth off" => ["Bluetooth desactivado", "Bluetooth désactivé"],
        "Permission needed" => ["Permiso necesario", "Autorisation requise"],
        "Starting" => ["Iniciando", "Démarrage"],
        "About" => ["Acerca de", "À propos"],
        "Developer" => ["Desarrollador", "Développeur"],
        "Publisher" => ["Editorial", "Éditeur"],
        "Version" => ["Versión", "Version"],
        "Engine" => ["Motor", "Moteur"],
        "Pad design" => ["Diseño del mando", "Design de la manette"],
        "Reset" => ["Restablecer", "Réinitialiser"],
        "Reset all settings" => ["Restablecer todos los ajustes", "Réinitialiser tous les paramètres"],
        "Reset counters" => ["Restablecer contadores", "Réinitialiser les compteurs"],
        "Show tutorial again" => ["Mostrar el tutorial de nuevo", "Afficher à nouveau le tutoriel"],
        "Game presets" => ["Ajustes de juego", "Préréglages de jeu"],
        "Default" => ["Predeterminado", "Par défaut"],
        "Racing" => ["Carreras", "Course"],
        "Casual" => ["Casual", "Décontracté"],
        "Fighting" => ["Lucha", "Combat"],
        "Retro" => ["Retro", "Rétro"],
        "MOBA" => ["MOBA", "MOBA"],
        "Platformer" => ["Plataformas", "Plateforme"],
        "Profiles" => ["Perfiles", "Profils"],
        "Slot" => ["Ranura", "Emplacement"],
        "Save" => ["Guardar", "Enregistrer"],
        "Load" => ["Cargar", "Charger"],
        "SKIP" => ["OMITIR", "PASSER"],
        "NEXT" => ["SIGUIENTE", "SUIVANT"],
        "START" => ["EMPEZAR", "COMMENCER"],
        "Stores theme, look, feel and sizes in a slot. Load brings them back." => ["Guarda el tema, el aspecto, el tacto y los tamaños en una ranura. Cargar los recupera.", "Enregistre le thème, l’apparence, la sensation et les tailles dans un emplacement. Charger les restaure."],
        "Pad scale changes the whole deck. The other sliders resize one part each." => ["La escala del mando cambia todo el panel. Los demás deslizadores cambian una parte cada uno.", "L’échelle de la manette modifie tout le panneau. Les autres curseurs redimensionnent chacun une partie."],
        "Accent colour changes buttons, sliders and highlights. The theme gradient stays the same." => ["El color de acento cambia los botones, los deslizadores y los resaltados. El degradado del tema no cambia.", "La couleur d’accent change les boutons, les curseurs et les reflets. Le dégradé du thème reste identique."],
        "Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick." => ["Móvil coloca la base bajo tu pulgar. Fijo mantiene el anillo en su sitio, como un stick real.", "Mobile place la base sous votre pouce. Fixe garde l’anneau en place, comme un vrai stick."],
        "Restores the default theme, accent, button style and sizes." => ["Restaura el tema, el acento, el estilo de botones y los tamaños predeterminados.", "Restaure le thème, l’accent, le style des boutons et les tailles par défaut."],
        "Presets change stick feel, deadzone, response curve, swaps and report rate. Theme, language and sizes stay the same." => ["Los ajustes cambian el tacto del stick, la zona muerta, la curva de respuesta, los intercambios y la frecuencia de envío. El tema, el idioma y los tamaños no cambian.", "Les préréglages changent la sensation du stick, la zone morte, la courbe de réponse, les inversions et la fréquence d’envoi. Le thème, la langue et les tailles restent identiques."],
        "Update" => ["Actualización", "Mise à jour"],
        "Check for updates" => ["Buscar actualizaciones", "Rechercher des mises à jour"],
        "Up to date" => ["Al día", "À jour"],
        "Checking for updates" => ["Buscando actualizaciones", "Recherche de mises à jour"],
        "Update available" => ["Actualización disponible", "Mise à jour disponible"],
        "Downloading update" => ["Descargando actualización", "Téléchargement de la mise à jour"],
        "Installing update" => ["Instalando actualización", "Installation de la mise à jour"],
        "Update failed" => ["Error de actualización", "Échec de la mise à jour"],
        "Allow app installs" => ["Permitir instalar apps", "Autoriser l’installation d’apps"],
        "Allow display over other apps" => ["Permitir mostrar sobre otras apps", "Autoriser l’affichage par-dessus d’autres apps"],
        "Needed so Controlatron can reopen itself after the update." => ["Necesario para que Controlatron se vuelva a abrir tras la actualización.", "Nécessaire pour que Controlatron se rouvre après la mise à jour."],
        "Tap to open" => ["Toca para abrir", "Touchez pour ouvrir"],
        "Tap to retry" => ["Toca para reintentar", "Touchez pour réessayer"],
        "The app downloads the APK that matches this build: universal, arm64 or armv7." => ["La app descarga el APK que coincide con esta versión: universal, arm64 o armv7.", "L’application télécharge l’APK adapté à cette version : universel, arm64 ou armv7."],
        "Android asks you to confirm the install. Controlatron reopens after the update." => ["Android pide confirmar la instalación. Controlatron se vuelve a abrir tras la actualización.", "Android demande de confirmer l’installation. Controlatron se rouvre après la mise à jour."],
        "Could not check or download the update. Check the internet connection and tap again." => ["No se pudo buscar ni descargar la actualización. Revisa la conexión a internet y toca de nuevo.", "Impossible de rechercher ou télécharger la mise à jour. Vérifiez la connexion Internet et touchez de nouveau."],
        "Gamepad" => ["Mando", "Manette"],
        "Edit layout" => ["Editar diseño", "Modifier la disposition"],
        "Done" => ["Listo", "Terminé"],
        "Drag a button to move it. Select a button, then use - and + to change its size." => ["Arrastra un botón para moverlo. Selecciona un botón y usa - y + para cambiar su tamaño.", "Glissez un bouton pour le déplacer. Sélectionnez un bouton, puis utilisez - et + pour changer sa taille."],
        "Reset layout" => ["Restablecer diseño", "Réinitialiser la disposition"],
        "Device profiles" => ["Perfiles de dispositivos", "Profils d’appareils"],
        "Not set" => ["Sin definir", "Non défini"],
        "A slot saved while a PC is connected remembers that PC and loads when it connects." => ["Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta.", "Un emplacement enregistré avec un PC connecté retient ce PC et se charge à sa connexion."],
        "FPS" => ["FPS", "FPS"],
        "Turbo" => ["Turbo", "Turbo"],
        "Recovered from a crash" => ["Recuperado tras un cierre inesperado", "Récupéré après un plantage"],
        "The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer." => ["La última ejecución se cerró por un error. Se guardó un archivo de registro en la carpeta de la app. Si vuelve a pasar, envía ese registro al desarrollador.", "La dernière exécution s’est arrêtée sur une erreur. Un fichier journal a été enregistré dans le dossier de l’app. Si cela se reproduit, envoyez ce journal au développeur."],
        "Connect" => ["Conectar", "Connecter"],
        "Paired PCs" => ["PCs emparejados", "PC jumelés"],
        "Del" => ["Borrar", "Suppr."],
        "SEND LOG" => ["ENVIAR REGISTRO", "ENVOYER LE JOURNAL"],
        "Rename profile" => ["Renombrar perfil", "Renommer le profil"],
        "Profile deleted" => ["Perfil eliminado", "Profil supprimé"],
        "Name saved" => ["Nombre guardado", "Nom enregistré"],
        "Turbo A" => ["Turbo A", "Turbo A"],
        "Turbo B" => ["Turbo B", "Turbo B"],
        "Turbo X" => ["Turbo X", "Turbo X"],
        "Turbo Y" => ["Turbo Y", "Turbo Y"],
        "Turbo speed" => ["Velocidad Turbo", "Vitesse Turbo"],
        "Auto update in background" => ["Actualizar automáticamente en segundo plano", "Mise à jour auto en arrière-plan"],
        "When a new version is found, the app downloads it and opens the installer." => ["Cuando hay una versión nueva, la app la descarga y abre el instalador.", "Quand une nouvelle version est trouvée, l’app la télécharge et ouvre l’installateur."],
        "A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot." => ["Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta. Toca un nombre para renombrarlo o Borrar para quitar la ranura.", "Un emplacement enregistré avec un PC connecté retient ce PC et se charge à sa connexion. Touchez un nom pour le renommer, ou Suppr. pour retirer l’emplacement."],
        "PC" => ["PC", "PC"],
        "Diagnostics" => ["Diagnóstico", "Diagnostic"],
        "Share diagnostics" => ["Compartir diagnóstico", "Partager le diagnostic"],
        "Link time" => ["Tiempo de enlace", "Durée de liaison"],
        "Latency" => ["Latencia", "Latence"],
        "Reconnects" => ["Reconexiones", "Reconnexions"],
        "Mode" => ["Modo", "Mode"],
        "No PC connected" => ["Ningún PC conectado", "Aucun PC connecté"],
        "Snooze also lets the screen turn off, to save battery." => ["La suspensión también deja que la pantalla se apague, para ahorrar batería.", "La veille laisse aussi l’écran s’éteindre, pour économiser la batterie."],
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
        "Gamepad" => "游戏手柄",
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
        "Turbo A" => "连发 A",
        "Turbo B" => "连发 B",
        "Turbo X" => "连发 X",
        "Turbo Y" => "连发 Y",
        "Turbo speed" => "连发速度",
        "Auto update in background" => "后台自动更新",
        "When a new version is found, the app downloads it and opens the installer." => "发现新版本后，应用会自动下载并打开安装程序。",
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

pub fn theme_names(lang: usize) -> &'static [&'static str; crate::config::THEME_COUNT] {
    match lang {
        0 => &crate::config::THEME_NAMES_AR,
        2 => &crate::config::THEME_NAMES_ZH,
        3 => &THEME_NAMES_ES,
        4 => &THEME_NAMES_FR,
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
                "8 سمات، 8 إعدادات لعب جاهزة، 3 ملفات محفوظة، 5 لغات، وتحكم كامل في الحجم والإحساس.",
            ),
        ],
        2 => [
            ("欢迎", "这部手机现在是一个游戏手柄。"),
            ("游玩", "手柄铺满屏幕。圆形 MENU 按钮可打开此菜单。"),
            ("配对", "点击“配对电脑”，然后在 Windows、Android 或 Linux 的蓝牙中添加手柄。"),
            (
                "个性化",
                "8 款主题、8 种游戏预设、3 个已保存档案、5 种语言，以及完整的尺寸和手感控制。",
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
                "8 temas, 8 ajustes de juego, 3 perfiles guardados, 5 idiomas y control total del tamaño y del tacto.",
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
                "8 thèmes, 8 préréglages de jeu, 3 profils enregistrés, 5 langues et un contrôle total de la taille et de la sensation.",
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
                "8 themes, 8 game presets, 3 saved profiles, 5 languages, and full control of size and feel.",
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
        _ => format!("Profile {slot} saved"),
    }
}

pub fn toast_loaded(lang: usize, slot: usize) -> String {
    match lang {
        0 => format!("تم تحميل الملف {slot}"),
        2 => format!("已载入档案 {slot}"),
        3 => format!("Perfil {slot} cargado"),
        4 => format!("Profil {slot} chargé"),
        _ => format!("Profile {slot} loaded"),
    }
}

pub fn toast_empty(lang: usize) -> &'static str {
    match lang {
        0 => "لا يوجد ملف محفوظ",
        2 => "此档案为空",
        3 => "No hay ningún perfil guardado en esta ranura",
        4 => "Aucun profil enregistré dans cet emplacement",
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
