//! First-launch splash screen, ported from Java v8.1 SplashView.
//!
//! The splash opens every launch in the current theme, language and accent:
//! a 24x14 pixel mosaic fades in around the Controlatron wordmark and accent
//! bar, then the Xoventic line appears, the layer holds, and finally dissolves
//! into the pad. Timing is faster than Java: 420 ms fade-in (decelerate),
//! hold until 1150 ms, 320 ms fade-out (total 1470 ms).

use std::time::Instant;

use tiny_skia::{Paint, PathBuilder, Pixmap, Transform};

use crate::config::{argb_with_alpha, blend, Palette};
use crate::text::{Align, TextEngine, FONT_BRUSH_AR, FONT_MEDIUM, FONT_WORD};

const COLS: usize = 24;
const ROWS: usize = 14;
const ROUND_K: f32 = 0.552_284_8;

const FADE_IN_MS: f32 = 420.0;
const HOLD_MS: f32 = 1150.0;
const FADE_OUT_MS: f32 = 320.0;
const TOTAL_MS: f32 = HOLD_MS + FADE_OUT_MS;

pub struct Splash {
    start: Option<Instant>,
    enabled: bool,
    skipped: bool,
    threshold: [f32; COLS * ROWS],
    hue: [f32; COLS * ROWS],
}

impl Splash {
    pub fn new(enabled: bool) -> Self {
        // java.util.Random(0x5EED) exact 48-bit LCG sequence.
        const MULT: u64 = 0x5DEECE66D;
        const ADD: u64 = 0xB;
        const MASK: u64 = (1u64 << 48) - 1;
        let mut seed: u64 = (0x5EEDu64 ^ MULT) & MASK;
        let mut next_float = || {
            seed = (seed.wrapping_mul(MULT).wrapping_add(ADD)) & MASK;
            ((seed >> 24) as f32) / ((1u32 << 24) as f32)
        };
        let mut threshold = [0.0f32; COLS * ROWS];
        let mut hue = [0.0f32; COLS * ROWS];
        for i in 0..COLS * ROWS {
            threshold[i] = next_float() * 0.75;
            hue[i] = 0.55 + next_float() * 0.45;
        }
        Self {
            start: if enabled { None } else { Some(Instant::now()) },
            enabled,
            skipped: false,
            threshold,
            hue,
        }
    }

    /// Ends the splash at once (tap to skip).
    pub fn skip(&mut self) {
        self.skipped = true;
    }

    /// True until the fade-out finishes. The clock starts on the first draw.
    pub fn active(&self) -> bool {
        if !self.enabled || self.skipped {
            return false;
        }
        match self.start {
            None => true,
            Some(t) => t.elapsed().as_secs_f32() < TOTAL_MS / 1000.0,
        }
    }

    pub fn draw(&mut self, pix: &mut Pixmap, pal: &Palette, text: &TextEngine, arabic: bool) {
        if !self.enabled || self.skipped {
            return;
        }
        let start = *self.start.get_or_insert_with(Instant::now);
        let t_ms = start.elapsed().as_secs_f32() * 1000.0;
        let progress = if t_ms < FADE_IN_MS {
            let x = t_ms / FADE_IN_MS;
            1.0 - (1.0 - x) * (1.0 - x)
        } else {
            1.0
        };
        let fade = if t_ms < HOLD_MS {
            1.0
        } else if t_ms >= TOTAL_MS {
            0.0
        } else {
            1.0 - (t_ms - HOLD_MS) / FADE_OUT_MS
        };
        if fade <= 0.0 {
            return;
        }
        let w = pix.width() as f32;
        let h = pix.height() as f32;
        if w <= 0.0 || h <= 0.0 {
            return;
        }

        // Full-page deck: vertical gradient bg -> bgBottom with fade alpha.
        let deck_alpha = (255.0 * fade).round().clamp(0.0, 255.0) as u8;
        let mut deck = Paint::default();
        deck.anti_alias = true;
        if let Some(sh) = tiny_skia::LinearGradient::new(
            tiny_skia::Point::from_xy(0.0, 0.0),
            tiny_skia::Point::from_xy(0.0, h),
            vec![
                tiny_skia::GradientStop::new(0.0, argb_with_alpha(pal.bg, deck_alpha)),
                tiny_skia::GradientStop::new(1.0, argb_with_alpha(pal.bg2, deck_alpha)),
            ],
            tiny_skia::SpreadMode::Pad,
            Transform::identity(),
        ) {
            deck.shader = sh;
        }
        if let Some(r) = tiny_skia::Rect::from_xywh(0.0, 0.0, w, h) {
            pix.fill_rect(r, &deck, Transform::identity(), None);
        }

        // 24x14 pixel mosaic.
        let cw = w / COLS as f32;
        let ch = h / ROWS as f32;
        let gap = cw.min(ch) * 0.16;
        for y in 0..ROWS {
            for x in 0..COLS {
                let i = y * COLS + x;
                let mut local = (progress - self.threshold[i] * 0.55) / 0.45;
                if local <= 0.0 {
                    continue;
                }
                if local > 1.0 {
                    local = 1.0;
                }
                let dist = (((x as f32 + 0.5) / COLS as f32 - 0.5).powi(2)
                    + ((y as f32 + 0.5) / ROWS as f32 - 0.5).powi(2))
                .sqrt();
                let a = (1.0 - (dist * 2.1).min(1.0)) * 0.30 * local;
                let col = blend(pal.accent, pal.bg, self.hue[i] * 0.55);
                let alpha = (a * 255.0 * fade).round().clamp(0.0, 255.0) as u8;
                let cx = x as f32 * cw + gap;
                let cy = y as f32 * ch + gap;
                let cwid = cw - 2.0 * gap;
                let chei = ch - 2.0 * gap;
                if let Some(path) = round_rect_path(cx, cy, cwid, chei, gap) {
                    let mut p = Paint::default();
                    p.anti_alias = true;
                    p.set_color(argb_with_alpha(col, alpha));
                    pix.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), None);
                }
            }
        }

        let base = w.min(h);
        let fade_in = ((progress - 0.30) / 0.55).clamp(0.0, 1.0);
        let text_alpha = |a: f32| (255.0 * a.clamp(0.0, 1.0)).round() as u8;

        // Wordmark: always Latin, Roboto Black 0.150 * min(w, h), tracking -0.02.
        text.draw_face(
            pix,
            "R-Controlatron",
            base * 0.150,
            0xFFFFFFFF & 0x00FFFFFF | ((text_alpha(fade_in * fade) as u32) << 24),
            w * 0.5,
            h * 0.47,
            Align::Center,
            FONT_WORD,
            -0.02,
        );

        // Accent bar.
        let bar_w = (w * 0.30).min(h * 0.55);
        let bar_h = (h * 0.006).max(2.0);
        let bar_r = h * 0.006;
        if let Some(path) = round_rect_path(w * 0.5 - bar_w / 2.0, h * 0.525, bar_w, bar_h, bar_r) {
            let mut p = Paint::default();
            p.anti_alias = true;
            p.set_color(argb_with_alpha(pal.accent, text_alpha(fade_in * fade)));
            pix.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), None);
        }

        // Xoventic line.
        let line_fade = ((progress - 0.55) / 0.45).clamp(0.0, 1.0) * fade;
        let line_alpha = text_alpha(line_fade);
        if arabic {
            let col = blend(pal.accent, 0xFFFFFFFF, 0.80);
            if text.has_brush() {
                text.draw_face(
                    pix,
                    "بواسطة زوفنتيك",
                    base * 0.085,
                    (col & 0x00FFFFFF) | ((line_alpha as u32) << 24),
                    w * 0.5,
                    h * 0.635,
                    Align::Center,
                    FONT_BRUSH_AR,
                    0.0,
                );
            } else {
                text.draw_face(
                    pix,
                    "بواسطة زوفنتيك",
                    base * 0.042,
                    (col & 0x00FFFFFF) | ((line_alpha as u32) << 24),
                    w * 0.5,
                    h * 0.635,
                    Align::Center,
                    3,
                    0.0,
                );
            }
        } else {
            let col = blend(pal.accent, 0xFFFFFFFF, 0.55);
            text.draw_face(
                pix,
                "POWERED BY XOVENTIC",
                base * 0.038,
                (col & 0x00FFFFFF) | ((line_alpha as u32) << 24),
                w * 0.5,
                h * 0.640,
                Align::Center,
                FONT_MEDIUM,
                0.14,
            );
        }
    }
}

fn round_rect_path(x: f32, y: f32, w: f32, h: f32, r: f32) -> Option<tiny_skia::Path> {
    if w <= 0.0 || h <= 0.0 {
        return None;
    }
    let r = r.clamp(0.0, w.min(h) / 2.0);
    let mut pb = PathBuilder::new();
    pb.move_to(x + r, y);
    pb.line_to(x + w - r, y);
    if r > 0.0 {
        pb.cubic_to(x + w - r + r * ROUND_K, y, x + w, y + r - r * ROUND_K, x + w, y + r);
    }
    pb.line_to(x + w, y + h - r);
    if r > 0.0 {
        pb.cubic_to(x + w, y + h - r + r * ROUND_K, x + w - r + r * ROUND_K, y + h, x + w - r, y + h);
    }
    pb.line_to(x + r, y + h);
    if r > 0.0 {
        pb.cubic_to(x + r - r * ROUND_K, y + h, x, y + h - r + r * ROUND_K, x, y + h - r);
    }
    pb.line_to(x, y + r);
    if r > 0.0 {
        pb.cubic_to(x, y + r - r * ROUND_K, x + r - r * ROUND_K, y, x + r, y);
    }
    pb.close();
    pb.finish()
}
