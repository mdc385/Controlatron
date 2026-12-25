package com.mouha.switchpad;

import java.util.HashMap;

/**
 * Generated from R-Controlatron i18n tables (v9.16).
 * Rows: Chinese, Spanish, French, keyed by the English UI string.
 */
final class LangTables {
    private LangTables() { }
    private static final HashMap<String, String[]> ROWS = new HashMap<>();

    /** Translation for lang 2..4, or null when the string is not translated. */
    static String tr(int lang, String en) {
        String[] row = ROWS.get(en);
        if (row == null) return null;
        int idx = lang - 2;
        if (idx < 0 || idx >= row.length) return null;
        return row[idx];
    }

    static {
        ROWS.put("Back", new String[] { "返回", "Atrás", "Retour" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté" });
        ROWS.put("SETTINGS", new String[] { "设置", "AJUSTES", "PARAMÈTRES" });
        ROWS.put("Theme", new String[] { "主题", "Tema", "Thème" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils" });
        ROWS.put("Theme", new String[] { "主题", "Tema", "Thème" });
        ROWS.put("Settings", new String[] { "设置", "Ajustes", "Paramètres" });
        ROWS.put("Pad", new String[] { "手柄", "Mando", "Manette" });
        ROWS.put("Look", new String[] { "外观", "Aspecto", "Apparence" });
        ROWS.put("System", new String[] { "系统", "Sistema", "Système" });
        ROWS.put("Performance", new String[] { "性能", "Rendimiento", "Réactivité" });
        ROWS.put("Feel", new String[] { "手感", "Tacto", "Sensation" });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils" });
        ROWS.put("Reset", new String[] { "重置", "Restablecer", "Réinitialiser" });
        ROWS.put("Language", new String[] { "语言", "Idioma", "Langue" });
        ROWS.put("About", new String[] { "关于", "Acerca de", "À propos" });
        ROWS.put("Stick mode", new String[] { "摇杆模式", "Modo del stick", "Mode du stick" });
        ROWS.put("Mobile", new String[] { "移动", "Móvil", "Mobile" });
        ROWS.put("Fixed", new String[] { "固定", "Fijo", "Fixe" });
        ROWS.put("Stick travel", new String[] { "摇杆行程", "Recorrido del stick", "Course du stick" });
        ROWS.put("Deadzone", new String[] { "死区", "Zona muerta", "Zone morte" });
        ROWS.put("Stick size", new String[] { "摇杆大小", "Tamaño del stick", "Taille du stick" });
        ROWS.put("Button size", new String[] { "按键大小", "Tamaño de botones", "Taille des boutons" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition" });
        ROWS.put("Reset layout", new String[] { "重置布局", "Restablecer diseño", "Réinitialiser la disposition" });
        ROWS.put("Mobile puts the base under your thumb. Fixed keeps the ring in place, like a real stick.", new String[] { null, "Móvil coloca la base bajo tu pulgar. Fijo mantiene el anillo en su sitio, como un stick real.", "Mobile place la base sous votre pouce. Fixe garde l’anneau en place, comme un vrai stick." });
        ROWS.put("Custom colour", new String[] { "自定义颜色", "Color personalizado", "Couleur personnalisée" });
        ROWS.put("Button style", new String[] { "按键样式", "Estilo de botones", "Style des boutons" });
        ROWS.put("Style", new String[] { "样式", "Estilo", "Style" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique" });
        ROWS.put("Haptic strength", new String[] { "振动强度", "Intensidad de vibración", "Intensité du retour" });
        ROWS.put("Test vibration", new String[] { "测试振动", "Probar vibración", "Tester la vibration" });
        ROWS.put("Keep screen on", new String[] { "保持屏幕常亮", "Mantener la pantalla encendida", "Garder l’écran allumé" });
        ROWS.put("SEND LOG", new String[] { "发送日志", "ENVIAR REGISTRO", "ENVOYER LE JOURNAL" });
        ROWS.put("Reset all settings", new String[] { "重置所有设置", "Restablecer todos los ajustes", "Réinitialiser tous les paramètres" });
        ROWS.put("About", new String[] { "关于", "Acerca de", "À propos" });
        ROWS.put("Developer", new String[] { "开发者", "Desarrollador", "Développeur" });
        ROWS.put("Version", new String[] { "版本", "Versión", "Version" });
        ROWS.put("Back", new String[] { "返回", "Atrás", "Retour" });
        ROWS.put("Save", new String[] { "保存", "Guardar", "Enregistrer" });
        ROWS.put("SEND LOG", new String[] { "发送日志", "ENVIAR REGISTRO", "ENVOYER LE JOURNAL" });
        ROWS.put("Starting", new String[] { "正在启动", "Iniciando", "Démarrage" });
        ROWS.put("Paired PCs", new String[] { "已配对的电脑", "PCs emparejados", "PC jumelés" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté" });
        ROWS.put("Connect", new String[] { "连接", "Conectar", "Connecter" });
        ROWS.put("Stick travel", new String[] { "摇杆行程", "Recorrido del stick", "Course du stick" });
        ROWS.put("3D buttons (experimental)", new String[] { "3D 按键（实验性）", "Botones 3D (experimental)", "Boutons 3D (expérimental)" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique" });
        ROWS.put("Touch haptics", new String[] { "触摸振动", "Vibración táctil", "Retour haptique" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC" });
        ROWS.put("NEXT", new String[] { "下一步", "SIGUIENTE", "SUIVANT" });
        ROWS.put("SKIP", new String[] { "跳过", "OMITIR", "PASSER" });
        ROWS.put("START", new String[] { "开始", "EMPEZAR", "COMMENCER" });
        ROWS.put("MENU", new String[] { "菜单", "MENÚ", "MENU" });
        ROWS.put("Rename profile", new String[] { "重命名档案", "Renombrar perfil", "Renommer le profil" });
        ROWS.put("Connected", new String[] { "已连接", "Conectado", "Connecté" });
        ROWS.put("Deadzone", new String[] { "死区", "Zona muerta", "Zone morte" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils" });
        ROWS.put("Default", new String[] { "默认", "Predeterminado", "Par défaut" });
        ROWS.put("GOT IT", new String[] { "知道了", "ENTENDIDO", "COMPRIS" });
        ROWS.put("PAIR A PC", new String[] { "配对电脑", "EMPAREJAR UN PC", "ASSOCIER UN PC" });
        ROWS.put("Swap A/B and X/Y", new String[] { "交换 A/B 和 X/Y", "Intercambiar A/B y X/Y", "Inverser A/B et X/Y" });
        ROWS.put("Swap left and right sticks", new String[] { "交换左右摇杆", "Intercambiar sticks izquierdo y derecho", "Inverser sticks gauche et droit" });
        ROWS.put("Swap L/R and ZL/ZR", new String[] { "交换 L/R 和 ZL/ZR", "Intercambiar L/R y ZL/ZR", "Inverser L/R et ZL/ZR" });
        ROWS.put("Menu button on the left", new String[] { "菜单键放在左侧", "Botón Menú a la izquierda", "Bouton Menu à gauche" });
        ROWS.put("Turbo A", new String[] { "连发 A", "Turbo A", "Turbo A" });
        ROWS.put("Turbo B", new String[] { "连发 B", "Turbo B", "Turbo B" });
        ROWS.put("Turbo X", new String[] { "连发 X", "Turbo X", "Turbo X" });
        ROWS.put("Turbo Y", new String[] { "连发 Y", "Turbo Y", "Turbo Y" });
        ROWS.put("Turbo speed", new String[] { "连发速度", "Velocidad Turbo", "Vitesse Turbo" });
        ROWS.put("Haptic strength", new String[] { "振动强度", "Intensidad de vibración", "Intensité du retour" });
        ROWS.put("Haptic length", new String[] { "振动时长", "Duración de vibración", "Durée du retour" });
        ROWS.put("Snooze when idle", new String[] { "空闲时休眠", "Suspensión en reposo", "Veille si inactif" });
        ROWS.put("Snooze after", new String[] { "休眠时间", "Suspender tras", "Veille après" });
        ROWS.put("Snooze - tap to wake", new String[] { "休眠中 - 点击唤醒", "Reposo: toca para activar", "Veille : touchez pour réveiller" });
        ROWS.put("Update", new String[] { "更新", "Actualización", "Mise à jour" });
        ROWS.put("Check for updates", new String[] { "检查更新", "Buscar actualizaciones", "Rechercher des mises à jour" });
        ROWS.put("Checking for updates", new String[] { "正在检查更新", "Buscando actualizaciones", "Recherche de mises à jour" });
        ROWS.put("Update available", new String[] { "有可用更新", "Actualización disponible", "Mise à jour disponible" });
        ROWS.put("Downloading update", new String[] { "正在下载更新", "Descargando actualización", "Téléchargement de la mise à jour" });
        ROWS.put("Installing update", new String[] { "正在安装更新", "Instalando actualización", "Installation de la mise à jour" });
        ROWS.put("Could not check or download the update. Check the internet connection and tap again.", new String[] { null, "No se pudo buscar ni descargar la actualización. Revisa la conexión a internet y toca de nuevo.", "Impossible de rechercher ou télécharger la mise à jour. Vérifiez la connexion Internet et touchez de nouveau." });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille" });
        ROWS.put("Size", new String[] { "尺寸", "Tamaño", "Taille" });
        ROWS.put("Reset", new String[] { "重置", "Restablecer", "Réinitialiser" });
        ROWS.put("Done", new String[] { "完成", "Listo", "Terminé" });
        ROWS.put("Invert X", new String[] { "反转 X 轴", "Invertir X", "Inverser X" });
        ROWS.put("Invert Y", new String[] { "反转 Y 轴", "Invertir Y", "Inverser Y" });
        ROWS.put("Response curve", new String[] { "响应曲线", "Curva de respuesta", "Courbe de réponse" });
        ROWS.put("Linear", new String[] { "线性", "Lineal", "Linéaire" });
        ROWS.put("Precision", new String[] { "精准", "Precisión", "Précision" });
        ROWS.put("Responsive", new String[] { "灵敏", "Reactivo", "Réactif" });
        ROWS.put("Turbo", new String[] { "极速", "Turbo", "Turbo" });
        ROWS.put("Pad scale", new String[] { "手柄缩放", "Escala del mando", "Échelle de la manette" });
        ROWS.put("Menu button size", new String[] { "菜单键大小", "Tamaño del botón Menú", "Taille du bouton Menu" });
        ROWS.put("Accent colour", new String[] { "强调色", "Color de acento", "Couleur d’accent" });
        ROWS.put("Stick style", new String[] { "摇杆样式", "Estilo del stick", "Style du stick" });
        ROWS.put("Stick style", new String[] { "摇杆样式", "Estilo del stick", "Style du stick" });
        ROWS.put("App", new String[] { "应用", "App", "Application" });
        ROWS.put("All settings", new String[] { "全部设置", "Todos los ajustes", "Tous les paramètres" });
        ROWS.put("Stick", new String[] { "摇杆", "Stick", "Stick" });
        ROWS.put("Haptics", new String[] { "振动", "Vibración", "Vibration" });
        ROWS.put("Game presets", new String[] { "游戏预设", "Ajustes de juego", "Préréglages de jeu" });
        ROWS.put("Edit layout", new String[] { "编辑布局", "Editar diseño", "Modifier la disposition" });
        ROWS.put("Profiles", new String[] { "配置档案", "Perfiles", "Profils" });
        ROWS.put("Diagnostics", new String[] { "诊断", "Diagnóstico", "Diagnostic" });
        ROWS.put("Link time", new String[] { "连接时间", "Tiempo de enlace", "Durée de liaison" });
        ROWS.put("Latency", new String[] { "延迟", "Latencia", "Latence" });
        ROWS.put("Mode", new String[] { "模式", "Modo", "Mode" });
        ROWS.put("Gamepad", new String[] { "游戏手柄", "Mando", "Manette" });
        ROWS.put("Report rate", new String[] { "报告率", "Frecuencia de envío", "Fréquence d’envoi" });
        ROWS.put("Reports sent", new String[] { "已发送报告", "Informes enviados", "Rapports envoyés" });
        ROWS.put("Send failures", new String[] { "发送失败", "Fallos de envío", "Échecs d’envoi" });
        ROWS.put("Reconnects", new String[] { "重连次数", "Reconexiones", "Reconnexions" });
        ROWS.put("Share diagnostics", new String[] { "分享诊断", "Compartir diagnóstico", "Partager le diagnostic" });
        ROWS.put("Share diagnostics", new String[] { "分享诊断", "Compartir diagnóstico", "Partager le diagnostic" });
        ROWS.put("Reset counters", new String[] { "重置计数", "Restablecer contadores", "Réinitialiser les compteurs" });
    }
}
