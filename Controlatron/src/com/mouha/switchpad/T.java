package com.mouha.switchpad;

import java.util.HashMap;

/** Full UI text table for the Rust-design panels, generated from the
 *  R-Controlatron i18n tables (5 languages, keyed by the English text). */
final class T {
    private T() { }
    private static final HashMap<String, String[]> ROWS = new HashMap<>();

    static String tr(int lang, String en, String ar) {
        if (lang == 0) return ar;
        if (lang == 1) return en;
        String[] row = ROWS.get(en);
        if (row == null) return en;
        int idx = lang - 2;
        if (idx < 0 || idx >= row.length) return en;
        String v = row[idx];
        return v == null ? en : v;
    }

    static String msSuffix(int lang) { return lang == 2 ? " \u6beb\u79d2" : " ms"; }
    static String minSuffix(int lang) {
        return lang == 0 ? " \u062f\u0642\u064a\u0642\u0629" : lang == 2 ? " \u5206\u949f" : " min";
    }
    static final String[] LANG_NAMES = {"\u0627\u0644\u0639\u0631\u0628\u064a\u0629", "English", "\u4e2d\u6587", "Espa\u00f1ol", "Fran\u00e7ais"};

    static String themeName(int lang, int i) { return THEMES[lang][i]; }
    static String buttonStyleName(int lang, int i) { return BUTTON_STYLES[lang][i]; }
    static String tutorialTitle(int lang, int step) { return TUT[lang][step * 2]; }
    static String tutorialBody(int lang, int step) { return TUT[lang][step * 2 + 1]; }
    static String tutorialSkip(int lang) { return tr(lang, "SKIP", "\u062a\u062e\u0637\u064a"); }
    static String tutorialNext(int lang, boolean last) {
        return last ? tr(lang, "START", "\u0627\u0628\u062f\u0623") : tr(lang, "NEXT", "\u0627\u0644\u062a\u0627\u0644\u064a");
    }
    static String toastSaved(int lang, int slot) { return String.format(TOAST_SAVED[lang], slot); }
    static String toastLoaded(int lang, int slot) { return String.format(TOAST_LOADED[lang], slot); }
    static String toastEmpty(int lang) { return TOAST_EMPTY[lang]; }

    private static final String[][] THEMES = {
        { "\u0645\u0646\u062a\u0635\u0641 \u0627\u0644\u0644\u064a\u0644", "\u0627\u0644\u0645\u062d\u064a\u0637", "\u0633\u0627\u0643\u0648\u0631\u0627", "\u0627\u0644\u063a\u0627\u0628\u0629", "\u0636\u0648\u0621 \u0627\u0644\u0646\u0647\u0627\u0631", "\u0627\u0644\u063a\u0631\u0648\u0628", "\u0627\u0644\u0639\u0646\u0628", "\u0627\u0644\u0643\u0631\u0628\u0648\u0646" },
        { "Midnight", "Ocean", "Sakura", "Forest", "Daylight", "Sunset", "Grape", "Carbon" },
        { "\u5348\u591c", "\u6d77\u6d0b", "\u6a31\u82b1", "\u68ee\u6797", "\u65e5\u5149", "\u65e5\u843d", "\u8461\u8404", "\u78b3\u9ed1" },
        { "Medianoche", "Oc\u00e9ano", "Sakura", "Bosque", "Luz de d\u00eda", "Atardecer", "Uva", "Carb\u00f3n" },
        { "Minuit", "Oc\u00e9an", "Sakura", "For\u00eat", "Clair", "Coucher", "Raisin", "Carbone" },
    };
    private static final String[][] BUTTON_STYLES = {
        { "\u0646\u064a\u0646\u062a\u0646\u062f\u0648", "\u0625\u0643\u0633 \u0628\u0648\u0643\u0633", "\u0628\u0644\u0627\u064a\u0633\u062a\u064a\u0634\u0646" },
        { "Nintendo", "Xbox", "PlayStation" },
        { "\u4efb\u5929\u5802", "Xbox", "PlayStation" },
        { "Nintendo", "Xbox", "PlayStation" },
        { "Nintendo", "Xbox", "PlayStation" },
    };
    private static final String[][] TUT = {
        { "\u0623\u0647\u0644\u0627\u064b", "\u0647\u0630\u0627 \u0627\u0644\u0647\u0627\u062a\u0641 \u0635\u0627\u0631 \u064a\u062f \u0644\u0639\u0628\u0629.", "\u0627\u0644\u0639\u0628", "\u0627\u0644\u064a\u062f \u062a\u0645\u0644\u0623 \u0627\u0644\u0634\u0627\u0634\u0629. \u0632\u0631 MENU \u0627\u0644\u062f\u0627\u0626\u0631\u064a \u064a\u0641\u062a\u062d \u0627\u0644\u0642\u0627\u0626\u0645\u0629.", "\u0627\u0644\u0627\u0642\u062a\u0631\u0627\u0646", "\u0627\u0644\u0645\u0633 \u00ab\u0627\u0631\u0628\u0637 \u062d\u0627\u0633\u0648\u0628\u0627\u064b\u00bb\u060c \u062b\u0645 \u0623\u0636\u0641 \u0627\u0644\u064a\u062f \u0641\u064a \u0628\u0644\u0648\u062a\u0648\u062b \u0648\u064a\u0646\u062f\u0648\u0632 \u0623\u0648 \u0623\u0646\u062f\u0631\u0648\u064a\u062f \u0623\u0648 \u0644\u064a\u0646\u0643\u0633.", "\u0627\u062c\u0639\u0644\u0647 \u0644\u0643", "8 \u0633\u0645\u0627\u062a\u060c 8 \u0625\u0639\u062f\u0627\u062f\u0627\u062a \u0644\u0639\u0628 \u062c\u0627\u0647\u0632\u0629\u060c 3 \u0645\u0644\u0641\u0627\u062a \u0645\u062d\u0641\u0648\u0638\u0629\u060c 5 \u0644\u063a\u0629\u060c \u0648\u062a\u062d\u0643\u0645 \u0643\u0627\u0645\u0644 \u0641\u064a \u0627\u0644\u062d\u062c\u0645 \u0648\u0627\u0644\u0625\u062d\u0633\u0627\u0633." },
        { "Welcome", "This phone is now a gamepad.", "Play", "The pad fills the screen. The round MENU button opens this drawer.", "Pair", "Tap PAIR A PC, then add the pad in Windows, Android or Linux Bluetooth.", "Make it yours", "8 themes, 8 game presets, 3 saved profiles, 5 languages, and full control of size and feel." },
        { "\u6b22\u8fce", "\u8fd9\u90e8\u624b\u673a\u73b0\u5728\u662f\u4e00\u4e2a\u6e38\u620f\u624b\u67c4\u3002", "\u6e38\u73a9", "\u624b\u67c4\u94fa\u6ee1\u5c4f\u5e55\u3002\u5706\u5f62 MENU \u6309\u94ae\u53ef\u6253\u5f00\u6b64\u83dc\u5355\u3002", "\u914d\u5bf9", "\u70b9\u51fb\u201c\u914d\u5bf9\u7535\u8111\u201d\uff0c\u7136\u540e\u5728 Windows\u3001Android \u6216 Linux \u7684\u84dd\u7259\u4e2d\u6dfb\u52a0\u624b\u67c4\u3002", "\u4e2a\u6027\u5316", "8 \u6b3e\u4e3b\u9898\u30018 \u79cd\u6e38\u620f\u9884\u8bbe\u30013 \u4e2a\u5df2\u4fdd\u5b58\u6863\u6848\u30015 \u79cd\u8bed\u8a00\uff0c\u4ee5\u53ca\u5b8c\u6574\u7684\u5c3a\u5bf8\u548c\u624b\u611f\u63a7\u5236\u3002" },
        { "Bienvenido", "Este tel\u00e9fono ya es un mando de juegos.", "Juega", "El mando llena la pantalla. El bot\u00f3n redondo MEN\u00da abre este panel.", "Empareja", "Toca EMPAREJAR UN PC y luego a\u00f1ade el mando en el Bluetooth de Windows, Android o Linux.", "Hazlo tuyo", "8 temas, 8 ajustes de juego, 3 perfiles guardados, 5 idiomas y control total del tama\u00f1o y del tacto." },
        { "Bienvenue", "Ce t\u00e9l\u00e9phone est maintenant une manette de jeu.", "Jouer", "La manette remplit l\u2019\u00e9cran. Le bouton rond MENU ouvre ce panneau.", "Associer", "Touchez ASSOCIER UN PC, puis ajoutez la manette dans le Bluetooth de Windows, Android ou Linux.", "\u00c0 votre go\u00fbt", "8 th\u00e8mes, 8 pr\u00e9r\u00e9glages de jeu, 3 profils enregistr\u00e9s, 5 langues et un contr\u00f4le total de la taille et de la sensation." },
    };
    private static final String[] TOAST_SAVED = { "\u062a\u0645 \u062d\u0641\u0638 \u0627\u0644\u0645\u0644\u0641 %d", "Profile %d saved", "\u5df2\u4fdd\u5b58\u6863\u6848 %d", "Perfil %d guardado", "Profil %d enregistr\u00e9" };
    private static final String[] TOAST_LOADED = { "\u062a\u0645 \u062a\u062d\u0645\u064a\u0644 \u0627\u0644\u0645\u0644\u0641 %d", "Profile %d loaded", "\u5df2\u8f7d\u5165\u6863\u6848 %d", "Perfil %d cargado", "Profil %d charg\u00e9" };
    private static final String[] TOAST_EMPTY = { "\u0644\u0627 \u064a\u0648\u062c\u062f \u0645\u0644\u0641 \u0645\u062d\u0641\u0648\u0638", "No saved profile in this slot", "\u6b64\u6863\u6848\u4e3a\u7a7a", "No hay ning\u00fan perfil guardado en esta ranura", "Aucun profil enregistr\u00e9 dans cet emplacement" };

    static {
        ROWS.put("3D buttons (experimental)", new String[] { "3D \u6309\u952e\uff08\u5b9e\u9a8c\u6027\uff09", "Botones 3D (experimental)", "Boutons 3D (exp\u00e9rimental)" });
        ROWS.put("A slot saved while a PC is connected remembers that PC and loads when it connects.", new String[] { null, "Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta.", "Un emplacement enregistr\u00e9 avec un PC connect\u00e9 retient ce PC et se charge \u00e0 sa connexion." });
        ROWS.put("A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot.", new String[] { "\u5728\u8fde\u63a5\u7535\u8111\u65f6\u4fdd\u5b58\u7684\u69fd\u4f4d\u4f1a\u8bb0\u4f4f\u8be5\u7535\u8111\uff0c\u5e76\u5728\u5b83\u8fde\u63a5\u65f6\u81ea\u52a8\u52a0\u8f7d\u3002\u70b9\u6309\u540d\u79f0\u53ef\u91cd\u547d\u540d\uff0c\u70b9\u6309\u201c\u5220\u9664\u201d\u53ef\u79fb\u9664\u69fd\u4f4d\u3002", "Una ranura guardada con un PC conectado recuerda ese PC y se carga cuando se conecta. Toca un nombre para renombrarlo o Borrar para quitar la ranura.", "Un emplacement enregistr\u00e9 avec un PC connect\u00e9 retient ce PC et se charge \u00e0 sa connexion. Touchez un nom pour le renommer, ou Suppr. pour retirer l\u2019emplacement." });
        ROWS.put("About", new String[] { "\u5173\u4e8e", "Acerca de", "\u00c0 propos" });
        ROWS.put("Accent colour", new String[] { "\u5f3a\u8c03\u8272", "Color de acento", "Couleur d\u2019accent" });
        ROWS.put("Accent colour changes buttons, sliders and highlights. The theme gradient stays the same.", new String[] { null, "El color de acento cambia los botones, los deslizadores y los resaltados. El degradado del tema no cambia.", "La couleur d\u2019accent change les boutons, les curseurs et les reflets. Le d\u00e9grad\u00e9 du th\u00e8me reste identique." });
        ROWS.put("All settings", new String[] { "\u5168\u90e8\u8bbe\u7f6e", "Todos los ajustes", "Tous les param\u00e8tres" });
        ROWS.put("Allow Bluetooth permission", new String[] { "\u5141\u8bb8\u84dd\u7259\u6743\u9650", "Permitir permiso de Bluetooth", "Autoriser l\u2019autorisation Bluetooth" });
        ROWS.put("Allow Nearby devices permission", new String[] { "\u8bf7\u5141\u8bb8\u201c\u9644\u8fd1\u8bbe\u5907\u201d\u6743\u9650", "Permite el permiso Dispositivos cercanos", "Autorisez l\u2019autorisation Appareils \u00e0 proximit\u00e9" });
        ROWS.put("Allow app installs", new String[] { "\u5141\u8bb8\u5b89\u88c5\u5e94\u7528", "Permitir instalar apps", "Autoriser l\u2019installation d\u2019apps" });
        ROWS.put("Allow display over other apps", new String[] { "\u5141\u8bb8\u663e\u793a\u5728\u5176\u4ed6\u5e94\u7528\u4e0a\u5c42", "Permitir mostrar sobre otras apps", "Autoriser l\u2019affichage par-dessus d\u2019autres apps" });
        ROWS.put("Android asks you to confirm the install. Controlatron reopens after the update.", new String[] { null, "Android pide confirmar la instalaci\u00f3n. Controlatron se vuelve a abrir tras la actualizaci\u00f3n.", "Android demande de confirmer l\u2019installation. Controlatron se rouvre apr\u00e8s la mise \u00e0 jour." });
        ROWS.put("App", new String[] { "\u5e94\u7528", "App", "Application" });
        ROWS.put("App language", new String[] { "\u5e94\u7528\u8bed\u8a00", "Idioma de la app", "Langue de l\u2019application" });
        ROWS.put("Auto", new String[] { "\u81ea\u52a8", "Autom\u00e1tico", "Automatique" });
        ROWS.put("Auto update in background", new String[] { "\u540e\u53f0\u81ea\u52a8\u66f4\u65b0", "Actualizar autom\u00e1ticamente en segundo plano", "Mise \u00e0 jour auto en arri\u00e8re-plan" });
        ROWS.put("Back", new String[] { "\u8fd4\u56de", "Atr\u00e1s", "Retour" });
        ROWS.put("Bluetooth HID link is active", new String[] { "\u84dd\u7259 HID \u8fde\u63a5\u5df2\u6fc0\u6d3b", "El enlace HID de Bluetooth est\u00e1 activo", "La liaison HID Bluetooth est active" });
        ROWS.put("Bluetooth error - retrying", new String[] { "\u84dd\u7259\u9519\u8bef - \u6b63\u5728\u91cd\u8bd5", "Error de Bluetooth: reintentando", "Erreur Bluetooth : nouvel essai" });
        ROWS.put("Bluetooth is off", new String[] { "\u84dd\u7259\u5df2\u5173\u95ed", "El Bluetooth est\u00e1 desactivado", "Le Bluetooth est d\u00e9sactiv\u00e9" });
        ROWS.put("Bluetooth off", new String[] { "\u84dd\u7259\u5df2\u5173\u95ed", "Bluetooth desactivado", "Bluetooth d\u00e9sactiv\u00e9" });
        ROWS.put("Bluetooth permissions are needed", new String[] { "\u9700\u8981\u84dd\u7259\u6743\u9650", "Se necesitan permisos de Bluetooth", "Les autorisations Bluetooth sont n\u00e9cessaires" });
        ROWS.put("Button size", new String[] { "\u6309\u952e\u5927\u5c0f", "Tama\u00f1o de botones", "Taille des boutons" });
        ROWS.put("Button style", new String[] { "\u6309\u952e\u6837\u5f0f", "Estilo de botones", "Style des boutons" });
        ROWS.put("Buttons", new String[] { "\u6309\u952e", "Botones", "Boutons" });
        ROWS.put("Casual", new String[] { "\u4f11\u95f2", "Casual", "D\u00e9contract\u00e9" });
        ROWS.put("Check for updates", new String[] { "\u68c0\u67e5\u66f4\u65b0", "Buscar actualizaciones", "Rechercher des mises \u00e0 jour" });
        ROWS.put("Checking for updates", new String[] { "\u6b63\u5728\u68c0\u67e5\u66f4\u65b0", "Buscando actualizaciones", "Recherche de mises \u00e0 jour" });
        ROWS.put("Connect", new String[] { "\u8fde\u63a5", "Conectar", "Connecter" });
        ROWS.put("Connected", new String[] { "\u5df2\u8fde\u63a5", "Conectado", "Connect\u00e9" });
        ROWS.put("Connected - gamepad ready", new String[] { "\u5df2\u8fde\u63a5 - \u624b\u67c4\u5c31\u7eea", "Conectado: mando listo", "Connect\u00e9 : manette pr\u00eate" });
        ROWS.put("Connection is automatic after pairing", new String[] { "\u914d\u5bf9\u540e\u4f1a\u81ea\u52a8\u8fde\u63a5", "La conexi\u00f3n es autom\u00e1tica tras emparejar", "La connexion est automatique apr\u00e8s l\u2019association" });
        ROWS.put("Could not check or download the update. Check the internet connection and tap again.", new String[] { null, "No se pudo buscar ni descargar la actualizaci\u00f3n. Revisa la conexi\u00f3n a internet y toca de nuevo.", "Impossible de rechercher ou t\u00e9l\u00e9charger la mise \u00e0 jour. V\u00e9rifiez la connexion Internet et touchez de nouveau." });
        ROWS.put("Custom colour", new String[] { "\u81ea\u5b9a\u4e49\u989c\u8272", "Color personalizado", "Couleur personnalis\u00e9e" });
        ROWS.put("Deadzone", new String[] { "\u6b7b\u533a", "Zona muerta", "Zone morte" });
        ROWS.put("Default", new String[] { "\u9ed8\u8ba4", "Predeterminado", "Par d\u00e9faut" });
        ROWS.put("Del", new String[] { "\u5220\u9664", "Borrar", "Suppr." });
        ROWS.put("Developer", new String[] { "\u5f00\u53d1\u8005", "Desarrollador", "D\u00e9veloppeur" });
        ROWS.put("Device profiles", new String[] { "\u8bbe\u5907\u914d\u7f6e", "Perfiles de dispositivos", "Profils d\u2019appareils" });
        ROWS.put("Diagnostics", new String[] { "\u8bca\u65ad", "Diagn\u00f3stico", "Diagnostic" });
        ROWS.put("Disconnected - reconnecting", new String[] { "\u5df2\u65ad\u5f00 - \u6b63\u5728\u91cd\u8fde", "Desconectado: reconectando", "D\u00e9connect\u00e9 : reconnexion" });
        ROWS.put("Done", new String[] { "\u5b8c\u6210", "Listo", "Termin\u00e9" });
        ROWS.put("Downloading update", new String[] { "\u6b63\u5728\u4e0b\u8f7d\u66f4\u65b0", "Descargando actualizaci\u00f3n", "T\u00e9l\u00e9chargement de la mise \u00e0 jour" });
        ROWS.put("Drag a button to move it. Select a button, then use - and + to change its size.", new String[] { null, "Arrastra un bot\u00f3n para moverlo. Selecciona un bot\u00f3n y usa - y + para cambiar su tama\u00f1o.", "Glissez un bouton pour le d\u00e9placer. S\u00e9lectionnez un bouton, puis utilisez - et + pour changer sa taille." });
        ROWS.put("Edit layout", new String[] { "\u7f16\u8f91\u5e03\u5c40", "Editar dise\u00f1o", "Modifier la disposition" });
        ROWS.put("Engine", new String[] { "\u5f15\u64ce", "Motor", "Moteur" });
        ROWS.put("Experimental - not finished yet. The 3D look is a preview; some shapes are still simple.", new String[] { "\u5b9e\u9a8c\u6027\u529f\u80fd\uff0c\u5c1a\u672a\u5b8c\u6210\u30023D \u5916\u89c2\u4ec5\u4e3a\u9884\u89c8\uff0c\u90e8\u5206\u6309\u952e\u4ecd\u4e3a\u7b80\u5355\u5f62\u72b6\u3002", "Experimental: a\u00fan no est\u00e1 terminado. El aspecto 3D es una vista previa; algunas formas siguen siendo simples.", "Exp\u00e9rimental : pas encore termin\u00e9. Le rendu 3D est un aper\u00e7u ; certaines formes restent simples." });
        ROWS.put("FPS", new String[] { "FPS", "FPS", "FPS" });
        ROWS.put("Feel", new String[] { "\u624b\u611f", "Tacto", "Sensation" });
        ROWS.put("Fighting", new String[] { "\u683c\u6597", "Lucha", "Combat" });
        ROWS.put("Fixed", new String[] { "\u56fa\u5b9a", "Fijo", "Fixe" });
        ROWS.put("GOT IT", new String[] { "\u77e5\u9053\u4e86", "ENTENDIDO", "COMPRIS" });
        ROWS.put("Game presets", new String[] { "\u6e38\u620f\u9884\u8bbe", "Ajustes de juego", "Pr\u00e9r\u00e9glages de jeu" });
        ROWS.put("Gamepad", new String[] { "\u6e38\u620f\u624b\u67c4", "Mando", "Manette" });
        ROWS.put("Haptic length", new String[] { "\u632f\u52a8\u65f6\u957f", "Duraci\u00f3n de vibraci\u00f3n", "Dur\u00e9e du retour" });
        ROWS.put("Haptic strength", new String[] { "\u632f\u52a8\u5f3a\u5ea6", "Intensidad de vibraci\u00f3n", "Intensit\u00e9 du retour" });
        ROWS.put("Haptics", new String[] { "\u632f\u52a8", "Vibraci\u00f3n", "Vibration" });
        ROWS.put("Installing update", new String[] { "\u6b63\u5728\u5b89\u88c5\u66f4\u65b0", "Instalando actualizaci\u00f3n", "Installation de la mise \u00e0 jour" });
        ROWS.put("Invert X", new String[] { "\u53cd\u8f6c X \u8f74", "Invertir X", "Inverser X" });
        ROWS.put("Invert Y", new String[] { "\u53cd\u8f6c Y \u8f74", "Invertir Y", "Inverser Y" });
        ROWS.put("Keep screen on", new String[] { "\u4fdd\u6301\u5c4f\u5e55\u5e38\u4eae", "Mantener la pantalla encendida", "Garder l\u2019\u00e9cran allum\u00e9" });
        ROWS.put("Knob travel", new String[] { "\u6447\u6746\u5e3d\u884c\u7a0b", "Recorrido del pomo", "Course du chapeau" });
        ROWS.put("Language", new String[] { "\u8bed\u8a00", "Idioma", "Langue" });
        ROWS.put("Latency", new String[] { "\u5ef6\u8fdf", "Latencia", "Latence" });
        ROWS.put("Linear", new String[] { "\u7ebf\u6027", "Lineal", "Lin\u00e9aire" });
        ROWS.put("Link", new String[] { "\u8fde\u63a5", "Enlace", "Liaison" });
        ROWS.put("Link time", new String[] { "\u8fde\u63a5\u65f6\u95f4", "Tiempo de enlace", "Dur\u00e9e de liaison" });
        ROWS.put("Load", new String[] { "\u8bfb\u53d6", "Cargar", "Charger" });
        ROWS.put("Look", new String[] { "\u5916\u89c2", "Aspecto", "Apparence" });
        ROWS.put("MENU", new String[] { "\u83dc\u5355", "MEN\u00da", "MENU" });
        ROWS.put("MOBA", new String[] { "MOBA", "MOBA", "MOBA" });
        ROWS.put("Menu button on the left", new String[] { "\u83dc\u5355\u952e\u653e\u5728\u5de6\u4fa7", "Bot\u00f3n Men\u00fa a la izquierda", "Bouton Menu \u00e0 gauche" });
        ROWS.put("Menu button size", new String[] { "\u83dc\u5355\u952e\u5927\u5c0f", "Tama\u00f1o del bot\u00f3n Men\u00fa", "Taille du bouton Menu" });
        ROWS.put("Mobile", new String[] { "\u79fb\u52a8", "M\u00f3vil", "Mobile" });
        ROWS.put("Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick.", new String[] { null, "M\u00f3vil coloca la base bajo tu pulgar. Fijo mantiene el anillo en su sitio, como un stick real.", "Mobile place la base sous votre pouce. Fixe garde l\u2019anneau en place, comme un vrai stick." });
        ROWS.put("Mode", new String[] { "\u6a21\u5f0f", "Modo", "Mode" });
        ROWS.put("NEXT", new String[] { "\u4e0b\u4e00\u6b65", "SIGUIENTE", "SUIVANT" });
        ROWS.put("Name saved", new String[] { "\u540d\u79f0\u5df2\u4fdd\u5b58", "Nombre guardado", "Nom enregistr\u00e9" });
        ROWS.put("Needed so Controlatron can reopen itself after the update.", new String[] { null, "Necesario para que Controlatron se vuelva a abrir tras la actualizaci\u00f3n.", "N\u00e9cessaire pour que Controlatron se rouvre apr\u00e8s la mise \u00e0 jour." });
        ROWS.put("No Bluetooth on this phone", new String[] { "\u6b64\u624b\u673a\u6ca1\u6709\u84dd\u7259", "Este tel\u00e9fono no tiene Bluetooth", "Ce t\u00e9l\u00e9phone n\u2019a pas de Bluetooth" });
        ROWS.put("No PC connected", new String[] { "\u672a\u8fde\u63a5\u7535\u8111", "Ning\u00fan PC conectado", "Aucun PC connect\u00e9" });
        ROWS.put("Not set", new String[] { "\u672a\u8bbe\u7f6e", "Sin definir", "Non d\u00e9fini" });
        ROWS.put("Open Bluetooth on the PC and pair", new String[] { "\u5728\u7535\u8111\u4e0a\u6253\u5f00\u84dd\u7259\u5e76\u914d\u5bf9", "Abre Bluetooth en el PC y empareja", "Ouvrez le Bluetooth sur le PC et associez" });
        ROWS.put("PAIR A PC", new String[] { "\u914d\u5bf9\u7535\u8111", "EMPAREJAR UN PC", "ASSOCIER UN PC" });
        ROWS.put("PC", new String[] { "\u7535\u8111", "PC", "PC" });
        ROWS.put("PC has no Bluetooth?", new String[] { "\u7535\u8111\u6ca1\u6709\u84dd\u7259\uff1f", "\u00bfEl PC no tiene Bluetooth?", "Le PC n\u2019a pas de Bluetooth ?" });
        ROWS.put("Pad", new String[] { "\u624b\u67c4", "Mando", "Manette" });
        ROWS.put("Pad design", new String[] { "\u6309\u952e\u5e03\u5c40", "Dise\u00f1o del mando", "Design de la manette" });
        ROWS.put("Pad scale", new String[] { "\u624b\u67c4\u7f29\u653e", "Escala del mando", "\u00c9chelle de la manette" });
        ROWS.put("Pad scale changes the whole deck. The other sliders resize one part each.", new String[] { null, "La escala del mando cambia todo el panel. Los dem\u00e1s deslizadores cambian una parte cada uno.", "L\u2019\u00e9chelle de la manette modifie tout le panneau. Les autres curseurs redimensionnent chacun une partie." });
        ROWS.put("Paired PCs", new String[] { "\u5df2\u914d\u5bf9\u7684\u7535\u8111", "PCs emparejados", "PC jumel\u00e9s" });
        ROWS.put("Performance", new String[] { "\u6027\u80fd", "Rendimiento", "R\u00e9activit\u00e9" });
        ROWS.put("Permission needed", new String[] { "\u9700\u8981\u6743\u9650", "Permiso necesario", "Autorisation requise" });
        ROWS.put("Platformer", new String[] { "\u5e73\u53f0", "Plataformas", "Plateforme" });
        ROWS.put("Precision", new String[] { "\u7cbe\u51c6", "Precisi\u00f3n", "Pr\u00e9cision" });
        ROWS.put("Presets change stick feel, deadzone, response curve, swaps and report rate. Theme, language and sizes stay the same.", new String[] { null, "Los ajustes cambian el tacto del stick, la zona muerta, la curva de respuesta, los intercambios y la frecuencia de env\u00edo. El tema, el idioma y los tama\u00f1os no cambian.", "Les pr\u00e9r\u00e9glages changent la sensation du stick, la zone morte, la courbe de r\u00e9ponse, les inversions et la fr\u00e9quence d\u2019envoi. Le th\u00e8me, la langue et les tailles restent identiques." });
        ROWS.put("Profile deleted", new String[] { "\u6863\u6848\u5df2\u5220\u9664", "Perfil eliminado", "Profil supprim\u00e9" });
        ROWS.put("Profiles", new String[] { "\u914d\u7f6e\u6863\u6848", "Perfiles", "Profils" });
        ROWS.put("Publisher", new String[] { "\u53d1\u884c\u5546", "Editorial", "\u00c9diteur" });
        ROWS.put("Racing", new String[] { "\u7ade\u901f", "Carreras", "Course" });
        ROWS.put("Ready", new String[] { "\u5c31\u7eea", "Listo", "Pr\u00eat" });
        ROWS.put("Ready - pair from the PC", new String[] { "\u5c31\u7eea - \u8bf7\u4ece\u7535\u8111\u914d\u5bf9", "Listo: empareja desde el PC", "Pr\u00eat : associez depuis le PC" });
        ROWS.put("Reconnecting", new String[] { "\u6b63\u5728\u91cd\u8fde", "Reconectando", "Reconnexion" });
        ROWS.put("Reconnects", new String[] { "\u91cd\u8fde\u6b21\u6570", "Reconexiones", "Reconnexions" });
        ROWS.put("Recovered from a crash", new String[] { "\u5df2\u4ece\u9519\u8bef\u4e2d\u6062\u590d", "Recuperado tras un cierre inesperado", "R\u00e9cup\u00e9r\u00e9 apr\u00e8s un plantage" });
        ROWS.put("Rename profile", new String[] { "\u91cd\u547d\u540d\u6863\u6848", "Renombrar perfil", "Renommer le profil" });
        ROWS.put("Report rate", new String[] { "\u62a5\u544a\u7387", "Frecuencia de env\u00edo", "Fr\u00e9quence d\u2019envoi" });
        ROWS.put("Reports sent", new String[] { "\u5df2\u53d1\u9001\u62a5\u544a", "Informes enviados", "Rapports envoy\u00e9s" });
        ROWS.put("Reset", new String[] { "\u91cd\u7f6e", "Restablecer", "R\u00e9initialiser" });
        ROWS.put("Reset all settings", new String[] { "\u91cd\u7f6e\u6240\u6709\u8bbe\u7f6e", "Restablecer todos los ajustes", "R\u00e9initialiser tous les param\u00e8tres" });
        ROWS.put("Reset counters", new String[] { "\u91cd\u7f6e\u8ba1\u6570", "Restablecer contadores", "R\u00e9initialiser les compteurs" });
        ROWS.put("Reset layout", new String[] { "\u91cd\u7f6e\u5e03\u5c40", "Restablecer dise\u00f1o", "R\u00e9initialiser la disposition" });
        ROWS.put("Response curve", new String[] { "\u54cd\u5e94\u66f2\u7ebf", "Curva de respuesta", "Courbe de r\u00e9ponse" });
        ROWS.put("Responsive", new String[] { "\u7075\u654f", "Reactivo", "R\u00e9actif" });
        ROWS.put("Restores the default theme, accent, button style and sizes.", new String[] { null, "Restaura el tema, el acento, el estilo de botones y los tama\u00f1os predeterminados.", "Restaure le th\u00e8me, l\u2019accent, le style des boutons et les tailles par d\u00e9faut." });
        ROWS.put("Retro", new String[] { "\u8857\u673a", "Retro", "R\u00e9tro" });
        ROWS.put("Rust build - pad design matches Java v8.1", new String[] { "Rust \u7248\u672c - \u6309\u952e\u5e03\u5c40\u4e0e Java v8.1 \u4e00\u81f4", "Versi\u00f3n Rust: el dise\u00f1o del mando coincide con Java v8.1", "Version Rust : le design de la manette correspond \u00e0 Java v8.1" });
        ROWS.put("SEND LOG", new String[] { "\u53d1\u9001\u65e5\u5fd7", "ENVIAR REGISTRO", "ENVOYER LE JOURNAL" });
        ROWS.put("SETTINGS", new String[] { "\u8bbe\u7f6e", "AJUSTES", "PARAM\u00c8TRES" });
        ROWS.put("SKIP", new String[] { "\u8df3\u8fc7", "OMITIR", "PASSER" });
        ROWS.put("START", new String[] { "\u5f00\u59cb", "EMPEZAR", "COMMENCER" });
        ROWS.put("Save", new String[] { "\u4fdd\u5b58", "Guardar", "Enregistrer" });
        ROWS.put("Send failures", new String[] { "\u53d1\u9001\u5931\u8d25", "Fallos de env\u00edo", "\u00c9checs d\u2019envoi" });
        ROWS.put("Settings", new String[] { "\u8bbe\u7f6e", "Ajustes", "Param\u00e8tres" });
        ROWS.put("Share diagnostics", new String[] { "\u5206\u4eab\u8bca\u65ad", "Compartir diagn\u00f3stico", "Partager le diagnostic" });
        ROWS.put("Show splash screen", new String[] { "\u663e\u793a\u542f\u52a8\u753b\u9762", "Mostrar pantalla de inicio", "Afficher l\u2019\u00e9cran de d\u00e9marrage" });
        ROWS.put("Show tutorial again", new String[] { "\u518d\u6b21\u663e\u793a\u6559\u7a0b", "Mostrar el tutorial de nuevo", "Afficher \u00e0 nouveau le tutoriel" });
        ROWS.put("Size", new String[] { "\u5c3a\u5bf8", "Tama\u00f1o", "Taille" });
        ROWS.put("Slot", new String[] { "\u6863\u6848", "Ranura", "Emplacement" });
        ROWS.put("Snooze - tap to wake", new String[] { "\u4f11\u7720\u4e2d - \u70b9\u51fb\u5524\u9192", "Reposo: toca para activar", "Veille : touchez pour r\u00e9veiller" });
        ROWS.put("Snooze after", new String[] { "\u4f11\u7720\u65f6\u95f4", "Suspender tras", "Veille apr\u00e8s" });
        ROWS.put("Snooze also lets the screen turn off, to save battery.", new String[] { "\u7761\u7720\u6a21\u5f0f\u4e5f\u4f1a\u8ba9\u5c4f\u5e55\u81ea\u52a8\u5173\u95ed\uff0c\u4ee5\u8282\u7701\u7535\u91cf\u3002", "La suspensi\u00f3n tambi\u00e9n deja que la pantalla se apague, para ahorrar bater\u00eda.", "La veille laisse aussi l\u2019\u00e9cran s\u2019\u00e9teindre, pour \u00e9conomiser la batterie." });
        ROWS.put("Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake.", new String[] { "\u4f11\u7720\u4f1a\u5728\u4e00\u6bb5\u65f6\u95f4\u672a\u89e6\u6478\u624b\u67c4\u540e\u505c\u6b62\u53d1\u9001\u8f93\u5165\u62a5\u544a\uff0c\u4ee5\u8282\u7701\u7535\u91cf\u3002\u70b9\u51fb\u5c4f\u5e55\u5373\u53ef\u5524\u9192\u3002", "La suspensi\u00f3n detiene los informes de entrada cuando no tocas el mando durante un tiempo, para ahorrar bater\u00eda. Toca la pantalla para activar.", "La veille arr\u00eate les rapports d\u2019entr\u00e9e quand vous ne touchez pas la manette pendant un moment, pour \u00e9conomiser la batterie. Touchez l\u2019\u00e9cran pour r\u00e9veiller." });
        ROWS.put("Snooze when idle", new String[] { "\u7a7a\u95f2\u65f6\u4f11\u7720", "Suspensi\u00f3n en reposo", "Veille si inactif" });
        ROWS.put("Starting", new String[] { "\u6b63\u5728\u542f\u52a8", "Iniciando", "D\u00e9marrage" });
        ROWS.put("Starting Bluetooth...", new String[] { "\u6b63\u5728\u542f\u52a8\u84dd\u7259...", "Iniciando Bluetooth\u2026", "D\u00e9marrage du Bluetooth\u2026" });
        ROWS.put("Startup", new String[] { "\u542f\u52a8", "Inicio", "D\u00e9marrage" });
        ROWS.put("Statistics", new String[] { "\u7edf\u8ba1", "Estad\u00edsticas", "Statistiques" });
        ROWS.put("Stick", new String[] { "\u6447\u6746", "Stick", "Stick" });
        ROWS.put("Stick mode", new String[] { "\u6447\u6746\u6a21\u5f0f", "Modo del stick", "Mode du stick" });
        ROWS.put("Stick size", new String[] { "\u6447\u6746\u5927\u5c0f", "Tama\u00f1o del stick", "Taille du stick" });
        ROWS.put("Stick style", new String[] { "\u6447\u6746\u6837\u5f0f", "Estilo del stick", "Style du stick" });
        ROWS.put("Stick travel", new String[] { "\u6447\u6746\u884c\u7a0b", "Recorrido del stick", "Course du stick" });
        ROWS.put("Stores theme, look, feel and sizes in a slot. Load brings them back.", new String[] { null, "Guarda el tema, el aspecto, el tacto y los tama\u00f1os en una ranura. Cargar los recupera.", "Enregistre le th\u00e8me, l\u2019apparence, la sensation et les tailles dans un emplacement. Charger les restaure." });
        ROWS.put("Style", new String[] { "\u6837\u5f0f", "Estilo", "Style" });
        ROWS.put("Swap A/B and X/Y", new String[] { "\u4ea4\u6362 A/B \u548c X/Y", "Intercambiar A/B y X/Y", "Inverser A/B et X/Y" });
        ROWS.put("Swap L/R and ZL/ZR", new String[] { "\u4ea4\u6362 L/R \u548c ZL/ZR", "Intercambiar L/R y ZL/ZR", "Inverser L/R et ZL/ZR" });
        ROWS.put("Swap left and right sticks", new String[] { "\u4ea4\u6362\u5de6\u53f3\u6447\u6746", "Intercambiar sticks izquierdo y derecho", "Inverser sticks gauche et droit" });
        ROWS.put("System", new String[] { "\u7cfb\u7edf", "Sistema", "Syst\u00e8me" });
        ROWS.put("TAP TO EXIT", new String[] { "\u70b9\u51fb\u9000\u51fa", "TOCA PARA SALIR", "TOUCHEZ POUR QUITTER" });
        ROWS.put("Tap to open", new String[] { "\u70b9\u6309\u6253\u5f00", "Toca para abrir", "Touchez pour ouvrir" });
        ROWS.put("Tap to remove old app", new String[] { "\u70b9\u6309\u79fb\u9664\u65e7\u5e94\u7528", "Toca para quitar la app vieja", "Touchez pour retirer l\u2019ancienne app" });
        ROWS.put("Tap to retry", new String[] { "\u70b9\u6309\u91cd\u8bd5", "Toca para reintentar", "Touchez pour r\u00e9essayer" });
        ROWS.put("Test vibration", new String[] { "\u6d4b\u8bd5\u632f\u52a8", "Probar vibraci\u00f3n", "Tester la vibration" });
        ROWS.put("The app downloads the APK that matches this build: universal, arm64 or armv7.", new String[] { null, "La app descarga el APK que coincide con esta versi\u00f3n: universal, arm64 o armv7.", "L\u2019application t\u00e9l\u00e9charge l\u2019APK adapt\u00e9 \u00e0 cette version : universel, arm64 ou armv7." });
        ROWS.put("The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer.", new String[] { null, "La \u00faltima ejecuci\u00f3n se cerr\u00f3 por un error. Se guard\u00f3 un archivo de registro en la carpeta de la app. Si vuelve a pasar, env\u00eda ese registro al desarrollador.", "La derni\u00e8re ex\u00e9cution s\u2019est arr\u00eat\u00e9e sur une erreur. Un fichier journal a \u00e9t\u00e9 enregistr\u00e9 dans le dossier de l\u2019app. Si cela se reproduit, envoyez ce journal au d\u00e9veloppeur." });
        ROWS.put("The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK.", new String[] { null, "La nueva actualizaci\u00f3n est\u00e1 en Descargas. Android no puede instalarla sobre la versi\u00f3n vieja porque cambi\u00f3 la clave de firma. Toca la fila, confirma la eliminaci\u00f3n y luego abre Descargas e instala el APK nuevo.", "La nouvelle mise \u00e0 jour est dans T\u00e9l\u00e9chargements. Android ne peut pas l\u2019installer sur l\u2019ancienne version car la cl\u00e9 de signature a chang\u00e9. Touchez la ligne, confirmez la suppression, puis ouvrez T\u00e9l\u00e9chargements et installez le nouvel APK." });
        ROWS.put("Theme", new String[] { "\u4e3b\u9898", "Tema", "Th\u00e8me" });
        ROWS.put("Touch haptics", new String[] { "\u89e6\u6478\u632f\u52a8", "Vibraci\u00f3n t\u00e1ctil", "Retour haptique" });
        ROWS.put("Turbo", new String[] { "\u6781\u901f", "Turbo", "Turbo" });
        ROWS.put("Turbo A", new String[] { "\u8fde\u53d1 A", "Turbo A", "Turbo A" });
        ROWS.put("Turbo B", new String[] { "\u8fde\u53d1 B", "Turbo B", "Turbo B" });
        ROWS.put("Turbo X", new String[] { "\u8fde\u53d1 X", "Turbo X", "Turbo X" });
        ROWS.put("Turbo Y", new String[] { "\u8fde\u53d1 Y", "Turbo Y", "Turbo Y" });
        ROWS.put("Turbo speed", new String[] { "\u8fde\u53d1\u901f\u5ea6", "Velocidad Turbo", "Vitesse Turbo" });
        ROWS.put("Up to date", new String[] { "\u5df2\u662f\u6700\u65b0", "Al d\u00eda", "\u00c0 jour" });
        ROWS.put("Update", new String[] { "\u66f4\u65b0", "Actualizaci\u00f3n", "Mise \u00e0 jour" });
        ROWS.put("Update available", new String[] { "\u6709\u53ef\u7528\u66f4\u65b0", "Actualizaci\u00f3n disponible", "Mise \u00e0 jour disponible" });
        ROWS.put("Update failed", new String[] { "\u66f4\u65b0\u5931\u8d25", "Error de actualizaci\u00f3n", "\u00c9chec de la mise \u00e0 jour" });
        ROWS.put("Update needs a fresh install", new String[] { "\u66f4\u65b0\u9700\u8981\u5168\u65b0\u5b89\u88c5", "La actualizaci\u00f3n necesita una instalaci\u00f3n nueva", "La mise \u00e0 jour demande une nouvelle installation" });
        ROWS.put("Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron.", new String[] { null, "Usa un adaptador Bluetooth USB. Windows ya incluye su controlador, as\u00ed que el PC no necesita software ni app. Conecta el adaptador, toca EMPAREJAR UN PC y en Windows abre Configuraci\u00f3n > Bluetooth y dispositivos > Agregar dispositivo y elige Controlatron.", "Utilisez une cl\u00e9 Bluetooth USB. Windows int\u00e8gre son pilote, le PC n\u2019a donc besoin d\u2019aucun logiciel ni d\u2019aucune app. Branchez la cl\u00e9, touchez ASSOCIER UN PC, puis dans Windows ouvrez Param\u00e8tres > Bluetooth et appareils > Ajouter un appareil et choisissez Controlatron." });
        ROWS.put("Version", new String[] { "\u7248\u672c", "Versi\u00f3n", "Version" });
        ROWS.put("When a new version is found, the app downloads it and opens the installer.", new String[] { "\u53d1\u73b0\u65b0\u7248\u672c\u540e\uff0c\u5e94\u7528\u4f1a\u81ea\u52a8\u4e0b\u8f7d\u5e76\u6253\u5f00\u5b89\u88c5\u7a0b\u5e8f\u3002", "Cuando hay una versi\u00f3n nueva, la app la descarga y abre el instalador.", "Quand une nouvelle version est trouv\u00e9e, l\u2019app la t\u00e9l\u00e9charge et ouvre l\u2019installateur." });
    }
}
