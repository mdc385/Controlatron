//! App configuration, themes and colour helpers.
//!
//! The defaults match the Java v8.1 app as seen on the emulator (Midnight,
//! blue accent, Nintendo 3D glyphs, PS stick art, Arabic). From then on the
//! settings are saved to a small text file in the app data folder.

use std::path::Path;

use crate::i18n;

pub const THEME_COUNT: usize = 8;
pub const THEME_BG: [u32; THEME_COUNT] = [
    0xFF070B16, 0xFF04171B, 0xFF1B0A14, 0xFF06170F, 0xFFF4F7FC,
    0xFF1C1008, 0xFF140B24, 0xFF000000,
];
pub const THEME_BG2: [u32; THEME_COUNT] = [
    0xFF02040A, 0xFF01090E, 0xFF0B0409, 0xFF020A06, 0xFFE4EAF5,
    0xFF0C0603, 0xFF090412, 0xFF000000,
];
pub const THEME_PANEL: [u32; THEME_COUNT] = [
    0xFF111827, 0xFF0A2A2E, 0xFF2A1220, 0xFF0D2418, 0xFFFFFFFF,
    0xFF2A1A10, 0xFF221536, 0xFF0D0D0D,
];
pub const THEME_ACCENT: [u32; THEME_COUNT] = [
    0xFF6EA8FF, 0xFF38E8C8, 0xFFFF7EB6, 0xFF62E08A, 0xFF2563EB,
    0xFFFF9F43, 0xFFB388FF, 0xFFE6E9F0,
];

pub const THEME_NAMES: [&str; THEME_COUNT] = [
    "Midnight", "Ocean", "Sakura", "Forest", "Daylight", "Sunset", "Grape", "Carbon",
];
pub const THEME_NAMES_AR: [&str; THEME_COUNT] = [
    "منتصف الليل", "المحيط", "ساكورا", "الغابة", "ضوء النهار", "الغروب", "العنب", "الكربون",
];
pub const THEME_NAMES_ZH: [&str; THEME_COUNT] = [
    "午夜", "海洋", "樱花", "森林", "日光", "日落", "葡萄", "碳黑",
];

pub const BUTTON_STYLE_NAMES: [&str; 3] = ["Nintendo", "Xbox", "PlayStation"];
pub const BUTTON_STYLE_AR: [&str; 3] = ["نينتندو", "إكس بوكس", "بلايستيشن"];
pub const BUTTON_STYLE_ZH: [&str; 3] = ["任天堂", "Xbox", "PlayStation"];

/// Game tuning presets: 0 Default, 1 FPS, 2 Racing, 3 Casual, 4 Fighting,
/// 5 Retro, 6 MOBA, 7 Platformer. They change stick feel, deadzone, curve,
/// swaps and report rate only.
pub fn apply_preset(cfg: &mut Config, idx: usize) {
    let (deadzone, curve, range, free_pct, floating, rate) = match idx {
        1 => (5, 1, 100, 18, true, 2),
        2 => (3, 0, 120, 30, false, 2),
        3 => (12, 2, 90, 25, true, 1),
        4 => (6, 1, 95, 20, false, 2),
        5 => (10, 0, 110, 26, true, 1),
        6 => (4, 2, 105, 24, true, 2),
        7 => (7, 1, 100, 20, false, 2),
        _ => (8, 2, 100, 22, true, 2),
    };
    cfg.deadzone_pct = deadzone;
    cfg.curve = curve;
    cfg.stick_range_pct = range;
    cfg.stick_free_pct = free_pct;
    cfg.stick_free = true;
    cfg.floating_stick = floating;
    cfg.invert_x = false;
    cfg.invert_y = false;
    cfg.swap_face = false;
    cfg.swap_sticks = false;
    cfg.swap_triggers = false;
    cfg.report_rate = rate;
}

/// Java: Color.rgb(Math.round(ar + (br - ar) * ratio), ...)
pub fn blend(a: u32, b: u32, ratio: f32) -> u32 {
    let ch = |shift: u32| {
        let av = ((a >> shift) & 0xFF) as f32;
        let bv = ((b >> shift) & 0xFF) as f32;
        (av + (bv - av) * ratio).round() as u32
    };
    0xFF000000 | (ch(16) << 16) | (ch(8) << 8) | ch(0)
}

pub fn light_surface(c: u32) -> bool {
    let r = ((c >> 16) & 0xFF) as f64;
    let g = ((c >> 8) & 0xFF) as f64;
    let b = (c & 0xFF) as f64;
    0.299 * r + 0.587 * g + 0.114 * b > 145.0
}

pub fn color_lum(c: u32) -> f64 {
    let r = ((c >> 16) & 0xFF) as f64;
    let g = ((c >> 8) & 0xFF) as f64;
    let b = (c & 0xFF) as f64;
    0.299 * r + 0.587 * g + 0.114 * b
}

pub fn argb(c: u32) -> tiny_skia::Color {
    tiny_skia::Color::from_rgba8(
        ((c >> 16) & 0xFF) as u8,
        ((c >> 8) & 0xFF) as u8,
        (c & 0xFF) as u8,
        ((c >> 24) & 0xFF) as u8,
    )
}

pub fn argb_with_alpha(c: u32, a: u8) -> tiny_skia::Color {
    tiny_skia::Color::from_rgba8(
        ((c >> 16) & 0xFF) as u8,
        ((c >> 8) & 0xFF) as u8,
        (c & 0xFF) as u8,
        a,
    )
}

#[derive(Clone, Copy)]
pub struct Palette {
    pub bg: u32,
    pub bg2: u32,
    pub panel: u32,
    pub accent: u32,
    pub text: u32,
}

impl Palette {
    pub fn light_panel(&self) -> bool {
        light_surface(self.panel)
    }
    /// Card surface that stays visible on both dark and light themes.
    pub fn surface(&self) -> u32 {
        if self.light_panel() {
            blend(self.panel, 0xFFFFFFFF, 0.72)
        } else {
            blend(self.panel, 0xFFFFFFFF, 0.085)
        }
    }
    pub fn hairline(&self) -> u32 {
        if self.light_panel() {
            0x33000000
        } else {
            0x38FFFFFF
        }
    }
    pub fn quiet_text(&self) -> u32 {
        blend(self.text, self.bg, 0.17)
    }
    pub fn label_text(&self) -> u32 {
        blend(self.text, self.bg, 0.08)
    }
    pub fn accent_bright(&self) -> u32 {
        blend(self.accent, 0xFFFFFFFF, 0.16)
    }
    pub fn on_accent(&self) -> u32 {
        if color_lum(self.accent) > 150.0 {
            0xFF10141C
        } else {
            0xFFFFFFFF
        }
    }
}

#[derive(Clone, Copy, PartialEq)]
pub struct Config {
    pub theme: usize,
    pub button_style: usize, // 0 Nintendo, 1 Xbox, 2 PlayStation
    pub buttons3d: bool, // experimental raised pad buttons
    pub stick_style_override: i32, // -1 follows button style
    pub lang: i32, // 0 Arabic, 1 English, 2 Chinese, 3 Spanish, 4 French, 5 German, 6 Portuguese, 7 Russian, 8 Turkish
    pub focus_mode: bool,
    pub floating_stick: bool,
    pub stick_free: bool,
    pub stick_free_pct: i32,
    pub stick_range_pct: i32,
    pub invert_x: bool,
    pub invert_y: bool,
    pub deadzone_pct: i32,
    pub curve: i32, // 0 Linear, 1 Precision, 2 Responsive, 3 Turbo
    pub report_rate: i32, // 0 = 125 Hz, 1 = 250 Hz, 2 = 500 Hz
    pub haptics: bool,
    pub haptic_pct: i32, // touch haptic strength 20..100 %
    pub haptic_ms: i32, // touch haptic length 5..60 ms
    pub swap_face: bool, // swap A/B and X/Y in the gamepad report
    pub swap_sticks: bool, // swap left and right sticks in the gamepad report
    pub swap_triggers: bool, // swap L/R and ZL/ZR in the gamepad report
    pub keep_screen_on: bool,
    pub menu_left: bool,
    pub show_splash: bool,
    pub seen_intro: bool,
    pub ui_scale_pct: i32,
    pub stick_scale_pct: i32,
    pub button_pct: i32,
    pub menu_scale_pct: i32,
    pub mouse_mode: bool,
    pub mouse_sens_pct: i32,
    pub mouse_scroll_pct: i32,
    pub mouse_invert_scroll: bool,
    /// Turbo (auto-fire) for face buttons: bit 0 A, bit 1 B, bit 2 X, bit 3 Y.
    pub turbo_mask: i32,
    pub turbo_hz: i32,
    /// Snooze mode: stop input reports after no touch for idle_minutes.
    pub idle_snooze: bool,
    pub idle_minutes: i32,
    /// Per-button layout: control id 1..=20 -> [dx per mille of mm, dy per
    /// mille of mm, size %]. [0, 0, 100] is the default position and size.
    pub layout: [[i16; 3]; 20],
}

impl Default for Config {
    fn default() -> Self {
        Self {
            theme: 0,
            button_style: 0,
            buttons3d: false,
            stick_style_override: 2,
            lang: 0,
            focus_mode: false,
            floating_stick: true,
            stick_free: true,
            stick_free_pct: 22,
            stick_range_pct: 100,
            invert_x: false,
            invert_y: false,
            deadzone_pct: 8,
            curve: 2,
            report_rate: 2,
            haptics: true,
            haptic_pct: 100,
            haptic_ms: 14,
            swap_face: false,
            swap_sticks: false,
            swap_triggers: false,
            keep_screen_on: true,
            menu_left: false,
            show_splash: true,
            seen_intro: false,
            ui_scale_pct: 100,
            stick_scale_pct: 100,
            button_pct: 100,
            menu_scale_pct: 100,
            mouse_mode: false,
            mouse_sens_pct: 100,
            mouse_scroll_pct: 100,
            mouse_invert_scroll: false,
            turbo_mask: 0,
            turbo_hz: 8,
            idle_snooze: true,
            idle_minutes: 5,
            layout: [[0, 0, 100]; 20],
        }
    }
}

impl Config {
    pub fn lang(&self) -> usize {
        i18n::clamp_lang(self.lang)
    }

    pub fn rtl(&self) -> bool {
        i18n::rtl(self.lang())
    }

    pub fn is_zh(&self) -> bool {
        i18n::is_zh(self.lang())
    }

    pub fn palette(&self) -> Palette {
        let t = self.theme.min(THEME_COUNT - 1);
        let bg = THEME_BG[t];
        Palette {
            bg,
            bg2: THEME_BG2[t],
            panel: THEME_PANEL[t],
            accent: THEME_ACCENT[t],
            text: if light_surface(bg) { 0xFF11151C } else { 0xFFF4F7FF },
        }
    }

    /// Copies the tuning and look settings from a saved profile, keeping the
    /// current language and first-run markers.
    pub fn copy_tuning_from(&mut self, other: &Config) {
        self.theme = other.theme;
        self.button_style = other.button_style;
        self.buttons3d = other.buttons3d;
        self.stick_style_override = other.stick_style_override;
        self.focus_mode = other.focus_mode;
        self.floating_stick = other.floating_stick;
        self.stick_free = other.stick_free;
        self.stick_free_pct = other.stick_free_pct;
        self.stick_range_pct = other.stick_range_pct;
        self.invert_x = other.invert_x;
        self.invert_y = other.invert_y;
        self.deadzone_pct = other.deadzone_pct;
        self.curve = other.curve;
        self.report_rate = other.report_rate;
        self.haptics = other.haptics;
        self.haptic_pct = other.haptic_pct;
        self.haptic_ms = other.haptic_ms;
        self.swap_face = other.swap_face;
        self.swap_sticks = other.swap_sticks;
        self.swap_triggers = other.swap_triggers;
        self.menu_left = other.menu_left;
        self.keep_screen_on = other.keep_screen_on;
        self.ui_scale_pct = other.ui_scale_pct;
        self.stick_scale_pct = other.stick_scale_pct;
        self.button_pct = other.button_pct;
        self.menu_scale_pct = other.menu_scale_pct;
        self.mouse_sens_pct = other.mouse_sens_pct;
        self.mouse_scroll_pct = other.mouse_scroll_pct;
        self.mouse_invert_scroll = other.mouse_invert_scroll;
        self.turbo_mask = other.turbo_mask;
        self.turbo_hz = other.turbo_hz;
        self.idle_snooze = other.idle_snooze;
        self.idle_minutes = other.idle_minutes;
        self.layout = other.layout;
    }

    pub fn load(path: &Path) -> Self {
        let mut cfg = Config::default();
        let Ok(text) = std::fs::read_to_string(path) else {
            return cfg;
        };
        // Old config files store only arabic= and chinese=; new ones also store
        // the language index in lang=.
        let mut lang_seen = false;
        let mut legacy_ar = true;
        let mut legacy_zh = false;
        for line in text.lines() {
            let line = line.trim();
            let Some((key, value)) = line.split_once('=') else {
                continue;
            };
            let key = key.trim();
            let value = value.trim();
            if let Some(rest) = key.strip_prefix('l') {
                if let Ok(id) = rest.parse::<usize>() {
                    if (1..=20).contains(&id) {
                        let mut it = value.split(',');
                        if let (Some(a), Some(b), Some(c)) = (it.next(), it.next(), it.next()) {
                            if let (Ok(dx), Ok(dy), Ok(sc)) = (
                                a.trim().parse::<i32>(),
                                b.trim().parse::<i32>(),
                                c.trim().parse::<i32>(),
                            ) {
                                cfg.layout[id - 1] = [
                                    dx.clamp(-400, 400) as i16,
                                    dy.clamp(-400, 400) as i16,
                                    sc.clamp(50, 200) as i16,
                                ];
                            }
                        }
                    }
                }
                continue;
            }
            let Ok(v) = value.parse::<i64>() else {
                continue;
            };
            match key {
                "theme" => cfg.theme = v.clamp(0, THEME_COUNT as i64 - 1) as usize,
                "button_style" => cfg.button_style = v.clamp(0, 2) as usize,
                "buttons3d" => cfg.buttons3d = v != 0,
                "stick_style_override" => cfg.stick_style_override = v.clamp(-1, 2) as i32,
                "lang" => {
                    cfg.lang = i18n::clamp_lang(v as i32) as i32;
                    lang_seen = true;
                }
                "arabic" => legacy_ar = v != 0,
                "chinese" => legacy_zh = v != 0,
                "focus_mode" => cfg.focus_mode = v != 0,
                "floating_stick" => cfg.floating_stick = v != 0,
                "stick_free" => cfg.stick_free = v != 0,
                "stick_free_pct" => cfg.stick_free_pct = v.clamp(0, 40) as i32,
                "stick_range_pct" => cfg.stick_range_pct = v.clamp(60, 150) as i32,
                "invert_x" => cfg.invert_x = v != 0,
                "invert_y" => cfg.invert_y = v != 0,
                "deadzone_pct" => cfg.deadzone_pct = v.clamp(0, 30) as i32,
                "curve" => cfg.curve = v.clamp(0, 3) as i32,
                "report_rate" => cfg.report_rate = v.clamp(0, 2) as i32,
                "haptics" => cfg.haptics = v != 0,
                "haptic_pct" => cfg.haptic_pct = v.clamp(20, 100) as i32,
                "haptic_ms" => cfg.haptic_ms = v.clamp(5, 60) as i32,
                "swap_face" => cfg.swap_face = v != 0,
                "swap_sticks" => cfg.swap_sticks = v != 0,
                "swap_triggers" => cfg.swap_triggers = v != 0,
                "keep_screen_on" => cfg.keep_screen_on = v != 0,
                "menu_left" => cfg.menu_left = v != 0,
                "show_splash" => cfg.show_splash = v != 0,
                "seen_intro" => cfg.seen_intro = v != 0,
                "ui_scale_pct" => cfg.ui_scale_pct = v.clamp(60, 160) as i32,
                "stick_scale_pct" => cfg.stick_scale_pct = v.clamp(60, 160) as i32,
                "button_pct" => cfg.button_pct = v.clamp(60, 160) as i32,
                "menu_scale_pct" => cfg.menu_scale_pct = v.clamp(60, 160) as i32,
                "mouse_mode" => cfg.mouse_mode = v != 0,
                "mouse_sens_pct" => cfg.mouse_sens_pct = v.clamp(40, 200) as i32,
                "mouse_scroll_pct" => cfg.mouse_scroll_pct = v.clamp(20, 300) as i32,
                "mouse_invert_scroll" => cfg.mouse_invert_scroll = v != 0,
                "turbo_mask" => cfg.turbo_mask = (v.clamp(0, 15)) as i32,
                "turbo_hz" => cfg.turbo_hz = v.clamp(2, 20) as i32,
                "idle_snooze" => cfg.idle_snooze = v != 0,
                "idle_minutes" => cfg.idle_minutes = v.clamp(1, 60) as i32,
                _ => {}
            }
        }
        if !lang_seen {
            cfg.lang = if legacy_zh {
                2
            } else if !legacy_ar {
                1
            } else {
                0
            };
        }
        cfg
    }

    pub fn save(&self, path: &Path) {
        let b = |v: bool| if v { 1 } else { 0 };
        let body = format!(
            "version=1\n\
             theme={}\nbutton_style={}\nbuttons3d={}\nstick_style_override={}\n\
             lang={}\narabic={}\nchinese={}\nfocus_mode={}\nfloating_stick={}\nstick_free={}\n\
             stick_free_pct={}\nstick_range_pct={}\ninvert_x={}\ninvert_y={}\n\
             deadzone_pct={}\ncurve={}\nreport_rate={}\nhaptics={}\nhaptic_pct={}\nhaptic_ms={}\n\
             swap_face={}\nswap_sticks={}\nswap_triggers={}\nkeep_screen_on={}\nmenu_left={}\nshow_splash={}\nseen_intro={}\n\
             ui_scale_pct={}\nstick_scale_pct={}\nbutton_pct={}\nmenu_scale_pct={}\nmouse_mode={}\nmouse_sens_pct={}\nmouse_scroll_pct={}\nmouse_invert_scroll={}\nturbo_mask={}\nturbo_hz={}\nidle_snooze={}\nidle_minutes={}\n",
            self.theme,
            self.button_style,
            b(self.buttons3d),
            self.stick_style_override,
            self.lang(),
            b(self.rtl()),
            b(self.is_zh()),
            b(self.focus_mode),
            b(self.floating_stick),
            b(self.stick_free),
            self.stick_free_pct,
            self.stick_range_pct,
            b(self.invert_x),
            b(self.invert_y),
            self.deadzone_pct,
            self.curve,
            self.report_rate,
            b(self.haptics),
            self.haptic_pct,
            self.haptic_ms,
            b(self.swap_face),
            b(self.swap_sticks),
            b(self.swap_triggers),
            b(self.keep_screen_on),
            b(self.menu_left),
            b(self.show_splash),
            b(self.seen_intro),
            self.ui_scale_pct,
            self.stick_scale_pct,
            self.button_pct,
            self.menu_scale_pct,
            b(self.mouse_mode),
            self.mouse_sens_pct,
            self.mouse_scroll_pct,
            b(self.mouse_invert_scroll),
            self.turbo_mask,
            self.turbo_hz,
            b(self.idle_snooze),
            self.idle_minutes,
        );
        let mut body = body;
        for (i, l) in self.layout.iter().enumerate() {
            if l != &[0, 0, 100] {
                body.push_str(&format!("l{}={},{},{}
", i + 1, l[0], l[1], l[2]));
            }
        }
        if let Some(dir) = path.parent() {
            let _ = std::fs::create_dir_all(dir);
        }
        // Write a temp file first so a crash mid-save never leaves a torn file.
        let tmp = path.with_extension("cfg.tmp");
        if let Err(e) = std::fs::write(&tmp, body).and_then(|_| std::fs::rename(&tmp, path)) {
            log::warn!("config save failed: {e}");
            let _ = std::fs::remove_file(&tmp);
        }
    }
}
