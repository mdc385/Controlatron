//! Text engine: system and bundled fonts, shaped with rustybuzz and
//! rasterized with fontdue.
//!
//! Shaping results and glyph bitmaps are cached, so drawing the same label
//! again does not re-run HarfBuzz or the rasterizer.

use std::cell::RefCell;
use std::collections::HashMap;

use tiny_skia::Pixmap;

const TAJAWAL_REGULAR: &[u8] = include_bytes!("../../../res/font/tajawal_regular.ttf");
const TAJAWAL_BOLD: &[u8] = include_bytes!("../../../res/font/tajawal_bold.ttf");
// Aref Ruqaa Bold (SIL OFL 1.1) - calligraphic Arabic face for the splash line.
const BRUSH_AR: &[u8] = include_bytes!("../../../assets/ArefRuqaa-Bold.ttf");
const ROBOTO_BLACK: &[u8] = include_bytes!("../../../assets/Roboto-Black.ttf");
const ROBOTO_MEDIUM: &[u8] = include_bytes!("../../../assets/Roboto-Medium.ttf");
// Static Noto Sans SC subsets (OFL) with the Chinese UI glyphs. Bundled so
// Chinese text looks the same on every Android version and never depends on
// the system CJK font (which is a variable font on newer Android).
const NOTO_SC_REGULAR: &[u8] = include_bytes!("../../../res/font/notosanssc_regular.ttf");
const NOTO_SC_BOLD: &[u8] = include_bytes!("../../../res/font/notosanssc_bold.ttf");

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum Align {
    Left,
    Center,
    Right,
}

type GlyphKey = (u16, u32);
type GlyphEntry = (fontdue::Metrics, Vec<u8>);

pub struct LoadedFont {
    due: fontdue::Font,
    buzz: rustybuzz::Face<'static>,
    raster_cache: RefCell<HashMap<GlyphKey, GlyphEntry>>,
}

impl LoadedFont {
    fn load(data: Vec<u8>, index: u32) -> Option<Self> {
        let leaked: &'static [u8] = Box::leak(data.into_boxed_slice());
        let settings = fontdue::FontSettings { collection_index: index, ..Default::default() };
        let due = fontdue::Font::from_bytes(leaked, settings).ok()?;
        let buzz = rustybuzz::Face::from_slice(leaked, index)?;
        Some(Self { due, buzz, raster_cache: RefCell::new(HashMap::new()) })
    }
}

fn load_system(paths: &[&str]) -> Option<LoadedFont> {
    for p in paths {
        if let Ok(data) = std::fs::read(p) {
            if let Some(f) = LoadedFont::load(data, 0) {
                return Some(f);
            }
        }
    }
    None
}

/// Loads a face from a font file. `index` selects a face inside a .ttc
/// collection (NotoSansCJK-Regular.ttc: 2 = Simplified Chinese).
fn load_system_indexed(paths: &[(&str, u32)]) -> Option<LoadedFont> {
    for (p, idx) in paths {
        if let Ok(data) = std::fs::read(p) {
            if let Some(f) = LoadedFont::load(data, *idx) {
                return Some(f);
            }
        }
    }
    None
}

fn has_arabic(s: &str) -> bool {
    s.chars().any(|c| {
        ('\u{0600}'..='\u{06FF}').contains(&c) || ('\u{0750}'..='\u{077F}').contains(&c)
    })
}

fn has_cyrillic(s: &str) -> bool {
    s.chars().any(|c| ('\u{0400}'..='\u{04FF}').contains(&c))
}

fn has_chinese(s: &str) -> bool {
    s.chars().any(|c| {
        ('\u{4E00}'..='\u{9FFF}').contains(&c)
            || ('\u{3400}'..='\u{4DBF}').contains(&c)
            || ('\u{3000}'..='\u{303F}').contains(&c)
            || ('\u{FF00}'..='\u{FFEF}').contains(&c)
    })
}

#[derive(Clone, PartialEq, Eq, Hash)]
struct ShapeKey {
    text: String,
    size: u32,
    font: usize,
    guess: bool,
    track: i32,
}

pub struct TextEngine {
    latin: Option<LoadedFont>,
    latin_bold: Option<LoadedFont>,
    arabic: Option<LoadedFont>,
    ui_ar: Option<LoadedFont>,
    ui_ar_bold: Option<LoadedFont>,
    brush_ar: Option<LoadedFont>,
    word: Option<LoadedFont>,
    latin_medium: Option<LoadedFont>,
    cjk: Option<LoadedFont>,
    cjk_bold: Option<LoadedFont>,
    shape_cache: RefCell<HashMap<ShapeKey, Option<Run>>>,
}

pub const FONT_BRUSH_AR: usize = 5;
pub const FONT_WORD: usize = 6;
pub const FONT_MEDIUM: usize = 7;
pub const FONT_CJK: usize = 8;
pub const FONT_CJK_BOLD: usize = 9;

#[derive(Clone)]
pub struct Run {
    pub font_idx: usize,
    pub glyphs: Vec<(u16, f32, f32, f32)>, // glyph id, x offset, y offset, x advance
    pub width: f32,
    pub scale: f32,
}

fn size_key(size_px: f32) -> u32 {
    (size_px * 64.0).round() as u32
}

impl TextEngine {
    pub fn new() -> Self {
        // Bundled Roboto Medium/Black give the same clean Latin UI on every
        // device; system fonts are only a fallback.
        let latin = LoadedFont::load(ROBOTO_MEDIUM.to_vec(), 0)
            .or_else(|| {
                load_system(&[
                    "/system/fonts/Roboto-Regular.ttf",
                    "/system/fonts/RobotoStatic-Regular.ttf",
                ])
            })
            .or_else(|| LoadedFont::load(TAJAWAL_REGULAR.to_vec(), 0));
        let latin_bold = load_system(&[
            "/system/fonts/Roboto-Bold.ttf",
            "/system/fonts/Roboto-Medium.ttf",
        ])
        .or_else(|| LoadedFont::load(ROBOTO_BLACK.to_vec(), 0));
        let arabic = load_system(&[
            "/system/fonts/NotoNaskhArabic-Regular.ttf",
            "/system/fonts/NotoNaskhArabicUI-Regular.ttf",
        ]);
        let ui_ar = LoadedFont::load(TAJAWAL_REGULAR.to_vec(), 0);
        let ui_ar_bold = LoadedFont::load(TAJAWAL_BOLD.to_vec(), 0);
        let brush_ar = LoadedFont::load(BRUSH_AR.to_vec(), 0);
        let word = LoadedFont::load(ROBOTO_BLACK.to_vec(), 0);
        let latin_medium = LoadedFont::load(ROBOTO_MEDIUM.to_vec(), 0);
        // Bundled static Noto Sans SC subset first; system CJK fonts are only
        // a fallback for characters outside the subset.
        let cjk = LoadedFont::load(NOTO_SC_REGULAR.to_vec(), 0).or_else(|| {
            load_system_indexed(&[
                ("/system/fonts/NotoSansCJK-Regular.ttc", 2),
                ("/system/fonts/NotoSansSC-Regular.otf", 0),
                ("/system/fonts/DroidSansFallbackFull.ttf", 0),
                ("/system/fonts/DroidSansFallback.ttf", 0),
            ])
        });
        let cjk_bold = LoadedFont::load(NOTO_SC_BOLD.to_vec(), 0).or_else(|| {
            load_system_indexed(&[
                ("/system/fonts/NotoSansCJK-Bold.ttc", 2),
                ("/system/fonts/NotoSansSC-Bold.otf", 0),
            ])
        });
        Self {
            latin,
            latin_bold,
            arabic,
            ui_ar,
            ui_ar_bold,
            brush_ar,
            word,
            latin_medium,
            cjk,
            cjk_bold,
            shape_cache: RefCell::new(HashMap::new()),
        }
    }

    fn font(&self, idx: usize) -> Option<&LoadedFont> {
        match idx {
            0 => self.latin.as_ref(),
            1 => self.latin_bold.as_ref().or(self.latin.as_ref()),
            2 => self.arabic.as_ref(),
            3 => self.ui_ar.as_ref(),
            4 => self.ui_ar_bold.as_ref().or(self.ui_ar.as_ref()),
            FONT_BRUSH_AR => self.brush_ar.as_ref(),
            FONT_WORD => self.word.as_ref().or(self.latin_bold.as_ref()).or(self.latin.as_ref()),
            FONT_MEDIUM => self
                .latin_medium
                .as_ref()
                .or(self.latin_bold.as_ref())
                .or(self.latin.as_ref()),
            FONT_CJK => self.cjk.as_ref().or(self.latin.as_ref()),
            FONT_CJK_BOLD => self
                .cjk_bold
                .as_ref()
                .or(self.cjk.as_ref())
                .or(self.latin_bold.as_ref())
                .or(self.latin.as_ref()),
            _ => self.latin.as_ref(),
        }
    }

    fn pick(&self, arabic: bool, bold: bool, chinese: bool) -> Option<(&LoadedFont, usize)> {
        if chinese {
            if bold {
                if let Some(f) = self.cjk_bold.as_ref() {
                    return Some((f, FONT_CJK_BOLD));
                }
            }
            if let Some(f) = self.cjk.as_ref() {
                return Some((f, FONT_CJK));
            }
        }
        if arabic {
            if bold {
                if let Some(f) = self.ui_ar_bold.as_ref() {
                    return Some((f, 4));
                }
            }
            if let Some(f) = self.ui_ar.as_ref() {
                return Some((f, 3));
            }
        }
        if bold {
            if let Some(f) = self.latin_bold.as_ref() {
                return Some((f, 1));
            }
        }
        if let Some(f) = self.latin.as_ref() {
            return Some((f, 0));
        }
        self.ui_ar.as_ref().map(|f| (f, 3))
    }

    fn shape(&self, text: &str, size_px: f32, font_idx: usize, guess: bool) -> Option<Run> {
        self.shape_tracked(text, size_px, font_idx, guess, 0.0)
    }

    fn shape_tracked(
        &self,
        text: &str,
        size_px: f32,
        font_idx: usize,
        guess: bool,
        tracking_em: f32,
    ) -> Option<Run> {
        let key = ShapeKey {
            text: text.to_string(),
            size: size_key(size_px),
            font: font_idx,
            guess,
            track: (tracking_em * 10000.0).round() as i32,
        };
        let cached = self.shape_cache.borrow().get(&key).cloned();
        if let Some(hit) = cached {
            return hit;
        }
        let result = self.shape_uncached(text, size_px, font_idx, guess, tracking_em);
        {
            let mut cache = self.shape_cache.borrow_mut();
            if cache.len() > 3000 {
                cache.clear();
            }
            cache.insert(key, result.clone());
        }
        result
    }

    fn shape_uncached(
        &self,
        text: &str,
        size_px: f32,
        font_idx: usize,
        guess: bool,
        tracking_em: f32,
    ) -> Option<Run> {
        let font = self.font(font_idx)?;
        let mut buffer = rustybuzz::UnicodeBuffer::new();
        buffer.push_str(text);
        if guess {
            buffer.guess_segment_properties();
        }
        let glyphs = rustybuzz::shape(&font.buzz, &[], buffer);
        let upem = font.buzz.units_per_em() as f32;
        if upem <= 0.0 {
            return None;
        }
        let scale = size_px / upem;
        let infos = glyphs.glyph_infos();
        let positions = glyphs.glyph_positions();
        let mut out = Vec::with_capacity(infos.len());
        let mut width = 0.0f32;
        let tracking_px = tracking_em * size_px;
        for (info, pos) in infos.iter().zip(positions.iter()) {
            let adv = pos.x_advance as f32 * scale + tracking_px;
            out.push((
                info.glyph_id as u16,
                pos.x_offset as f32 * scale,
                pos.y_offset as f32 * scale,
                adv,
            ));
            width += adv;
        }
        Some(Run { font_idx, glyphs: out, width, scale })
    }

    fn rasterize(&self, pix: &mut Pixmap, run: &Run, size_px: f32, color: u32, pen_x: f32, baseline_y: f32) {
        let Some(font) = self.font(run.font_idx) else { return };
        let _ = run.scale;
        let cr = ((color >> 16) & 0xFF) as u32;
        let cg = ((color >> 8) & 0xFF) as u32;
        let cb = (color & 0xFF) as u32;
        let ca = ((color >> 24) & 0xFF) as u32;
        if ca == 0 {
            return;
        }
        let pw = pix.width() as i32;
        let ph = pix.height() as i32;
        let w = pix.width() as usize;
        let dst = pix.data_mut();
        let sk = size_key(size_px);
        let mut pen = pen_x;
        for &(gid, x_off, y_off, adv) in &run.glyphs {
            let gx = pen + x_off;
            let gy = baseline_y - y_off;
            let mut cache = font.raster_cache.borrow_mut();
            if cache.len() > 8192 {
                cache.clear();
            }
            let entry = cache
                .entry((gid, sk))
                .or_insert_with(|| font.due.rasterize_indexed(gid, size_px));
            let mw = entry.0.width;
            let mh = entry.0.height;
            let left = (gx + entry.0.xmin as f32).round() as i32;
            let top = (gy - (entry.0.ymin + entry.0.height as i32) as f32).round() as i32;
            let bmp = &entry.1;
            for row in 0..mh {
                for col in 0..mw {
                    let cov = bmp[row * mw + col] as u32;
                    if cov == 0 {
                        continue;
                    }
                    let a = (cov * ca + 127) / 255;
                    if a == 0 {
                        continue;
                    }
                    let px = left + col as i32;
                    let py = top + row as i32;
                    if px < 0 || py < 0 || px >= pw || py >= ph {
                        continue;
                    }
                    let i = (py as usize * w + px as usize) * 4;
                    let inv = 255 - a;
                    dst[i] = ((cr * a + dst[i] as u32 * inv + 127) / 255).min(255) as u8;
                    dst[i + 1] = ((cg * a + dst[i + 1] as u32 * inv + 127) / 255).min(255) as u8;
                    dst[i + 2] = ((cb * a + dst[i + 2] as u32 * inv + 127) / 255).min(255) as u8;
                    dst[i + 3] = ((255 * a + dst[i + 3] as u32 * inv + 127) / 255).min(255) as u8;
                }
            }
            pen += adv;
        }
    }

    pub fn measure(&self, text: &str, size_px: f32, arabic: bool, bold: bool) -> f32 {
        if size_px <= 0.0 || text.is_empty() {
            return 0.0;
        }
        let zh = has_chinese(text);
        // The Arabic UI face has no Cyrillic glyphs, so Russian labels shown
        // inside the Arabic picker use the Latin face instead.
        let use_ar = (arabic || has_arabic(text)) && !has_cyrillic(text);
        let Some((_, idx)) = self.pick(use_ar, bold, zh) else { return 0.0 };
        self.shape(text, size_px, idx, true).map(|r| r.width).unwrap_or(0.0)
    }

    /// Draws text with a baseline and an anchor. `rtl` selects the Arabic UI
    /// face and reading direction.
    pub fn draw(
        &self,
        pix: &mut Pixmap,
        text: &str,
        size_px: f32,
        color: u32,
        anchor_x: f32,
        baseline_y: f32,
        align: Align,
        rtl: bool,
        bold: bool,
    ) {
        if size_px <= 0.0 || text.is_empty() {
            return;
        }
        // Arabic and Chinese words always use their own face, even in
        // English mode.
        let zh = has_chinese(text);
        let use_ar = (rtl || has_arabic(text)) && !has_cyrillic(text);
        let Some((_, idx)) = self.pick(use_ar, bold, zh) else { return };
        let Some(run) = self.shape(text, size_px, idx, true) else { return };
        let pen_x = match align {
            Align::Left => anchor_x,
            Align::Center => anchor_x - run.width / 2.0,
            Align::Right => anchor_x - run.width,
        };
        self.rasterize(pix, &run, size_px, color, pen_x, baseline_y);
    }

    /// Draws an explicitly chosen face (used by the splash screen) with
    /// letter spacing in em units, anchored at a baseline.
    pub fn draw_face(
        &self,
        pix: &mut Pixmap,
        text: &str,
        size_px: f32,
        color: u32,
        anchor_x: f32,
        baseline_y: f32,
        align: Align,
        font_idx: usize,
        tracking_em: f32,
    ) {
        if size_px <= 0.0 || text.is_empty() {
            return;
        }
        let Some(run) = self.shape_tracked(text, size_px, font_idx, true, tracking_em) else {
            return;
        };
        let pen_x = match align {
            Align::Left => anchor_x,
            Align::Center => anchor_x - run.width / 2.0,
            Align::Right => anchor_x - run.width,
        };
        self.rasterize(pix, &run, size_px, color, pen_x, baseline_y);
    }

    pub fn has_brush(&self) -> bool {
        self.brush_ar.is_some()
    }

    /// Pad label: same face as the Java PadView label (default Paint).
    pub fn draw_pad_label(
        &self,
        pix: &mut Pixmap,
        text: &str,
        size_px: f32,
        color: u32,
        center_x: f32,
        baseline_y: f32,
        arabic: bool,
    ) {
        if size_px <= 0.0 {
            return;
        }
        let zh = has_chinese(text);
        let idx = if zh {
            if self.cjk.is_some() { FONT_CJK } else { 0 }
        } else if arabic {
            if self.arabic.is_some() { 2 } else { 3 }
        } else {
            0
        };
        // Same shaping as the first verified build (no direction guess).
        let Some(run) = self.shape(text, size_px, idx, zh) else { return };
        let pen_x = center_x - run.width / 2.0;
        self.rasterize(pix, &run, size_px, color, pen_x, baseline_y);
    }
}
