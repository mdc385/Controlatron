package com.mouha.switchpad;

import java.util.HashMap;

/**
 * Generated from R-Controlatron i18n tables (v9.16).
 * Rows: Chinese, Spanish, French, German, Portuguese, Russian, Turkish,
 * Italian, Dutch, keyed by the English UI string.
 */
final class LangTables {
    private LangTables() { }
    private static final HashMap<String, String[]> ROWS = new HashMap<>();

    /** Translation for lang 2..10, or null when the string is not translated. */
    static String tr(int lang, String en) {
        String[] row = ROWS.get(en);
        if (row == null) return null;
        int idx = lang - 2;
        if (idx < 0 || idx >= row.length) return null;
        return row[idx];
    }

    static {
        ROWS.put("Back", new String[] { "返回", "Atrás", "Retour", "Zurück", "Voltar", "Назад", "Geri", "Indietro", "Terug" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC", "PC KOPPELN", "EMPARELHAR UM PC", "ПОДКЛЮЧИТЬ ПК", "BİLGİSAYAR EŞLEŞTİR", "ASSOCIA UN PC", "PC KOPPELEN" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté", "Verbunden", "Conectado", "Подключено", "Bağlandı", "Connesso", "Verbonden" });
        ROWS.put("SETTINGS", new String[] { "设置", "AJUSTES", "PARAMÈTRES", "EINSTELLUNGEN", "CONFIGURAÇÕES", "НАСТРОЙКИ", "AYARLAR", "IMPOSTAZIONI", "INSTELLINGEN" });
        ROWS.put("Theme", new String[] { "主题", "Tema", "Thème", "Design", "Tema", "Тема", "Tema", "Tema", "Thema" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition", "Layout bearbeiten", "Editar layout", "Изменить расположение", "Düzeni düzenle", "Modifica disposizione", "Indeling bewerken" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils", "Profile", "Perfis", "Профили", "Profiller", "Profili", "Profielen" });
        ROWS.put("Theme", new String[] { "主题", "Tema", "Thème", "Design", "Tema", "Тема", "Tema", "Tema", "Thema" });
        ROWS.put("Settings", new String[] { "设置", "Ajustes", "Paramètres", "Einstellungen", "Configurações", "Настройки", "Ayarlar", "Impostazioni", "Instellingen" });
        ROWS.put("Pad", new String[] { "手柄", "Mando", "Manette", "Gamepad", "Controle", "Геймпад", "Kol", "Controller", "Controller" });
        ROWS.put("Look", new String[] { "外观", "Aspecto", "Apparence", "Aussehen", "Aparência", "Вид", "Görünüm", "Aspetto", "Uiterlijk" });
        ROWS.put("System", new String[] { "系统", "Sistema", "Système", "System", "Sistema", "Система", "Sistem", "Sistema", "Systeem" });
        ROWS.put("Performance", new String[] { "性能", "Rendimiento", "Réactivité", "Leistung", "Desempenho", "Отклик", "Performans", "Prestazioni", "Prestaties" });
        ROWS.put("Feel", new String[] { "手感", "Tacto", "Sensation", "Gefühl", "Toque", "Ощущения", "His", "Sensazione", "Gevoel" });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille", "Größe", "Tamanho", "Размер", "Boyut", "Dimensione", "Grootte" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils", "Profile", "Perfis", "Профили", "Profiller", "Profili", "Profielen" });
        ROWS.put("Reset", new String[] { "重置", "Restablecer", "Réinitialiser", "Zurücksetzen", "Redefinir", "Сброс", "Sıfırla", "Reimposta", "Resetten" });
        ROWS.put("Language", new String[] { "语言", "Idioma", "Langue", "Sprache", "Idioma", "Язык", "Dil", "Lingua", "Taal" });
        ROWS.put("About", new String[] { "关于", "Acerca de", "À propos", "Über", "Sobre", "О приложении", "Hakkında", "Informazioni", "Over" });
        ROWS.put("Stick mode", new String[] { "摇杆模式", "Modo del stick", "Mode du stick", "Stick-Modus", "Modo do analógico", "Режим стика", "Çubuk modu", "Modalità levetta", "Stickmodus" });
        ROWS.put("Mobile", new String[] { "移动", "Móvil", "Mobile", "Mobil", "Móvel", "Подвижный", "Hareketli", "Mobile", "Beweegbaar" });
        ROWS.put("Fixed", new String[] { "固定", "Fijo", "Fixe", "Fest", "Fixo", "Неподвижный", "Sabit", "Fisso", "Vast" });
        ROWS.put("Stick travel", new String[] { "摇杆行程", "Recorrido del stick", "Course du stick", "Stick-Weg", "Curso do analógico", "Ход стика", "Çubuk yolu", "Corsa levetta", "Stickuitslag" });
        ROWS.put("Deadzone", new String[] { "死区", "Zona muerta", "Zone morte", "Totzone", "Zona morta", "Мёртвая зона", "Ölü bölge", "Zona morta", "Dode zone" });
        ROWS.put("Stick size", new String[] { "摇杆大小", "Tamaño del stick", "Taille du stick", "Stickgröße", "Tamanho do analógico", "Размер стика", "Çubuk boyutu", "Dimensione levetta", "Stickgrootte" });
        ROWS.put("Button size", new String[] { "按键大小", "Tamaño de botones", "Taille des boutons", "Tastengröße", "Tamanho dos botões", "Размер кнопок", "Düğme boyutu", "Dimensione pulsanti", "Knopgrootte" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition", "Layout bearbeiten", "Editar layout", "Изменить расположение", "Düzeni düzenle", "Modifica disposizione", "Indeling bewerken" });
        ROWS.put("Reset layout", new String[] { "重置布局", "Restablecer diseño", "Réinitialiser la disposition", "Layout zurücksetzen", "Redefinir layout", "Сбросить расположение", "Düzeni sıfırla", "Reimposta disposizione", "Indeling resetten" });
        ROWS.put("Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick.", new String[] { null, "Móvil coloca la base bajo tu pulgar. Fijo mantiene el anillo en su sitio, como un stick real.", "Mobile place la base sous votre pouce. Fixe garde l’anneau en place, comme un vrai stick.", "Mobil legt die Basis unter deinen Daumen. Fest lässt den Ring an Ort und Stelle, wie ein echter Stick.", "Móvel coloca a base sob o seu polegar. Fixo mantém o anel no lugar, como um analógico de verdade.", "Подвижный ставит основание под большой палец. Неподвижный держит кольцо на месте, как настоящий стик.", "Hareketli, tabanı başparmağınızın altına koyar. Sabit, halkayı gerçek bir çubuk gibi yerinde tutar.", "Mobile mette la base sotto il pollice. Fisso tiene l’anello al suo posto, come una levetta vera.", "Beweegbaar zet de basis onder je duim. Vast houdt de ring op zijn plek, zoals een echte stick." });
        ROWS.put("Custom colour", new String[] { "自定义颜色", "Color personalizado", "Couleur personnalisée", "Eigene Farbe", "Cor personalizada", "Свой цвет", "Özel renk", "Colore personalizzato", "Eigen kleur" });
        ROWS.put("Button style", new String[] { "按键样式", "Estilo de botones", "Style des boutons", "Tastenstil", "Estilo dos botões", "Стиль кнопок", "Düğme stili", "Stile dei pulsanti", "Knopstijl" });
        ROWS.put("Style", new String[] { "样式", "Estilo", "Style", "Stil", "Estilo", "Стиль", "Stil", "Stile", "Stijl" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique", "Tasten-Vibration", "Vibração ao tocar", "Вибрация касания", "Dokunma titreşimi", "Vibrazione al tocco", "Trilling bij aanraking" });
        ROWS.put("Haptic strength", new String[] { "振动强度", "Intensidad de vibración", "Intensité du retour", "Vibrationsstärke", "Intensidade da vibração", "Сила вибрации", "Titreşim gücü", "Intensità vibrazione", "Trillingssterkte" });
        ROWS.put("Test vibration", new String[] { "测试振动", "Probar vibración", "Tester la vibration", "Vibration testen", "Testar vibração", "Проверить вибрацию", "Titreşimi dene", "Prova vibrazione", "Trilling testen" });
        ROWS.put("Keep screen on", new String[] { "保持屏幕常亮", "Mantener la pantalla encendida", "Garder l’écran allumé", "Bildschirm an lassen", "Manter a tela ligada", "Не гасить экран", "Ekranı açık tut", "Mantieni schermo acceso", "Scherm aan houden" });
        ROWS.put("SEND LOG", new String[] { "发送日志", "ENVIAR REGISTRO", "ENVOYER LE JOURNAL", "PROTOKOLL SENDEN", "ENVIAR REGISTRO", "ОТПРАВИТЬ ЖУРНАЛ", "GÜNLÜĞÜ GÖNDER", "INVIA LOG", "LOG VERSTUREN" });
        ROWS.put("Reset all settings", new String[] { "重置所有设置", "Restablecer todos los ajustes", "Réinitialiser tous les paramètres", "Alle Einstellungen zurücksetzen", "Redefinir todas as configurações", "Сбросить все настройки", "Tüm ayarları sıfırla", "Reimposta tutte le impostazioni", "Alle instellingen resetten" });
        ROWS.put("About", new String[] { "关于", "Acerca de", "À propos", "Über", "Sobre", "О приложении", "Hakkında", "Informazioni", "Over" });
        ROWS.put("Developer", new String[] { "开发者", "Desarrollador", "Développeur", "Entwickler", "Desenvolvedor", "Разработчик", "Geliştirici", "Sviluppatore", "Ontwikkelaar" });
        ROWS.put("Version", new String[] { "版本", "Versión", "Version", "Version", "Versão", "Версия", "Sürüm", "Versione", "Versie" });
        ROWS.put("Back", new String[] { "返回", "Atrás", "Retour", "Zurück", "Voltar", "Назад", "Geri", "Indietro", "Terug" });
        ROWS.put("Save", new String[] { "保存", "Guardar", "Enregistrer", "Speichern", "Salvar", "Сохранить", "Kaydet", "Salva", "Opslaan" });
        ROWS.put("SEND LOG", new String[] { "发送日志", "ENVIAR REGISTRO", "ENVOYER LE JOURNAL", "PROTOKOLL SENDEN", "ENVIAR REGISTRO", "ОТПРАВИТЬ ЖУРНАЛ", "GÜNLÜĞÜ GÖNDER", "INVIA LOG", "LOG VERSTUREN" });
        ROWS.put("Starting", new String[] { "正在启动", "Iniciando", "Démarrage", "Startet", "Iniciando", "Запуск", "Başlatılıyor", "Avvio", "Starten" });
        ROWS.put("Paired PCs", new String[] { "已配对的电脑", "PCs emparejados", "PC jumelés", "Gekoppelte PCs", "PCs emparelhados", "Сопряжённые ПК", "Eşleşmiş bilgisayarlar", "PC associati", "Gekoppelde pc’s" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté", "Verbunden", "Conectado", "Подключено", "Bağlandı", "Connesso", "Verbonden" });
        ROWS.put("Connect", new String[] { "连接", "Conectar", "Connecter", "Verbinden", "Conectar", "Подключить", "Bağlan", "Connetti", "Verbinden" });
        ROWS.put("Stick travel", new String[] { "摇杆行程", "Recorrido del stick", "Course du stick", "Stick-Weg", "Curso do analógico", "Ход стика", "Çubuk yolu", "Corsa levetta", "Stickuitslag" });
        ROWS.put("3D buttons (experimental)", new String[] { "3D 按键（实验性）", "Botones 3D (experimental)", "Boutons 3D (expérimental)", "3D-Tasten (experimentell)", "Botões 3D (experimental)", "Объёмные кнопки (эксперимент)", "3D düğmeler (deneysel)", "Pulsanti 3D (sperimentale)", "3D-knoppen (experimenteel)" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique", "Tasten-Vibration", "Vibração ao tocar", "Вибрация касания", "Dokunma titreşimi", "Vibrazione al tocco", "Trilling bij aanraking" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique", "Tasten-Vibration", "Vibração ao tocar", "Вибрация касания", "Dokunma titreşimi", "Vibrazione al tocco", "Trilling bij aanraking" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC", "PC KOPPELN", "EMPARELHAR UM PC", "ПОДКЛЮЧИТЬ ПК", "BİLGİSAYAR EŞLEŞTİR", "ASSOCIA UN PC", "PC KOPPELEN" });
        ROWS.put("NEXT", new String[] { "下一步", "SIGUIENTE", "SUIVANT", "WEITER", "PRÓXIMO", "ДАЛЕЕ", "İLERİ", "AVANTI", "VOLGENDE" });
        ROWS.put("SKIP", new String[] { "跳过", "OMITIR", "PASSER", "ÜBERSPRINGEN", "PULAR", "ПРОПУСТИТЬ", "ATLA", "SALTA", "OVERSLAAN" });
        ROWS.put("START", new String[] { "开始", "EMPEZAR", "COMMENCER", "START", "COMEÇAR", "НАЧАТЬ", "BAŞLA", "INIZIA", "STARTEN" });
        ROWS.put("MENU", new String[] { "菜单", "MENÚ", "MENU", "MENÜ", "MENU", "МЕНЮ", "MENÜ", "MENU", "MENU" });
        ROWS.put("Rename profile", new String[] { "重命名档案", "Renombrar perfil", "Renommer le profil", "Profil umbenennen", "Renomear perfil", "Переименовать профиль", "Profili yeniden adlandır", "Rinomina profilo", "Profiel hernoemen" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté", "Verbunden", "Conectado", "Подключено", "Bağlandı", "Connesso", "Verbonden" });
        ROWS.put("Deadzone", new String[] { "死区", "Zona muerta", "Zone morte", "Totzone", "Zona morta", "Мёртвая зона", "Ölü bölge", "Zona morta", "Dode zone" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils", "Profile", "Perfis", "Профили", "Profiller", "Profili", "Profielen" });
        ROWS.put("Default", new String[] { "默认", "Predeterminado", "Par défaut", "Standard", "Padrão", "По умолчанию", "Varsayılan", "Predefinito", "Standaard" });
        ROWS.put("GOT IT", new String[] { "知道了", "ENTENDIDO", "COMPRIS", "VERSTANDEN", "ENTENDI", "ПОНЯТНО", "ANLADIM", "CAPITO", "BEGREPEN" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC", "PC KOPPELN", "EMPARELHAR UM PC", "ПОДКЛЮЧИТЬ ПК", "BİLGİSAYAR EŞLEŞTİR", "ASSOCIA UN PC", "PC KOPPELEN" });
        ROWS.put("Swap A/B and X/Y", new String[] { "交换 A/B 和 X/Y", "Intercambiar A/B y X/Y", "Inverser A/B et X/Y", "A/B und X/Y tauschen", "Trocar A/B e X/Y", "Поменять A/B и X/Y", "A/B ve X/Y yer değiştir", "Scambia A/B e X/Y", "A/B en X/Y wisselen" });
        ROWS.put("Swap left and right sticks", new String[] { "交换左右摇杆", "Intercambiar sticks izquierdo y derecho", "Inverser sticks gauche et droit", "Linken und rechten Stick tauschen", "Trocar analógicos esquerdo e direito", "Поменять левый и правый стики", "Sol ve sağ çubuğu yer değiştir", "Scambia levetta sinistra e destra", "Linker- en rechterstick wisselen" });
        ROWS.put("Swap L/R and ZL/ZR", new String[] { "交换 L/R 和 ZL/ZR", "Intercambiar L/R y ZL/ZR", "Inverser L/R et ZL/ZR", "L/R und ZL/ZR tauschen", "Trocar L/R e ZL/ZR", "Поменять L/R и ZL/ZR", "L/R ve ZL/ZR yer değiştir", "Scambia L/R e ZL/ZR", "L/R en ZL/ZR wisselen" });
        ROWS.put("Menu button on the left", new String[] { "菜单键放在左侧", "Botón Menú a la izquierda", "Bouton Menu à gauche", "Menütaste links", "Botão Menu à esquerda", "Кнопка Меню слева", "Menü düğmesi solda", "Pulsante Menu a sinistra", "Menuknop links" });
        ROWS.put("Turbo A", new String[] { "连发 A", "Turbo A", "Turbo A", "Turbo A", "Turbo A", "Турбо A", "Turbo A", "Turbo A", "Turbo A" });
        ROWS.put("Turbo B", new String[] { "连发 B", "Turbo B", "Turbo B", "Turbo B", "Turbo B", "Турбо B", "Turbo B", "Turbo B", "Turbo B" });
        ROWS.put("Turbo X", new String[] { "连发 X", "Turbo X", "Turbo X", "Turbo X", "Turbo X", "Турбо X", "Turbo X", "Turbo X", "Turbo X" });
        ROWS.put("Turbo Y", new String[] { "连发 Y", "Turbo Y", "Turbo Y", "Turbo Y", "Turbo Y", "Турбо Y", "Turbo Y", "Turbo Y", "Turbo Y" });
        ROWS.put("Turbo speed", new String[] { "连发速度", "Velocidad Turbo", "Vitesse Turbo", "Turbo-Geschwindigkeit", "Velocidade Turbo", "Скорость турбо", "Turbo hızı", "Velocità turbo", "Turbosnelheid" });
        ROWS.put("Haptic strength", new String[] { "振动强度", "Intensidad de vibración", "Intensité du retour", "Vibrationsstärke", "Intensidade da vibração", "Сила вибрации", "Titreşim gücü", "Intensità vibrazione", "Trillingssterkte" });
        ROWS.put("Haptic length", new String[] { "振动时长", "Duración de vibración", "Durée du retour", "Vibrationsdauer", "Duração da vibração", "Длительность вибрации", "Titreşim süresi", "Durata vibrazione", "Trillingsduur" });
        ROWS.put("Snooze when idle", new String[] { "空闲时休眠", "Suspensión en reposo", "Veille si inactif", "Ruhe bei Inaktivität", "Suspensão em repouso", "Сон при бездействии", "Boştayken uyku", "Sospensione in inattività", "Slaapstand bij inactiviteit" });
        ROWS.put("Snooze after", new String[] { "休眠时间", "Suspender tras", "Veille après", "Ruhe nach", "Suspender após", "Сон через", "Uyku süresi", "Sospendi dopo", "Slaapstand na" });
        ROWS.put("Snooze - tap to wake", new String[] { "休眠中 - 点击唤醒", "Reposo: toca para activar", "Veille : touchez pour réveiller", "Ruhe – zum Aufwachen tippen", "Repouso — toque para acordar", "Сон — нажмите, чтобы проснуться", "Uyku — uyandırmak için dokun", "Sospensione - tocca per svegliare", "Slaapstand - tik om te wekken" });
        ROWS.put("Update", new String[] { "更新", "Actualización", "Mise à jour", "Update", "Atualização", "Обновление", "Güncelleme", "Aggiornamento", "Update" });
        ROWS.put("Check for updates", new String[] { "检查更新", "Buscar actualizaciones", "Rechercher des mises à jour", "Nach Updates suchen", "Verificar atualizações", "Проверить обновления", "Güncellemeleri denetle", "Controlla aggiornamenti", "Controleren op updates" });
        ROWS.put("Checking for updates", new String[] { "正在检查更新", "Buscando actualizaciones", "Recherche de mises à jour", "Suche nach Updates", "Verificando atualizações", "Проверка обновлений", "Güncellemeler denetleniyor", "Controllo aggiornamenti in corso", "Controleren op updates" });
        ROWS.put("Update available", new String[] { "有可用更新", "Actualización disponible", "Mise à jour disponible", "Update verfügbar", "Atualização disponível", "Доступно обновление", "Güncelleme var", "Aggiornamento disponibile", "Update beschikbaar" });
        ROWS.put("Downloading update", new String[] { "正在下载更新", "Descargando actualización", "Téléchargement de la mise à jour", "Update wird geladen", "Baixando atualização", "Загрузка обновления", "Güncelleme indiriliyor", "Download aggiornamento", "Update downloaden" });
        ROWS.put("Installing update", new String[] { "正在安装更新", "Instalando actualización", "Installation de la mise à jour", "Update wird installiert", "Instalando atualização", "Установка обновления", "Güncelleme kuruluyor", "Installazione aggiornamento", "Update installeren" });
        ROWS.put("Could not check or download the update. Check the internet connection and tap again.", new String[] { null, "No se pudo buscar ni descargar la actualización. Revisa la conexión a internet y toca de nuevo.", "Impossible de rechercher ou télécharger la mise à jour. Vérifiez la connexion Internet et touchez de nouveau.", "Update konnte nicht gesucht oder geladen werden. Internetverbindung prüfen und erneut tippen.", "Não foi possível verificar nem baixar a atualização. Verifique a conexão à internet e toque de novo.", "Не удалось проверить или загрузить обновление. Проверьте подключение к интернету и нажмите снова.", "Güncelleme denetlenemedi veya indirilemedi. İnternet bağlantınızı kontrol edip yeniden dokunun.", "Impossibile controllare o scaricare l’aggiornamento. Controlla la connessione internet e tocca di nuovo.", "Kan de update niet controleren of downloaden. Controleer de internetverbinding en tik opnieuw." });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille", "Größe", "Tamanho", "Размер", "Boyut", "Dimensione", "Grootte" });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille", "Größe", "Tamanho", "Размер", "Boyut", "Dimensione", "Grootte" });
        ROWS.put("Reset", new String[] { "重置", "Restablecer", "Réinitialiser", "Zurücksetzen", "Redefinir", "Сброс", "Sıfırla", "Reimposta", "Resetten" });
        ROWS.put("Done", new String[] { "完成", "Listo", "Terminé", "Fertig", "Pronto", "Готово", "Tamam", "Fatto", "Klaar" });
        ROWS.put("Invert X", new String[] { "反转 X 轴", "Invertir X", "Inverser X", "X umkehren", "Inverter X", "Инвертировать X", "X’i ters çevir", "Inverti X", "X omkeren" });
        ROWS.put("Invert Y", new String[] { "反转 Y 轴", "Invertir Y", "Inverser Y", "Y umkehren", "Inverter Y", "Инвертировать Y", "Y’yi ters çevir", "Inverti Y", "Y omkeren" });
        ROWS.put("Response curve", new String[] { "响应曲线", "Curva de respuesta", "Courbe de réponse", "Antwortkurve", "Curva de resposta", "Кривая отклика", "Tepki eğrisi", "Curva di risposta", "Responscurve" });
        ROWS.put("Linear", new String[] { "线性", "Lineal", "Linéaire", "Linear", "Linear", "Линейная", "Doğrusal", "Lineare", "Lineair" });
        ROWS.put("Precision", new String[] { "精准", "Precisión", "Précision", "Präzise", "Precisão", "Точная", "Hassas", "Precisione", "Precisie" });
        ROWS.put("Responsive", new String[] { "灵敏", "Reactivo", "Réactif", "Reagierend", "Responsivo", "Быстрая", "Duyarlı", "Reattiva", "Snel" });
        ROWS.put("Turbo", new String[] { "极速", "Turbo", "Turbo", "Turbo", "Turbo", "Turbo", "Turbo", "Turbo", "Turbo" });
        ROWS.put("Pad scale", new String[] { "手柄缩放", "Escala del mando", "Échelle de la manette", "Pad-Skalierung", "Escala do controle", "Масштаб геймпада", "Kol ölçeği", "Scala del controller", "Controllergrootte" });
        ROWS.put("Menu button size", new String[] { "菜单键大小", "Tamaño del botón Menú", "Taille du bouton Menu", "Menütastengröße", "Tamanho do botão Menu", "Размер кнопки Меню", "Menü düğmesi boyutu", "Dimensione pulsante Menu", "Menuknopgrootte" });
        ROWS.put("Accent colour", new String[] { "强调色", "Color de acento", "Couleur d’accent", "Akzentfarbe", "Cor de destaque", "Акцентный цвет", "Vurgu rengi", "Colore accento", "Accentkleur" });
        ROWS.put("Stick style", new String[] { "摇杆样式", "Estilo del stick", "Style du stick", "Stick-Stil", "Estilo do analógico", "Стиль стика", "Çubuk stili", "Stile levetta", "Stickstijl" });
        ROWS.put("Stick style", new String[] { "摇杆样式", "Estilo del stick", "Style du stick", "Stick-Stil", "Estilo do analógico", "Стиль стика", "Çubuk stili", "Stile levetta", "Stickstijl" });
        ROWS.put("App", new String[] { "应用", "App", "Application", "App", "App", "Приложение", "Uygulama", "App", "App" });
        ROWS.put("All settings", new String[] { "全部设置", "Todos los ajustes", "Tous les paramètres", "Alle Einstellungen", "Todas as configurações", "Все настройки", "Tüm ayarlar", "Tutte le impostazioni", "Alle instellingen" });
        ROWS.put("Stick", new String[] { "摇杆", "Stick", "Stick", "Stick", "Analógico", "Стик", "Çubuk", "Levetta", "Stick" });
        ROWS.put("Haptics", new String[] { "振动", "Vibración", "Vibration", "Vibration", "Vibração", "Вибрация", "Titreşim", "Vibrazione", "Trilling" });
        ROWS.put("Game presets", new String[] { "游戏预设", "Ajustes de juego", "Préréglages de jeu", "Spiel-Presets", "Predefinições de jogo", "Игровые профили", "Oyun ön ayarları", "Preimpostazioni di gioco", "Spelvoorinstellingen" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition", "Layout bearbeiten", "Editar layout", "Изменить расположение", "Düzeni düzenle", "Modifica disposizione", "Indeling bewerken" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils", "Profile", "Perfis", "Профили", "Profiller", "Profili", "Profielen" });
        ROWS.put("Diagnostics", new String[] { "诊断", "Diagnóstico", "Diagnostic", "Diagnose", "Diagnóstico", "Диагностика", "Tanılama", "Diagnostica", "Diagnose" });
        ROWS.put("Link time", new String[] { "连接时间", "Tiempo de enlace", "Durée de liaison", "Verbindungszeit", "Tempo de conexão", "Время связи", "Bağlantı süresi", "Tempo di collegamento", "Verbindingstijd" });
        ROWS.put("Latency", new String[] { "延迟", "Latencia", "Latence", "Latenz", "Latência", "Задержка", "Gecikme", "Latenza", "Latentie" });
        ROWS.put("Mode", new String[] { "模式", "Modo", "Mode", "Modus", "Modo", "Режим", "Mod", "Modalità", "Modus" });
        ROWS.put("Gamepad", new String[] { "游戏手柄", "Mando", "Manette", "Gamepad", "Controle", "Геймпад", "Oyun kolu", "Controller", "Controller" });
        ROWS.put("Report rate", new String[] { "报告率", "Frecuencia de envío", "Fréquence d’envoi", "Melderate", "Taxa de envio", "Частота отчётов", "Rapor hızı", "Frequenza di invio", "Rapportfrequentie" });
        ROWS.put("Reports sent", new String[] { "已发送报告", "Informes enviados", "Rapports envoyés", "Gesendete Meldungen", "Relatórios enviados", "Отправлено отчётов", "Gönderilen raporlar", "Rapporti inviati", "Verzonden rapporten" });
        ROWS.put("Send failures", new String[] { "发送失败", "Fallos de envío", "Échecs d’envoi", "Sendefehler", "Falhas de envio", "Ошибки отправки", "Gönderim hataları", "Invii falliti", "Mislukte verzendingen" });
        ROWS.put("Reconnects", new String[] { "重连次数", "Reconexiones", "Reconnexions", "Neuverbindungen", "Reconexões", "Переподключения", "Yeniden bağlanmalar", "Riconnessioni", "Opnieuw verbonden" });
        ROWS.put("Share diagnostics", new String[] { "分享诊断", "Compartir diagnóstico", "Partager le diagnostic", "Diagnose teilen", "Compartilhar diagnóstico", "Отправить диагностику", "Tanılamayı paylaş", "Condividi diagnostica", "Diagnose delen" });
        ROWS.put("Share diagnostics", new String[] { "分享诊断", "Compartir diagnóstico", "Partager le diagnostic", "Diagnose teilen", "Compartilhar diagnóstico", "Отправить диагностику", "Tanılamayı paylaş", "Condividi diagnostica", "Diagnose delen" });
        ROWS.put("Reset counters", new String[] { "重置计数", "Restablecer contadores", "Réinitialiser les compteurs", "Zähler zurücksetzen", "Redefinir contadores", "Сбросить счётчики", "Sayaçları sıfırla", "Azzera contatori", "Tellers resetten" });
    }
}
