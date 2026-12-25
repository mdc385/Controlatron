//! In-app UI: side menu drawer and the settings pages.
//!
//! Same visual language as the Java v8.1 app: gradient panels with a thin
//! accent border, rounded cards, accent section dots, switches, sliders,
//! theme rows and colour swatches. The whole UI is drawn with tiny-skia and
//! handles its own touches (one pointer, drag scrolling, sliders).

use android_activity::input::MotionAction;
use tiny_skia::{
    Color, GradientStop, LineCap, LinearGradient, Paint, PathBuilder, Pixmap, Point, Rect,
    SpreadMode, Stroke, Transform,
};

use std::time::{Duration, Instant};

use crate::art::{fill_circle, stroke_circle};
use crate::config::*;
use crate::geom::{Geometry, N_CTL};
use crate::i18n;
use crate::text::{Align, TextEngine};

const ROUND_K: f32 = 0.552_284_8;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
enum SliderField {
    UiScale,
    StickScale,
    ButtonPct,
    MenuScale,
    StickRange,
    StickFreePct,
    Deadzone,
    HapticStrength,
    HapticMs,
    TurboHz,
    IdleMinutes,
}

#[derive(Clone, PartialEq, Debug)]
pub enum Action {
    CloseMenu,
    GoMenu,
    OpenSettings(usize),
    SetTab(usize),
    Theme(usize),
    ButtonStyle(usize),
    StickStyle(i32),
    Language(usize),
    Preset(usize),
    SaveProfile(usize),
    LoadProfile(usize),
    RenameProfile(usize),
    DeleteProfile(usize),
    ConnectBt(String),
    ShareCrash,
    ShareDiag,
    ToggleTurbo(usize),
    ToggleIdleSnooze,
    ShowTutorial,
    ResetStats,
    TestHaptic,
    ToggleFloating,
    ToggleInvertX,
    ToggleInvertY,
    ResetAll,
    Pairing,
    GrantPermission,
    OpenHelp,
    CloseHelp,
    UpdateNow,
    Curve(usize),
    ReportRate(usize),
    ToggleHaptics,
    ToggleSwapFace,
    ToggleSwapSticks,
    ToggleSwapTriggers,
    ToggleKeepScreenOn,
    ToggleMenuLeft,
    ToggleSplash,
    OpenLayout,
    LayoutDone,
    LayoutReset,
    LayoutSize(i32),
    TutorialNext,
    TutorialSkip,
}

/* Must match UpdateBridge.java and src/update.rs. */
pub const UPD_IDLE: i32 = 0;
pub const UPD_CHECKING: i32 = 1;
pub const UPD_UP_TO_DATE: i32 = 2;
pub const UPD_AVAILABLE: i32 = 3;
pub const UPD_DOWNLOADING: i32 = 4;
pub const UPD_INSTALLING: i32 = 5;
pub const UPD_FAILED: i32 = 6;
pub const UPD_NEED_PERMISSION: i32 = 7;
pub const UPD_NEED_OVERLAY: i32 = 8;
pub const UPD_NEED_UNINSTALL: i32 = 9;

#[derive(Clone, PartialEq, Default)]
pub struct UpdateInfo {
    pub state: i32,
    pub version: String,
    pub progress: i32,
    pub asset: String,
    pub notes: String,
}

#[derive(Clone, Copy)]
struct RectF {
    x: f32,
    y: f32,
    w: f32,
    h: f32,
}

impl RectF {
    fn new(x: f32, y: f32, w: f32, h: f32) -> Self {
        Self { x, y, w, h }
    }
    fn contains(&self, x: f32, y: f32) -> bool {
        x >= self.x && x <= self.x + self.w && y >= self.y && y <= self.y + self.h
    }
    fn inflate(&self, d: f32) -> Self {
        Self { x: self.x - d, y: self.y - d, w: self.w + 2.0 * d, h: self.h + 2.0 * d }
    }
    fn right(&self) -> f32 {
        self.x + self.w
    }
    fn bottom(&self) -> f32 {
        self.y + self.h
    }
}

#[derive(Clone)]
enum Hit {
    Click(Action),
    Slider(SliderField, RectF),
}

#[derive(Clone)]
struct Hot {
    rect: RectF,
    hit: Hit,
}

#[derive(Clone)]
enum W {
    Rect { rect: RectF, fill: Option<u32>, border: Option<(u32, f32)>, radii: [f32; 4] },
    Text { x: f32, y: f32, size: f32, color: u32, s: String, align: Align, bold: bool },
    Circle { cx: f32, cy: f32, r: f32, fill: Option<u32>, border: Option<(u32, f32)> },
    Btn3d { rect: RectF, radius: f32, face: u32, edge: u32, depth: f32 },
    XIcon { cx: f32, cy: f32, size: f32, color: u32, width: f32 },
    Chevron { cx: f32, cy: f32, size: f32, color: u32, width: f32, dir: i8 },
    GradCircle { cx: f32, cy: f32, r: f32, c1: u32, c2: u32, ring: u32, ring_w: f32 },
    Line { x1: f32, y1: f32, x2: f32, y2: f32, color: u32, width: f32 },
    Switch { x: f32, y: f32, w: f32, h: f32, on: bool, accent: u32, panel: u32, text: u32 },
    Slider { track: RectF, ratio: f32, accent: u32, panel: u32 },
    Check { cx: f32, cy: f32, size: f32, color: u32 },
    Icon { kind: IconKind, cx: f32, cy: f32, size: f32, color: u32, width: f32 },
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum IconKind {
    Pad,
    Look,
    Feel,
    System,
    Settings,
    Pair,
    Update,
    Vibrate,
    Moon,
    Help,
}

/// Optional leading mark on a settings row: a yellow alert badge, a live
/// spinner ring or a vector icon.
#[derive(Clone, Copy)]
enum Lead {
    Badge,
    Spinner,
    Icon(IconKind),
}

/// A 3D button from the cached content: its face geometry plus the label or
/// icon widgets drawn on top of it. Used to draw the pressed-down animation.
#[derive(Clone)]
struct BtnFace {
    rect: RectF,
    radius: f32,
    face: u32,
    edge: u32,
    depth: f32,
    parts: Vec<W>,
}

/// Slide-down / pop-up animation for the 3D button under the finger.
/// `value` goes 0 (up) to 1 (fully pressed).
#[derive(Clone, Copy)]
struct PressAnim {
    btn: usize,
    rect: RectF,
    start: Instant,
    from: f32,
    to: f32,
    dur: Duration,
    /// Pop-up easing: goes a little past the resting point and settles back.
    overshoot: bool,
    /// Press direction on each axis (-1..1): the face tilts toward the finger.
    dir: [f32; 2],
}

impl PressAnim {
    fn value(&self) -> f32 {
        let t = (self.start.elapsed().as_secs_f32() / self.dur.as_secs_f32().max(0.001)).clamp(0.0, 1.0);
        let e = if self.overshoot {
            // ease-out-back: fast return with a small bounce.
            let c1 = 1.70158f32;
            let c3 = c1 + 1.0;
            let u = t - 1.0;
            1.0 + c3 * u * u * u + c1 * u * u
        } else {
            // ease-out-cubic: fast sink, soft stop.
            let u = 1.0 - t;
            1.0 - u * u * u
        };
        self.from + (self.to - self.from) * e
    }
    fn done(&self) -> bool {
        self.start.elapsed() >= self.dur
    }
}

// ---- path and paint helpers -------------------------------------------------

fn round_rect_path(x: f32, y: f32, w: f32, h: f32, radii: [f32; 4]) -> Option<tiny_skia::Path> {
    if w <= 0.0 || h <= 0.0 {
        return None;
    }
    let max_r = (w.min(h) / 2.0).max(0.0);
    let tl = radii[0].clamp(0.0, max_r);
    let tr = radii[1].clamp(0.0, max_r);
    let br = radii[2].clamp(0.0, max_r);
    let bl = radii[3].clamp(0.0, max_r);
    let mut pb = PathBuilder::new();
    pb.move_to(x + tl, y);
    pb.line_to(x + w - tr, y);
    if tr > 0.0 {
        pb.cubic_to(
            x + w - tr + tr * ROUND_K,
            y,
            x + w,
            y + tr - tr * ROUND_K,
            x + w,
            y + tr,
        );
    }
    pb.line_to(x + w, y + h - br);
    if br > 0.0 {
        pb.cubic_to(
            x + w,
            y + h - br + br * ROUND_K,
            x + w - br + br * ROUND_K,
            y + h,
            x + w - br,
            y + h,
        );
    }
    pb.line_to(x + bl, y + h);
    if bl > 0.0 {
        pb.cubic_to(
            x + bl - bl * ROUND_K,
            y + h,
            x,
            y + h - bl + bl * ROUND_K,
            x,
            y + h - bl,
        );
    }
    pb.line_to(x, y + tl);
    if tl > 0.0 {
        pb.cubic_to(x, y + tl - tl * ROUND_K, x + tl - tl * ROUND_K, y, x + tl, y);
    }
    pb.close();
    pb.finish()
}

fn fill_round(pix: &mut Pixmap, rect: RectF, radii: [f32; 4], color: u32) {
    if let Some(path) = round_rect_path(rect.x, rect.y, rect.w, rect.h, radii) {
        let mut p = Paint::default();
        p.anti_alias = true;
        p.set_color(argb(color));
        pix.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), None);
    }
}

fn stroke_round(pix: &mut Pixmap, rect: RectF, radii: [f32; 4], color: u32, width: f32) {
    if let Some(path) = round_rect_path(rect.x, rect.y, rect.w, rect.h, radii) {
        let mut p = Paint::default();
        p.anti_alias = true;
        p.set_color(argb(color));
        let stroke = Stroke { width, line_cap: LineCap::Butt, ..Default::default() };
        pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
    }
}

fn fill_circle_color(pix: &mut Pixmap, cx: f32, cy: f32, r: f32, color: u32) {
    let mut p = Paint::default();
    p.anti_alias = true;
    p.set_color(argb(color));
    fill_circle(pix, cx, cy, r, &p);
}

fn stroke_circle_color(pix: &mut Pixmap, cx: f32, cy: f32, r: f32, color: u32, width: f32) {
    let mut p = Paint::default();
    p.anti_alias = true;
    p.set_color(argb(color));
    stroke_circle(pix, cx, cy, r, &p, width);
}

/// Strokes an arc around (cx, cy) from angle a0 (radians) through sweep.
fn stroke_arc(
    pix: &mut Pixmap,
    cx: f32,
    cy: f32,
    r: f32,
    a0: f32,
    sweep: f32,
    color: u32,
    width: f32,
) {
    let steps = ((sweep.abs() / std::f32::consts::TAU) * 40.0).ceil().max(6.0) as usize;
    let mut pb = PathBuilder::new();
    for i in 0..=steps {
        let a = a0 + sweep * i as f32 / steps as f32;
        let x = cx + r * a.cos();
        let y = cy + r * a.sin();
        if i == 0 {
            pb.move_to(x, y);
        } else {
            pb.line_to(x, y);
        }
    }
    if let Some(path) = pb.finish() {
        let mut p = Paint::default();
        p.anti_alias = true;
        p.set_color(argb(color));
        let stroke = Stroke {
            width,
            line_cap: LineCap::Round,
            line_join: tiny_skia::LineJoin::Round,
            ..Default::default()
        };
        pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
    }
}

/// D2 icon set artwork (res/drawable-nodpi/d2_*.png), the same icons the
/// Java app draws. Decoded once and kept for the life of the process.
fn d2_icon(kind: IconKind) -> Option<&'static Pixmap> {
    use std::sync::OnceLock;
    static D2: OnceLock<Vec<Option<Pixmap>>> = OnceLock::new();
    let all = D2.get_or_init(|| {
        let bytes: [&[u8]; 10] = [
            include_bytes!("../../../res/drawable-nodpi/d2_pad.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_look.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_feel.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_system.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_settings.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_pair.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_update.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_vibrate.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_moon.png"),
            include_bytes!("../../../res/drawable-nodpi/d2_help.png"),
        ];
        bytes.iter().map(|b| Pixmap::decode_png(b).ok()).collect()
    });
    let idx = match kind {
        IconKind::Pad => 0,
        IconKind::Look => 1,
        IconKind::Feel => 2,
        IconKind::System => 3,
        IconKind::Settings => 4,
        IconKind::Pair => 5,
        IconKind::Update => 6,
        IconKind::Vibrate => 7,
        IconKind::Moon => 8,
        IconKind::Help => 9,
    };
    all.get(idx).and_then(|o| o.as_ref())
}

/// Small icons: D2 icon set bitmaps when decoded, otherwise the built-in
/// vector fallback in the theme colour.
fn draw_icon(pix: &mut Pixmap, kind: IconKind, cx: f32, cy: f32, size: f32, color: u32, width: f32) {
    if let Some(bmp) = d2_icon(kind) {
        crate::art::draw_bitmap(pix, bmp, cx, cy, size * 1.12, tiny_skia::FilterQuality::Bilinear, 1.0);
        return;
    }
    let s = size * 0.5;
    let stroke = |pix: &mut Pixmap, pb: PathBuilder| {
        if let Some(path) = pb.finish() {
            let mut p = Paint::default();
            p.anti_alias = true;
            p.set_color(argb(color));
            let st = Stroke {
                width,
                line_cap: LineCap::Round,
                line_join: tiny_skia::LineJoin::Round,
                ..Default::default()
            };
            pix.stroke_path(&path, &p, &st, Transform::identity(), None);
        }
    };
    match kind {
        IconKind::Pad => {
            let body = RectF::new(cx - s, cy - s * 0.66, s * 2.0, s * 1.34);
            if let Some(path) = round_rect_path(body.x, body.y, body.w, body.h, [s * 0.55; 4]) {
                let mut p = Paint::default();
                p.anti_alias = true;
                p.set_color(argb(color));
                let st = Stroke { width, line_cap: LineCap::Round, ..Default::default() };
                pix.stroke_path(&path, &p, &st, Transform::identity(), None);
            }
            let mut pb = PathBuilder::new();
            pb.move_to(cx - s * 0.46, cy);
            pb.line_to(cx - s * 0.14, cy);
            pb.move_to(cx - s * 0.30, cy - s * 0.16);
            pb.line_to(cx - s * 0.30, cy + s * 0.16);
            stroke(pix, pb);
            fill_circle_color(pix, cx + s * 0.24, cy - s * 0.10, width * 0.85, color);
            fill_circle_color(pix, cx + s * 0.44, cy + s * 0.10, width * 0.85, color);
        }
        IconKind::Look => {
            stroke_circle_color(pix, cx, cy, s * 0.82, color, width);
            fill_circle_color(pix, cx, cy, s * 0.26, color);
            fill_circle_color(pix, cx - s * 0.36, cy - s * 0.36, width * 0.8, color);
            fill_circle_color(pix, cx + s * 0.42, cy - s * 0.30, width * 0.8, color);
        }
        IconKind::Feel => {
            let mut pb = PathBuilder::new();
            for (k, xo) in [(-0.36f32, -0.22f32), (0.0, 0.28), (0.36, -0.06)] {
                pb.move_to(cx - s * 0.78, cy + s * k);
                pb.line_to(cx + s * 0.78, cy + s * k);
                let _ = xo;
            }
            stroke(pix, pb);
            for (k, xo) in [(-0.36f32, -0.22f32), (0.0, 0.28), (0.36, -0.06)] {
                fill_circle_color(pix, cx + s * xo, cy + s * k, s * 0.16, color);
            }
        }
        IconKind::System | IconKind::Settings => {
            let mut pb = PathBuilder::new();
            for i in 0..8 {
                let a = i as f32 * std::f32::consts::FRAC_PI_4;
                pb.move_to(cx + a.cos() * s * 0.42, cy + a.sin() * s * 0.42);
                pb.line_to(cx + a.cos() * s * 0.80, cy + a.sin() * s * 0.80);
            }
            stroke(pix, pb);
            stroke_circle_color(pix, cx, cy, s * 0.34, color, width);
            fill_circle_color(pix, cx, cy, s * 0.12, color);
        }
        IconKind::Pair => {
            let mut pb = PathBuilder::new();
            pb.move_to(cx, cy - s * 0.86);
            pb.line_to(cx, cy + s * 0.86);
            pb.move_to(cx, cy - s * 0.86);
            pb.line_to(cx + s * 0.50, cy - s * 0.42);
            pb.line_to(cx - s * 0.34, cy);
            pb.line_to(cx + s * 0.50, cy + s * 0.42);
            pb.line_to(cx, cy + s * 0.86);
            stroke(pix, pb);
        }
        IconKind::Update => {
            let mut pb = PathBuilder::new();
            pb.move_to(cx, cy - s * 0.86);
            pb.line_to(cx, cy + s * 0.34);
            pb.move_to(cx - s * 0.42, cy - s * 0.10);
            pb.line_to(cx, cy + s * 0.34);
            pb.line_to(cx + s * 0.42, cy - s * 0.10);
            pb.move_to(cx - s * 0.78, cy + s * 0.72);
            pb.line_to(cx + s * 0.78, cy + s * 0.72);
            stroke(pix, pb);
        }
        IconKind::Vibrate => {
            let body = RectF::new(cx - s * 0.26, cy - s * 0.62, s * 0.52, s * 1.24);
            if let Some(path) = round_rect_path(body.x, body.y, body.w, body.h, [s * 0.16; 4]) {
                let mut p = Paint::default();
                p.anti_alias = true;
                p.set_color(argb(color));
                let st = Stroke { width, line_cap: LineCap::Round, ..Default::default() };
                pix.stroke_path(&path, &p, &st, Transform::identity(), None);
            }
            stroke_arc(pix, cx, cy, s * 0.58, -0.9, 1.8, color, width);
            stroke_arc(pix, cx, cy, s * 0.58, std::f32::consts::PI - 0.9, 1.8, color, width);
        }
        IconKind::Moon => {
            stroke_arc(pix, cx, cy, s * 0.54, 0.55, 5.18, color, width * 1.55);
            stroke_arc(pix, cx, cy, s * 0.86, 0.2, 0.8, color, width * 0.8);
        }
        IconKind::Help => {
            stroke_circle_color(pix, cx, cy, s * 0.84, color, width);
            let mut pb = PathBuilder::new();
            pb.move_to(cx, cy - s * 0.12);
            pb.line_to(cx, cy + s * 0.34);
            stroke(pix, pb);
            fill_circle_color(pix, cx, cy - s * 0.40, width * 0.95, color);
        }
    }
}

/// Spinning loading ring drawn with the theme accent colour.
fn draw_spinner(pix: &mut Pixmap, cx: f32, cy: f32, r: f32, pal: &Palette, dp: f32) {
    let track = if pal.light_panel() {
        0x22000000u32
    } else {
        0x33FFFFFFu32
    };
    stroke_circle_color(pix, cx, cy, r, track, (2.6 * dp).max(2.0));
    let t = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map_or(0.0, |d| d.as_secs_f32());
    let a0 = (t * 4.6) % std::f32::consts::TAU;
    stroke_arc(
        pix,
        cx,
        cy,
        r,
        a0,
        std::f32::consts::TAU * 0.70,
        pal.accent,
        (2.8 * dp).max(2.2),
    );
}

/// Gradient face of a 3D button. `mask` limits the fill to the content area
/// when the pressed animation is drawn on top of the cached buffer.
fn draw_btn_face(
    pix: &mut Pixmap,
    rect: RectF,
    radii: [f32; 4],
    face: u32,
    mask: Option<&tiny_skia::Mask>,
) {
    if let Some(path) = round_rect_path(rect.x, rect.y, rect.w, rect.h, radii) {
        let mut p = Paint::default();
        p.anti_alias = true;
        if let Some(sh) = LinearGradient::new(
            Point::from_xy(rect.x, rect.y),
            Point::from_xy(rect.x, rect.y + rect.h),
            vec![
                GradientStop::new(0.0, argb(blend(face, 0xFFFFFFFF, 0.14))),
                GradientStop::new(0.45, argb(face)),
                GradientStop::new(1.0, argb(blend(face, 0xFF000000, 0.08))),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            p.shader = sh;
        }
        pix.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), mask);
    }
}

fn b_edge(accent: u32) -> u32 {
    blend(accent, 0xFF000000, 0.38)
}

fn edge_neutral(pal: &Palette) -> u32 {
    if pal.light_panel() {
        blend(pal.panel, 0xFF000000, 0.22)
    } else {
        blend(pal.panel, 0xFF000000, 0.42)
    }
}

fn clip_mask(pix: &Pixmap, clip: RectF) -> Option<tiny_skia::Mask> {
    let mut m = tiny_skia::Mask::new(pix.width(), pix.height())?;
    let r = Rect::from_xywh(clip.x, clip.y, clip.w, clip.h)?;
    m.fill_path(&PathBuilder::from_rect(r), tiny_skia::FillRule::Winding, true, Transform::identity());
    Some(m)
}

/// Moves a label or icon widget by (dx, dy) for the pressed button redraw.
fn shift_part(w: &W, dx: f32, dy: f32) -> Option<W> {
    Some(match w {
        W::Text { x, y, size, color, s, align, bold } => W::Text {
            x: x + dx,
            y: y + dy,
            size: *size,
            color: *color,
            s: s.clone(),
            align: *align,
            bold: *bold,
        },
        W::XIcon { cx, cy, size, color, width } => W::XIcon {
            cx: cx + dx,
            cy: cy + dy,
            size: *size,
            color: *color,
            width: *width,
        },
        W::Chevron { cx, cy, size, color, width, dir } => W::Chevron {
            cx: cx + dx,
            cy: cy + dy,
            size: *size,
            color: *color,
            width: *width,
            dir: *dir,
        },
        W::Circle { cx, cy, r, fill, border } => W::Circle {
            cx: cx + dx,
            cy: cy + dy,
            r: *r,
            fill: *fill,
            border: *border,
        },
        W::Switch { x, y, w, h, on, accent, panel, text } => W::Switch {
            x: x + dx,
            y: y + dy,
            w: *w,
            h: *h,
            on: *on,
            accent: *accent,
            panel: *panel,
            text: *text,
        },
        W::Icon { kind, cx, cy, size, color, width } => W::Icon {
            kind: *kind,
            cx: cx + dx,
            cy: cy + dy,
            size: *size,
            color: *color,
            width: *width,
        },
        _ => return None,
    })
}

fn draw_widget(pix: &mut Pixmap, w: &W, text: &TextEngine, rtl: bool) {
    match w {
        W::Rect { rect, fill, border, radii } => {
            if let Some(c) = fill {
                fill_round(pix, *rect, *radii, *c);
            }
            if let Some((c, bw)) = border {
                stroke_round(pix, *rect, *radii, *c, *bw);
            }
        }
        W::Text { x, y, size, color, s, align, bold } => {
            text.draw(pix, s, *size, *color, *x, *y, *align, rtl, *bold);
        }
        W::Circle { cx, cy, r, fill, border } => {
            if let Some(c) = fill {
                fill_circle_color(pix, *cx, *cy, *r, *c);
            }
            if let Some((c, bw)) = border {
                stroke_circle_color(pix, *cx, *cy, *r, *c, *bw);
            }
        }
        W::Btn3d { rect, radius, face, edge, depth } => {
            let r = (*radius).min(rect.w.min(rect.h) / 2.0);
            let lip = RectF::new(rect.x, rect.y + *depth, rect.w, rect.h);
            fill_round(pix, lip, [r, r, r, r], *edge);
            draw_btn_face(pix, *rect, [r, r, r, r], *face, None);
        }
        W::Chevron { cx, cy, size, color, width, dir } => {
            let s = *size / 2.0;
            let d = if *dir >= 0 { 1.0 } else { -1.0 };
            let mut pb = PathBuilder::new();
            pb.move_to(cx - s * d, cy - s);
            pb.line_to(cx + s * d, *cy);
            pb.line_to(cx - s * d, cy + s);
            if let Some(path) = pb.finish() {
                let mut p = Paint::default();
                p.anti_alias = true;
                p.set_color(argb(*color));
                let stroke = Stroke {
                    width: *width,
                    line_cap: LineCap::Round,
                    line_join: tiny_skia::LineJoin::Round,
                    ..Default::default()
                };
                pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
            }
        }
        W::XIcon { cx, cy, size, color, width } => {
            let s = *size / 2.0;
            for (dx0, dy0, dx1, dy1) in [(-s, -s, s, s), (-s, s, s, -s)] {
                let mut pb = PathBuilder::new();
                pb.move_to(cx + dx0, cy + dy0);
                pb.line_to(cx + dx1, cy + dy1);
                if let Some(path) = pb.finish() {
                    let mut p = Paint::default();
                    p.anti_alias = true;
                    p.set_color(argb(*color));
                    let stroke = Stroke {
                        width: *width,
                        line_cap: LineCap::Round,
                        ..Default::default()
                    };
                    pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
                }
            }
        }
        W::GradCircle { cx, cy, r, c1, c2, ring, ring_w } => {
            let mut p = Paint::default();
            p.anti_alias = true;
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(cx - r, cy - r),
                Point::from_xy(cx + r, cy + r),
                vec![GradientStop::new(0.0, argb(*c1)), GradientStop::new(1.0, argb(*c2))],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                p.shader = sh;
            }
            fill_circle(pix, *cx, *cy, *r, &p);
            if *ring_w > 0.0 {
                stroke_circle_color(pix, *cx, *cy, *r, *ring, *ring_w);
            }
        }
        W::Line { x1, y1, x2, y2, color, width } => {
            let mut pb = PathBuilder::new();
            pb.move_to(*x1, *y1);
            pb.line_to(*x2, *y2);
            if let Some(path) = pb.finish() {
                let mut p = Paint::default();
                p.anti_alias = true;
                p.set_color(argb(*color));
                let stroke = Stroke { width: *width, line_cap: LineCap::Butt, ..Default::default() };
                pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
            }
        }
        W::Switch { x, y, w: sw, h: sh, on, accent, panel, text: tcol } => {
            let track = RectF::new(*x, *y, *sw, *sh);
            let rad = sh / 2.0;
            if *on {
                fill_round(pix, track, [rad, rad, rad, rad], *accent);
            } else {
                fill_round(pix, track, [rad, rad, rad, rad], blend(*panel, 0xFFFFFFFF, 0.16));
            }
            let tr = sh / 2.0 - 3.2;
            let cx = if *on { x + sw - sh / 2.0 } else { x + sh / 2.0 };
            let cy = y + sh / 2.0;
            if *on {
                fill_circle_color(pix, cx, cy + 1.0, tr + 0.8, 0x33000000);
                fill_circle_color(pix, cx, cy, tr, 0xFFFFFFFF);
            } else {
                fill_circle_color(pix, cx, cy, tr, blend(*tcol, *panel, 0.45));
            }
        }
        W::Slider { track, ratio, accent, panel } => {
            let r = track.h / 2.0;
            fill_round(pix, *track, [r, r, r, r], blend(*panel, 0xFFFFFFFF, 0.20));
            let thumb_r = track.h * 2.25;
            let cx = if rtl {
                track.x + track.w * (1.0 - ratio)
            } else {
                track.x + track.w * ratio
            };
            let (px0, px1) = if rtl {
                (cx, track.x + track.w)
            } else {
                (track.x, cx)
            };
            if px1 > px0 {
                fill_round(
                    pix,
                    RectF::new(px0, track.y, px1 - px0, track.h),
                    [r, r, r, r],
                    *accent,
                );
            }
            let cy = track.y + track.h / 2.0;
            fill_circle_color(pix, cx, cy + thumb_r * 0.22, thumb_r, 0x44000000);
            fill_circle_color(pix, cx, cy, thumb_r, 0xFFFFFFFF);
            stroke_circle_color(pix, cx, cy, thumb_r - 1.0, *accent, (track.h * 0.20).max(2.0));
            fill_circle_color(pix, cx, cy, thumb_r * 0.28, *accent);
        }
        W::Check { cx, cy, size, color } => {
            let s = *size;
            let mut pb = PathBuilder::new();
            pb.move_to(cx - s * 0.42, cy + s * 0.02);
            pb.line_to(cx - s * 0.10, cy + s * 0.32);
            pb.line_to(cx + s * 0.44, cy - s * 0.30);
            if let Some(path) = pb.finish() {
                let mut p = Paint::default();
                p.anti_alias = true;
                p.set_color(argb(*color));
                let stroke = Stroke {
                    width: s * 0.16,
                    line_cap: LineCap::Round,
                    line_join: tiny_skia::LineJoin::Round,
                    ..Default::default()
                };
                pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
            }
        }
        W::Icon { kind, cx, cy, size, color, width } => {
            draw_icon(pix, *kind, *cx, *cy, *size, *color, *width);
        }
    }
}

/// Premultiplied alpha blit of `src` onto `dst` at (dx, dy), clipped to a
/// screen rectangle. Used for scrolling content rendered off-screen.
fn blit(dst: &mut Pixmap, src: &Pixmap, dx: i32, dy: i32, clip: (i32, i32, i32, i32)) {
    let (cx0, cy0, cx1, cy1) = clip;
    let sw = src.width() as i32;
    let sh = src.height() as i32;
    let dw = dst.width() as i32;
    let dh = dst.height() as i32;
    // Source range that lands both inside the clip rect and inside the frame.
    let sx0 = (cx0 - dx).max(-dx).max(0);
    let sx1 = (cx1 - dx).min(dw - dx).min(sw);
    let sy0 = (cy0 - dy).max(-dy).max(0);
    let sy1 = (cy1 - dy).min(dh - dy).min(sh);
    if sx0 >= sx1 || sy0 >= sy1 {
        return;
    }
    let sdata = src.data();
    let ddata = dst.data_mut();
    let sw_us = sw as usize;
    let dw_us = dw as usize;
    let row_px = (sx1 - sx0) as usize;
    for sy in sy0..sy1 {
        let ty = sy + dy;
        let si = ((sy as usize) * sw_us + sx0 as usize) * 4;
        let di = ((ty as usize) * dw_us + (sx0 + dx) as usize) * 4;
        let srow = &sdata[si..si + row_px * 4];
        let drow = &mut ddata[di..di + row_px * 4];
        // Fast 32-bit walk: skip transparent source pixels, copy opaque ones
        // and blend only the anti-aliased edge pixels.
        for (sp, dp) in srow.chunks_exact(4).zip(drow.chunks_exact_mut(4)) {
            let sa = sp[3];
            if sa == 0 {
                continue;
            }
            if sa == 255 {
                dp.copy_from_slice(sp);
            } else {
                let inv = 255 - sa as u32;
                for k in 0..4 {
                    let v = sp[k] as u32 + (dp[k] as u32 * inv + 127) / 255;
                    dp[k] = v.min(255) as u8;
                }
            }
        }
    }
}

// ---- layout builder ---------------------------------------------------------

struct B<'a> {
    x: f32,
    cw: f32,
    d: f32,
    rtl: bool,
    lang: usize,
    pal: Palette,
    text: &'a TextEngine,
    cfg: &'a Config,
    devices: &'a [String; 5],
    names: &'a [String; 5],
    bt_devices: &'a [(String, String)],
    conn_state: i32,
    host: &'a str,
    conn_sent: i32,
    conn_failed: i32,
    conn_latency: i32,
    conn_link_secs: i64,
    conn_reconnects: i32,
    upd: UpdateInfo,
    /// Spinner centre and radius in content coordinates (set by the update row).
    spinner: Option<(f32, f32, f32)>,
    y: f32,
    ws: Vec<W>,
    hits: Vec<Hot>,
}

fn slider_spec(field: SliderField) -> (i32, i32, i32) {
    match field {
        SliderField::UiScale => (60, 160, 5),
        SliderField::StickScale => (60, 160, 5),
        SliderField::ButtonPct => (60, 160, 5),
        SliderField::MenuScale => (60, 160, 5),
        SliderField::StickRange => (60, 150, 5),
        SliderField::StickFreePct => (0, 40, 2),
        SliderField::Deadzone => (0, 30, 1),
        SliderField::HapticStrength => (20, 100, 10),
        SliderField::HapticMs => (5, 60, 5),
        SliderField::TurboHz => (2, 20, 1),
        SliderField::IdleMinutes => (1, 30, 1),
    }
}

fn slider_value(cfg: &Config, field: SliderField) -> i32 {
    match field {
        SliderField::UiScale => cfg.ui_scale_pct,
        SliderField::StickScale => cfg.stick_scale_pct,
        SliderField::ButtonPct => cfg.button_pct,
        SliderField::MenuScale => cfg.menu_scale_pct,
        SliderField::StickRange => cfg.stick_range_pct,
        SliderField::StickFreePct => cfg.stick_free_pct,
        SliderField::Deadzone => cfg.deadzone_pct,
        SliderField::HapticStrength => cfg.haptic_pct,
        SliderField::HapticMs => cfg.haptic_ms,
        SliderField::TurboHz => cfg.turbo_hz,
        SliderField::IdleMinutes => cfg.idle_minutes,
    }
}

fn slider_apply(cfg: &mut Config, field: SliderField, v: i32) {
    match field {
        SliderField::UiScale => cfg.ui_scale_pct = v,
        SliderField::StickScale => cfg.stick_scale_pct = v,
        SliderField::ButtonPct => cfg.button_pct = v,
        SliderField::MenuScale => cfg.menu_scale_pct = v,
        SliderField::StickRange => cfg.stick_range_pct = v,
        SliderField::StickFreePct => {
            cfg.stick_free_pct = v;
            cfg.stick_free = v > 0;
        }
        SliderField::Deadzone => cfg.deadzone_pct = v,
        SliderField::HapticStrength => cfg.haptic_pct = v,
        SliderField::HapticMs => cfg.haptic_ms = v,
        SliderField::TurboHz => cfg.turbo_hz = v,
        SliderField::IdleMinutes => cfg.idle_minutes = v,
    }
}

impl<'a> B<'a> {
    fn dp(&self, v: f32) -> f32 {
        v * self.d
    }

    fn t(&self, en: &'static str, ar: &'static str) -> String {
        i18n::tr(self.lang, en, ar).to_string()
    }

    fn theme_name(&self, idx: usize) -> String {
        let names = i18n::theme_names(self.lang);
        names[idx.min(names.len() - 1)].to_string()
    }

    fn button_style_name(&self, idx: usize) -> String {
        i18n::button_style_name(self.lang, idx).to_string()
    }

    fn measure(&self, s: &str, size: f32, bold: bool) -> f32 {
        self.text.measure(s, size, self.rtl, bold)
    }

    fn text_at(&mut self, x: f32, y: f32, size: f32, color: u32, s: String, align: Align, bold: bool) {
        self.ws.push(W::Text { x, y, size, color, s, align, bold });
    }

    fn divider_color(&self) -> u32 {
        if self.pal.light_panel() { 0x1A000000 } else { 0x1AFFFFFF }
    }

    /// Faces and lips for the 3D buttons (Duolingo style).
    fn accent_face(&self) -> u32 {
        self.pal.accent
    }
    fn accent_edge(&self) -> u32 {
        blend(self.pal.accent, 0xFF000000, 0.38)
    }
    fn neutral_face(&self) -> u32 {
        if self.pal.light_panel() {
            blend(self.pal.panel, 0xFF000000, 0.06)
        } else {
            blend(self.pal.panel, 0xFFFFFFFF, 0.16)
        }
    }
    fn neutral_edge(&self) -> u32 {
        if self.pal.light_panel() {
            blend(self.pal.panel, 0xFF000000, 0.22)
        } else {
            blend(self.pal.panel, 0xFF000000, 0.42)
        }
    }

    fn card_begin(&mut self) -> (usize, f32) {
        (self.ws.len(), self.y)
    }

    fn card_end(&mut self, start: usize, top: f32) {
        let h = self.y - top;
        if h <= 0.0 {
            return;
        }
        let r = self.dp(16.0);
        let rect = RectF::new(self.x, top, self.cw, h);
        self.ws.insert(
            start,
            W::Rect {
                rect,
                fill: Some(self.pal.surface()),
                border: None,
                radii: [r, r, r, r],
            },
        );
    }

    fn section(&mut self, title: &str) {
        self.y += self.dp(18.0);
        let size = self.dp(13.5);
        let cy = self.y + size * 0.45 + self.dp(1.0);
        let dot_r = self.dp(3.5);
        if self.rtl {
            let dot_cx = self.x + self.cw - self.dp(4.0);
            self.ws.push(W::Circle {
                cx: dot_cx,
                cy,
                r: dot_r,
                fill: Some(self.pal.accent),
                border: None,
            });
            self.text_at(
                self.x + self.cw - self.dp(15.0),
                cy + size * 0.36,
                size,
                self.pal.label_text(),
                title.to_string(),
                Align::Right,
                true,
            );
        } else {
            let dot_cx = self.x + self.dp(4.0);
            self.ws.push(W::Circle {
                cx: dot_cx,
                cy,
                r: dot_r,
                fill: Some(self.pal.accent),
                border: None,
            });
            self.text_at(
                self.x + self.dp(15.0),
                cy + size * 0.36,
                size,
                self.pal.label_text(),
                title.to_string(),
                Align::Left,
                true,
            );
        }
        self.y += size + self.dp(12.0);
    }

    fn hint(&mut self, s: &str) {
        let size = self.dp(11.5);
        let maxw = self.cw - self.dp(6.0);
        let color = self.pal.quiet_text();
        let lines = wrap_text(self.text, s, size, self.rtl, i18n::is_zh(self.lang), maxw);
        for line in lines {
            let base = self.y + size * 0.92;
            if self.rtl {
                self.text_at(self.x + self.cw - self.dp(3.0), base, size, color, line, Align::Right, false);
            } else {
                self.text_at(self.x + self.dp(3.0), base, size, color, line, Align::Left, false);
            }
            self.y += size * 1.55;
        }
        self.y += self.dp(8.0);
    }

    /// Raised 3D tile for a clickable settings row; tiles replace dividers.
    /// `lead` draws a yellow alert badge, a live spinner or an icon on the
    /// starting side of the label.
    fn nav_row(
        &mut self,
        label: &str,
        value: &str,
        action: Action,
        _first: bool,
        chevron: bool,
        lead: Option<Lead>,
    ) {
        let h = self.dp(58.0);
        let depth = self.dp(2.5);
        let top = self.y;
        let face = RectF::new(
            self.x + self.dp(6.0),
            top + self.dp(4.0),
            self.cw - self.dp(12.0),
            h - self.dp(8.0) - depth,
        );
        self.ws.push(W::Btn3d {
            rect: face,
            radius: self.dp(13.0),
            face: self.neutral_face(),
            edge: self.neutral_edge(),
            depth,
        });
        let left = face.x + self.dp(16.0);
        let right = face.x + face.w - self.dp(16.0);
        let cy = face.y + face.h / 2.0;
        let size = self.dp(15.0);
        let base = cy + size * 0.35;
        let label_color = self.pal.label_text();
        let value_color = self.pal.accent;
        let chev_w = if chevron { self.dp(16.0) } else { 0.0 };
        let chev_half = self.dp(4.5);
        let chev_col = blend(self.pal.text, self.pal.bg, 0.45);
        let chev_width = self.dp(2.0);
        let lead_w = if lead.is_some() { self.dp(26.0) } else { 0.0 };
        if let Some(mark) = lead {
            let cx = if self.rtl { right - self.dp(9.0) } else { left + self.dp(9.0) };
            match mark {
                Lead::Badge => {
                    let r = self.dp(10.0);
                    self.ws.push(W::Circle {
                        cx,
                        cy,
                        r,
                        fill: Some(0xFFFFC21A),
                        border: Some((blend(0xFFFFC21A, 0xFF000000, 0.28), self.dp(1.2))),
                    });
                    let es = self.dp(13.5);
                    self.text_at(cx, cy + es * 0.36, es, 0xFF1B1200, "!".to_string(), Align::Center, true);
                }
                Lead::Spinner => {
                    self.spinner = Some((cx, cy, self.dp(9.5)));
                }
                Lead::Icon(kind) => {
                    self.ws.push(W::Icon {
                        kind,
                        cx,
                        cy,
                        size: self.dp(17.0),
                        color: label_color,
                        width: self.dp(1.9),
                    });
                }
            }
        }
        if self.rtl {
            self.text_at(
                right - lead_w,
                base,
                size,
                label_color,
                label.to_string(),
                Align::Right,
                false,
            );
            if chevron {
                self.ws.push(W::Chevron {
                    cx: left + chev_half,
                    cy,
                    size: self.dp(7.5),
                    color: chev_col,
                    width: chev_width,
                    dir: -1,
                });
            }
            self.text_at(
                left + chev_w,
                base,
                self.dp(14.0),
                value_color,
                value.to_string(),
                Align::Left,
                false,
            );
        } else {
            self.text_at(
                left + lead_w,
                base,
                size,
                label_color,
                label.to_string(),
                Align::Left,
                false,
            );
            if chevron {
                self.ws.push(W::Chevron {
                    cx: right - chev_half,
                    cy,
                    size: self.dp(7.5),
                    color: chev_col,
                    width: chev_width,
                    dir: 1,
                });
            }
            self.text_at(
                right - chev_w,
                base,
                self.dp(14.0),
                value_color,
                value.to_string(),
                Align::Right,
                false,
            );
        }
        self.hits.push(Hot { rect: RectF::new(self.x, top, self.cw, h), hit: Hit::Click(action) });
        self.y += h;
    }


    fn info_row(&mut self, label: &str, value: &str, first: bool) {
        let h = self.dp(54.0);
        let top = self.y;
        let left = self.x + self.dp(16.0);
        let right = self.x + self.cw - self.dp(16.0);
        if !first {
            self.ws.push(W::Line {
                x1: left,
                y1: top,
                x2: right,
                y2: top,
                color: self.divider_color(),
                width: 1.5,
            });
        }
        let size = self.dp(15.0);
        let base = top + h / 2.0 + size * 0.35;
        let label_color = self.pal.label_text();
        let value_color = self.pal.quiet_text();
        if self.rtl {
            self.text_at(right, base, size, label_color, label.to_string(), Align::Right, false);
            self.text_at(left, base, self.dp(14.0), value_color, value.to_string(), Align::Left, false);
        } else {
            self.text_at(left, base, size, label_color, label.to_string(), Align::Left, false);
            self.text_at(right, base, self.dp(14.0), value_color, value.to_string(), Align::Right, false);
        }
        self.y += h;
    }

    fn toggle_row(&mut self, label: &str, on: bool, action: Action, _first: bool) {
        let h = self.dp(58.0);
        let depth = self.dp(2.5);
        let top = self.y;
        let face = RectF::new(
            self.x + self.dp(6.0),
            top + self.dp(4.0),
            self.cw - self.dp(12.0),
            h - self.dp(8.0) - depth,
        );
        self.ws.push(W::Btn3d {
            rect: face,
            radius: self.dp(13.0),
            face: self.neutral_face(),
            edge: self.neutral_edge(),
            depth,
        });
        let left = face.x + self.dp(16.0);
        let right = face.x + face.w - self.dp(16.0);
        let cy = face.y + face.h / 2.0;
        let size = self.dp(15.0);
        let base = cy + size * 0.35;
        let sw = self.dp(50.0);
        let sh = self.dp(29.0);
        let sy = cy - sh / 2.0;
        let sx = if self.rtl { left } else { right - sw };
        let label_color = self.pal.label_text();
        if self.rtl {
            self.text_at(right, base, size, label_color, label.to_string(), Align::Right, false);
        } else {
            self.text_at(left, base, size, label_color, label.to_string(), Align::Left, false);
        }
        let (panel, text, accent) = (self.pal.panel, self.pal.text, self.pal.accent);
        self.ws.push(W::Switch { x: sx, y: sy, w: sw, h: sh, on, accent, panel, text });
        self.hits.push(Hot { rect: RectF::new(self.x, top, self.cw, h), hit: Hit::Click(action) });
        self.y += h;
    }

    fn choice_row(&mut self, label: &str, options: Vec<(String, Action, bool)>, first: bool) {
        let h = self.dp(70.0);
        let depth = self.dp(4.0);
        let top = self.y;
        let left = self.x + self.dp(16.0);
        let right = self.x + self.cw - self.dp(16.0);
        if !first {
            self.ws.push(W::Line {
                x1: left,
                y1: top,
                x2: right,
                y2: top,
                color: self.divider_color(),
                width: 1.5,
            });
        }
        let size = self.dp(15.0);
        let base = top + h / 2.0 + size * 0.35;
        let label_color = self.pal.label_text();
        if self.rtl {
            self.text_at(right, base, size, label_color, label.to_string(), Align::Right, false);
        } else {
            self.text_at(left, base, size, label_color, label.to_string(), Align::Left, false);
        }
        let osize = self.dp(12.0);
        let pill_h = self.dp(32.0);
        let pad = self.dp(10.0);
        let gap = self.dp(6.0);
        let widths: Vec<f32> = options
            .iter()
            .map(|(s, _, on)| self.measure(s, osize, *on) + pad * 2.0)
            .collect();
        let total: f32 = widths.iter().sum::<f32>() + gap * (options.len().saturating_sub(1) as f32);
        if total > right - left {
            return;
        }
        let py = top + (h - pill_h - depth) / 2.0;
        let base_y = py + pill_h / 2.0 + osize * 0.35;
        if self.rtl {
            // First option sits at the right edge of the group (reading order).
            let mut cur = left + total;
            for (i, (s, act, on)) in options.iter().enumerate() {
                let w = widths[i];
                let px = cur - w;
                cur -= w + gap;
                let pill = RectF::new(px, py, w, pill_h);
                let rad = pill_h / 2.0;
                if *on {
                    self.ws.push(W::Btn3d {
                        rect: pill,
                        radius: rad,
                        face: self.accent_face(),
                        edge: self.accent_edge(),
                        depth,
                    });
                    self.text_at(
                        px + w / 2.0,
                        base_y,
                        osize,
                        self.pal.on_accent(),
                        s.clone(),
                        Align::Center,
                        true,
                    );
                } else {
                    self.ws.push(W::Btn3d {
                        rect: pill,
                        radius: rad,
                        face: self.neutral_face(),
                        edge: self.neutral_edge(),
                        depth,
                    });
                    self.text_at(px + w / 2.0, base_y, osize, label_color, s.clone(), Align::Center, false);
                }
                self.hits.push(Hot {
                    rect: RectF::new(px, top, w, h),
                    hit: Hit::Click(act.clone()),
                });
            }
        } else {
            let mut cur = right - total;
            for (i, (s, act, on)) in options.iter().enumerate() {
                let w = widths[i];
                let px = cur;
                cur += w + gap;
                let pill = RectF::new(px, py, w, pill_h);
                let rad = pill_h / 2.0;
                if *on {
                    self.ws.push(W::Btn3d {
                        rect: pill,
                        radius: rad,
                        face: self.accent_face(),
                        edge: self.accent_edge(),
                        depth,
                    });
                    self.text_at(
                        px + w / 2.0,
                        base_y,
                        osize,
                        self.pal.on_accent(),
                        s.clone(),
                        Align::Center,
                        true,
                    );
                } else {
                    self.ws.push(W::Btn3d {
                        rect: pill,
                        radius: rad,
                        face: self.neutral_face(),
                        edge: self.neutral_edge(),
                        depth,
                    });
                    self.text_at(px + w / 2.0, base_y, osize, label_color, s.clone(), Align::Center, false);
                }
                self.hits.push(Hot {
                    rect: RectF::new(px, top, w, h),
                    hit: Hit::Click(act.clone()),
                });
            }
        }
        self.y += h;
    }

    fn slider_row(&mut self, label: &str, field: SliderField, suffix: &str, first: bool) {
        let h = self.dp(78.0);
        let top = self.y;
        let left = self.x + self.dp(16.0);
        let right = self.x + self.cw - self.dp(16.0);
        if !first {
            self.ws.push(W::Line {
                x1: left,
                y1: top,
                x2: right,
                y2: top,
                color: self.divider_color(),
                width: 1.5,
            });
        }
        let (min, max, _step) = slider_spec(field);
        let value = slider_value(self.cfg, field).clamp(min, max);
        let ratio = (value - min) as f32 / (max - min).max(1) as f32;
        let size = self.dp(15.0);
        let base = top + self.dp(28.0);
        let label_color = self.pal.label_text();
        let suffix = if suffix == " ms" {
            i18n::ms_suffix(self.lang)
        } else if suffix == " min" {
            i18n::min_suffix(self.lang)
        } else {
            suffix
        };
        let value_str = format!("{value}{suffix}");
        let vsize = self.dp(13.5);
        if self.rtl {
            self.text_at(right, base, size, label_color, label.to_string(), Align::Right, false);
            self.text_at(left, base, vsize, self.pal.accent, value_str, Align::Left, true);
        } else {
            self.text_at(left, base, size, label_color, label.to_string(), Align::Left, false);
            self.text_at(right, base, vsize, self.pal.accent, value_str, Align::Right, true);
        }
        let track = RectF::new(left, top + self.dp(46.0), right - left, self.dp(4.0));
        self.ws.push(W::Slider { track, ratio, accent: self.pal.accent, panel: self.pal.panel });
        let hit_rect = RectF::new(left - self.dp(10.0), top + self.dp(8.0), right - left + self.dp(20.0), h - self.dp(10.0));
        self.hits.push(Hot { rect: hit_rect, hit: Hit::Slider(field, track) });
        self.y += h;
    }

    fn theme_rows(&mut self) {
        let (start, top) = self.card_begin();
        let row_h = self.dp(52.0);
        let accent = self.pal.accent;
        let text_col = self.pal.text;
        let panel = self.pal.panel;
        for i in 0..THEME_NAMES.len() {
            let on = self.cfg.theme.min(THEME_NAMES.len() - 1) == i;
            let ty = self.y;
            let left = self.x + self.dp(10.0);
            let right = self.x + self.cw - self.dp(10.0);
            if i > 0 {
                self.ws.push(W::Line {
                    x1: left + self.dp(6.0),
                    y1: ty,
                    x2: right - self.dp(6.0),
                    y2: ty,
                    color: self.divider_color(),
                    width: 1.5,
                });
            }
            if on {
                let hl_r = self.dp(12.0);
                let hl = RectF::new(left, ty + self.dp(3.0), right - left, row_h - self.dp(6.0));
                fill_rect_widget(&mut self.ws, hl, hl_r, blend(accent, panel, 0.88));
            }
            let r = self.dp(13.0);
            let cx = if self.rtl { right - self.dp(10.0) - r } else { left + self.dp(10.0) + r };
            let cy = ty + row_h / 2.0;
            let name = self.theme_name(i);
            let name_size = self.dp(14.5);
            // Visible theme swatch: bright accent ring, diagonal theme
            // gradient and a centre dot in the accent colour.
            self.ws.push(W::GradCircle {
                cx,
                cy,
                r,
                c1: blend(THEME_BG[i], THEME_ACCENT[i], 0.18),
                c2: THEME_ACCENT[i],
                ring: blend(THEME_ACCENT[i], 0xFFFFFFFF, 0.35),
                ring_w: self.dp(3.0),
            });
            self.ws.push(W::Circle {
                cx,
                cy,
                r: r * 0.30,
                fill: Some(if light_surface(THEME_BG[i]) { THEME_BG[i] } else { 0xFFFFFFFF }),
                border: None,
            });
            let color = blend(text_col, self.pal.bg, if on { 0.0 } else { 0.12 });
            let check_color = self.pal.accent;
            if self.rtl {
                self.text_at(
                    cx - r - self.dp(12.0),
                    cy + name_size * 0.35,
                    name_size,
                    color,
                    name,
                    Align::Right,
                    on,
                );
                if on {
                    self.ws.push(W::Check {
                        cx: left + self.dp(18.0),
                        cy,
                        size: self.dp(16.0),
                        color: check_color,
                    });
                }
            } else {
                self.text_at(
                    cx + r + self.dp(12.0),
                    cy + name_size * 0.35,
                    name_size,
                    color,
                    name,
                    Align::Left,
                    on,
                );
                if on {
                    self.ws.push(W::Check {
                        cx: right - self.dp(18.0),
                        cy,
                        size: self.dp(16.0),
                        color: check_color,
                    });
                }
            }
            self.hits.push(Hot {
                rect: RectF::new(self.x, ty, self.cw, row_h),
                hit: Hit::Click(Action::Theme(i)),
            });
            self.y += row_h;
        }
        self.card_end(start, top);
    }

    /// 2-column grid of game preset buttons inside one card.
    fn preset_grid(&mut self) {
        let (start, top) = self.card_begin();
        let pad = self.dp(12.0);
        let gap = self.dp(12.0);
        let depth = self.dp(4.0);
        let cell_w = (self.cw - 2.0 * pad - gap) / 2.0;
        let cell_h = self.dp(42.0);
        let labels = [
            self.t("Default", "افتراضي"),
            self.t("FPS", "FPS"),
            self.t("Racing", "سباق"),
            self.t("Casual", "عادي"),
            self.t("Fighting", "قتال"),
            self.t("Retro", "ريترو"),
            self.t("MOBA", "موبا"),
            self.t("Platformer", "منصات"),
        ];
        let rows = (labels.len() + 1) / 2;
        let size = self.dp(14.0);
        let rad = cell_h / 2.0;
        for (i, label) in labels.iter().enumerate() {
            let row = i / 2;
            let col = i % 2;
            let x = self.x + pad + col as f32 * (cell_w + gap);
            let y = top + pad + row as f32 * (cell_h + depth + gap);
            let rect = RectF::new(x, y, cell_w, cell_h);
            self.ws.push(W::Btn3d {
                rect,
                radius: rad,
                face: self.neutral_face(),
                edge: self.neutral_edge(),
                depth,
            });
            self.text_at(
                x + cell_w / 2.0,
                y + cell_h / 2.0 + size * 0.35,
                size,
                self.pal.label_text(),
                label.clone(),
                Align::Center,
                true,
            );
            self.hits.push(Hot {
                rect: RectF::new(x, y, cell_w, cell_h + depth).inflate(self.dp(2.0)),
                hit: Hit::Click(Action::Preset(i)),
            });
        }
        self.y = top + pad + rows as f32 * (cell_h + depth + gap) - gap + pad;
        self.card_end(start, top);
    }

    /// Three saved profile slots. Each row has one label and Save / Load pills.
    fn profile_rows(&mut self) {
        let (start, top) = self.card_begin();
        let pad = self.dp(12.0);
        let gap = self.dp(8.0);
        let depth = self.dp(4.0);
        let row_h = self.dp(52.0);
        let pill_h = self.dp(34.0);
        let pill_pad = self.dp(13.0);
        let size = self.dp(14.0);
        let osize = self.dp(12.5);
        let save_lbl = self.t("Save", "حفظ");
        let load_lbl = self.t("Load", "تحميل");
        let del_lbl = self.t("Del", "حذف");
        let sw = self.measure(&save_lbl, osize, true) + pill_pad * 2.0;
        let lw = self.measure(&load_lbl, osize, true) + pill_pad * 2.0;
        let dw = self.measure(&del_lbl, osize, true) + pill_pad * 2.0;
        let left = self.x + pad;
        let right = self.x + self.cw - pad;
        for i in 0..5usize {
            let y = top + pad + i as f32 * (row_h + gap);
            if i > 0 {
                self.ws.push(W::Line {
                    x1: left,
                    y1: y - gap / 2.0,
                    x2: right,
                    y2: y - gap / 2.0,
                    color: self.divider_color(),
                    width: 1.5,
                });
            }
            let base = y + row_h / 2.0 + size * 0.35;
            let custom = self.names[i].trim();
            let dev = self.devices[i].trim();
            let lbl = if !custom.is_empty() {
                custom.to_string()
            } else if dev.is_empty() {
                format!("{} {}", self.t("Slot", "خانة"), i + 1)
            } else {
                format!("{} {}", i + 1, dev)
            };
            let max_lbl_w = (right - left) - sw - lw - dw - gap * 3.0 - self.dp(10.0);
            let lbl = fit_label(self, lbl, size, max_lbl_w);
            let (save_x, load_x, del_x) = if self.rtl {
                (left, left + sw + gap, left + sw + gap + lw + gap)
            } else {
                (
                    right - sw,
                    right - sw - gap - lw,
                    right - sw - gap - lw - gap - dw,
                )
            };
            if self.rtl {
                self.text_at(right, base, size, self.pal.label_text(), lbl, Align::Right, false);
            } else {
                self.text_at(left, base, size, self.pal.label_text(), lbl, Align::Left, false);
            }
            let py = y + (row_h - pill_h - depth) / 2.0;
            let base_y = py + pill_h / 2.0 + osize * 0.35;
            let save_rect = RectF::new(save_x, py, sw, pill_h);
            let load_rect = RectF::new(load_x, py, lw, pill_h);
            let del_rect = RectF::new(del_x, py, dw, pill_h);
            let rad = pill_h / 2.0;
            self.ws.push(W::Btn3d {
                rect: save_rect,
                radius: rad,
                face: self.accent_face(),
                edge: self.accent_edge(),
                depth,
            });
            self.text_at(save_x + sw / 2.0, base_y, osize, self.pal.on_accent(), save_lbl.clone(), Align::Center, true);
            self.ws.push(W::Btn3d {
                rect: load_rect,
                radius: rad,
                face: self.neutral_face(),
                edge: self.neutral_edge(),
                depth,
            });
            self.text_at(load_x + lw / 2.0, base_y, osize, self.pal.label_text(), load_lbl.clone(), Align::Center, true);
            self.ws.push(W::Btn3d {
                rect: del_rect,
                radius: rad,
                face: self.neutral_face(),
                edge: self.neutral_edge(),
                depth,
            });
            self.text_at(del_x + dw / 2.0, base_y, osize, self.pal.label_text(), del_lbl.clone(), Align::Center, true);
            self.hits.push(Hot {
                rect: RectF::new(save_x, y, sw, row_h),
                hit: Hit::Click(Action::SaveProfile(i)),
            });
            self.hits.push(Hot {
                rect: RectF::new(load_x, y, lw, row_h),
                hit: Hit::Click(Action::LoadProfile(i)),
            });
            self.hits.push(Hot {
                rect: RectF::new(del_x, y, dw, row_h),
                hit: Hit::Click(Action::DeleteProfile(i)),
            });
            let lbl_x = if self.rtl { right - sw - lw - dw - gap * 3.0 - self.dp(10.0) } else { left };
            self.hits.push(Hot {
                rect: RectF::new(lbl_x, y, max_lbl_w.max(self.dp(20.0)), row_h),
                hit: Hit::Click(Action::RenameProfile(i)),
            });
        }
        self.y = top + pad + 5.0 * row_h + 4.0 * gap + pad;
        self.card_end(start, top);
    }

    /// 3x3 grid of the nine UI languages, each shown in its own name.
    fn language_grid(&mut self) {
        let (start, top) = self.card_begin();
        let pad = self.dp(12.0);
        let gap = self.dp(8.0);
        let cols = 3usize;
                let cell_w = (self.cw - 2.0 * pad - gap * (cols as f32 - 1.0)) / cols as f32;
        let cell_h = self.dp(42.0);
        let depth = self.dp(3.0);
        let face_h = cell_h - depth;
        let rows = (i18n::LANG_COUNT + cols - 1) / cols;
        let size = self.dp(13.5);
        let rad = face_h / 2.0;

        let cur = self.cfg.lang();
        for i in 0..i18n::LANG_COUNT {
            let row = i / cols;
            let col = if self.rtl { cols - 1 - (i % cols) } else { i % cols };
            let x = self.x + pad + col as f32 * (cell_w + gap);
            let y = top + pad + row as f32 * (cell_h + gap);
            let rect = RectF::new(x, y, cell_w, face_h);
            let on = i == cur;
            if on {
                self.ws.push(W::Btn3d {
                    rect,
                    radius: rad,
                    face: self.accent_face(),
                    edge: self.accent_edge(),
                    depth,
                });
            } else {
                self.ws.push(W::Btn3d {
                    rect,
                    radius: rad,
                    face: self.neutral_face(),
                    edge: self.neutral_edge(),
                    depth,
                });
            }
            let color = if on { self.pal.on_accent() } else { self.pal.label_text() };
            self.text_at(
                x + cell_w / 2.0,
                y + face_h / 2.0 + size * 0.35,
                size,
                color,
                i18n::LANG_NAMES[i].to_string(),
                Align::Center,
                on,
            );
            self.hits.push(Hot {
                rect: RectF::new(x, y, cell_w, cell_h).inflate(self.dp(2.0)),
                hit: Hit::Click(Action::Language(i)),
            });
        }
        self.y = top + pad + rows as f32 * (cell_h + gap) - gap + pad;
        self.card_end(start, top);
    }

    fn action_button(&mut self, label: &str, action: Action, primary: bool) {
        self.action_button_icon(label, action, primary, None, false);
    }

    /// 3D action button with an optional leading vector icon and a yellow
    /// alert badge (used on the menu Settings button when an update is ready).
    fn action_button_icon(
        &mut self,
        label: &str,
        action: Action,
        primary: bool,
        icon: Option<IconKind>,
        badge: bool,
    ) {
        let h = self.dp(54.0);
        let depth = self.dp(5.0);
        let rect = RectF::new(self.x, self.y + self.dp(2.0), self.cw, h);
        let rad = h / 2.0;
        if primary {
            self.ws.push(W::Btn3d {
                rect,
                radius: rad,
                face: self.accent_face(),
                edge: self.accent_edge(),
                depth,
            });
        } else {
            self.ws.push(W::Btn3d {
                rect,
                radius: rad,
                face: self.neutral_face(),
                edge: self.neutral_edge(),
                depth,
            });
        }
        let color = if primary { self.pal.on_accent() } else { self.pal.label_text() };
        let size = if primary { self.dp(15.0) } else { self.dp(14.5) };
        let cy = rect.y + h / 2.0;
        match icon {
            Some(kind) => {
                let iw = self.dp(18.0);
                let gap = self.dp(9.0);
                let tw = self.measure(label, size, true);
                let total = iw + gap + tw;
                let start = rect.x + (rect.w - total) / 2.0;
                self.ws.push(W::Icon {
                    kind,
                    cx: start + iw / 2.0,
                    cy,
                    size: iw,
                    color,
                    width: self.dp(1.9),
                });
                self.text_at(
                    start + iw + gap,
                    cy + size * 0.35,
                    size,
                    color,
                    label.to_string(),
                    Align::Left,
                    true,
                );
            }
            None => {
                self.text_at(
                    rect.x + rect.w / 2.0,
                    cy + size * 0.35,
                    size,
                    color,
                    label.to_string(),
                    Align::Center,
                    true,
                );
            }
        }
        if badge {
            let cx = if self.rtl {
                rect.x + self.dp(22.0)
            } else {
                rect.x + rect.w - self.dp(22.0)
            };
            self.ws.push(W::Circle {
                cx,
                cy,
                r: self.dp(10.5),
                fill: Some(0xFFFFC21A),
                border: Some((blend(0xFFFFC21A, 0xFF000000, 0.28), self.dp(1.2))),
            });
            let es = self.dp(14.0);
            self.text_at(cx, cy + es * 0.36, es, 0xFF1B1200, "!".to_string(), Align::Center, true);
        }
        self.hits.push(Hot {
            rect: RectF::new(rect.x, rect.y, rect.w, h + depth).inflate(self.dp(2.0)),
            hit: Hit::Click(action),
        });
        self.y += h + depth + self.dp(14.0);
    }
}

/// Wraps text to `maxw`. Latin text breaks at spaces; Chinese text has no
/// spaces, so it breaks between characters (closing punctuation stays on the
/// line it ends).
fn wrap_text(text: &TextEngine, s: &str, size: f32, rtl: bool, zh: bool, maxw: f32) -> Vec<String> {
    let mut lines: Vec<String> = Vec::new();
    if zh {
        let mut cur = String::new();
        for ch in s.chars() {
            let mut trial = cur.clone();
            trial.push(ch);
            if !cur.is_empty() && text.measure(&trial, size, rtl, false) > maxw {
                if "，。、；：！？）】》”’".contains(ch) {
                    cur.push(ch);
                    lines.push(cur);
                    cur = String::new();
                } else {
                    lines.push(cur);
                    cur = ch.to_string();
                }
            } else {
                cur = trial;
            }
        }
        if !cur.is_empty() {
            lines.push(cur);
        }
        return lines;
    }
    let mut cur = String::new();
    for word in s.split_whitespace() {
        let trial = if cur.is_empty() { word.to_string() } else { format!("{cur} {word}") };
        if !cur.is_empty() && text.measure(&trial, size, rtl, false) > maxw {
            lines.push(cur);
            cur = word.to_string();
        } else {
            cur = trial;
        }
    }
    if !cur.is_empty() {
        lines.push(cur);
    }
    lines
}

/// Cuts a label and adds an ellipsis when it is wider than `maxw`.
fn fit_label(b: &B, mut s: String, size: f32, maxw: f32) -> String {
    if maxw <= 0.0 || b.measure(&s, size, false) <= maxw {
        return s;
    }
    let ell = "…";
    while s.chars().count() > 1 {
        s.pop();
        let trial = format!("{}{}", s.trim_end(), ell);
        if b.measure(&trial, size, false) <= maxw {
            return trial;
        }
    }
    ell.to_string()
}

fn fill_rect_widget(ws: &mut Vec<W>, rect: RectF, radius: f32, color: u32) {
    ws.push(W::Rect { rect, fill: Some(color), border: None, radii: [radius, radius, radius, radius] });
}

// ---- menu and settings content ---------------------------------------------

fn build_menu(b: &mut B) {
    // Header: title and a round 3D close button.
    let header_h = b.dp(46.0);
    let top = b.y;
    let title_size = b.dp(23.0);
    let close_d = b.dp(42.0);
    let close_depth = b.dp(3.0);
    let close_cx = if b.rtl { b.x + close_d / 2.0 } else { b.x + b.cw - close_d / 2.0 };
    let close_cy = top + header_h / 2.0;
    if b.rtl {
        b.text_at(b.x + b.cw, close_cy + title_size * 0.35, title_size, b.pal.text, b.t("MENU", "القائمة"), Align::Right, true);
    } else {
        b.text_at(b.x, close_cy + title_size * 0.35, title_size, b.pal.text, b.t("MENU", "القائمة"), Align::Left, true);
    }
    let close_rect = RectF::new(close_cx - close_d / 2.0, close_cy - close_d / 2.0, close_d, close_d);
    b.ws.push(W::Btn3d {
        rect: close_rect,
        radius: close_d / 2.0,
        face: b.neutral_face(),
        edge: b.neutral_edge(),
        depth: close_depth,
    });
    b.ws.push(W::XIcon {
        cx: close_cx,
        cy: close_cy,
        size: close_d * 0.34,
        color: b.pal.label_text(),
        width: b.dp(2.4),
    });
    b.hits.push(Hot {
        rect: RectF::new(close_rect.x, close_rect.y, close_d, close_d + close_depth).inflate(b.dp(3.0)),
        hit: Hit::Click(Action::CloseMenu),
    });
    b.y += header_h + b.dp(12.0);

    // Status card.
    let (start, card_top) = b.card_begin();
    let pad = b.dp(14.0);
    let left = b.x + pad;
    let right = b.x + b.cw - pad;
    let status_size = b.dp(13.5);
    let dot_r = b.dp(4.0);
    let row1_cy = card_top + b.dp(16.0) + pad;
    let (status_text, dot_color) = match b.conn_state {
        4 => (b.t("Connected - gamepad ready", "متصل - اليد جاهزة"), 0xFF34D399u32),
        3 => (b.t("Ready - pair from the PC", "جاهز - اقترن من الكمبيوتر"), b.pal.accent),
        0 | 1 | 2 => (b.t("Starting Bluetooth...", "جارٍ تشغيل البلوتوث..."), b.pal.accent),
        5 => (b.t("Disconnected - reconnecting", "انقطع الاتصال - جارٍ إعادة المحاولة"), 0xFFFFB020u32),
        6 => (b.t("Bluetooth is off", "البلوتوث مغلق"), 0xFFFFB020u32),
        7 => (b.t("Allow Nearby devices permission", "اسمح بإذن الأجهزة القريبة"), 0xFFFFB020u32),
        8 => (b.t("No Bluetooth on this phone", "لا يوجد بلوتوث في هذا الهاتف"), 0xFFFF5C6Cu32),
        _ => (b.t("Bluetooth error - retrying", "خطأ في البلوتوث - إعادة المحاولة"), 0xFFFF5C6Cu32),
    };
    if b.rtl {
        b.ws.push(W::Circle { cx: right - dot_r, cy: row1_cy, r: dot_r, fill: Some(dot_color), border: None });
        b.text_at(right - dot_r * 2.0 - b.dp(8.0), row1_cy + status_size * 0.35, status_size, b.pal.label_text(), status_text, Align::Right, true);
    } else {
        b.ws.push(W::Circle { cx: left + dot_r, cy: row1_cy, r: dot_r, fill: Some(dot_color), border: None });
        b.text_at(left + dot_r * 2.0 + b.dp(8.0), row1_cy + status_size * 0.35, status_size, b.pal.label_text(), status_text, Align::Left, true);
    }
    let info_size = b.dp(12.0);
    let quiet = b.pal.quiet_text();
    let line1 = if b.conn_state == 4 {
        b.t("Bluetooth HID link is active", "اتصال البلوتوث نشط")
    } else if b.conn_state == 3 {
        b.t("Open Bluetooth on the PC and pair", "افتح البلوتوث في الكمبيوتر واقترن")
    } else if b.conn_state == 7 {
        b.t("Bluetooth permissions are needed", "أذونات البلوتوث مطلوبة")
    } else {
        b.t("Connection is automatic after pairing", "الاتصال تلقائي بعد الاقتران")
    };
    let mut lines = vec![line1];
    if b.conn_state == 4 && !b.host.is_empty() {
        lines.push(format!("PC: {}", b.host));
    }
    let mut ly = row1_cy + b.dp(24.0) + info_size;
    for line in lines {
        if b.rtl {
            b.text_at(right, ly, info_size, quiet, line, Align::Right, false);
        } else {
            b.text_at(left, ly, info_size, quiet, line, Align::Left, false);
        }
        ly += info_size * 1.6;
    }
    b.y = ly - info_size * 1.6 + info_size * 0.4 + pad;
    b.card_end(start, card_top);
    b.y += b.dp(14.0);

    // Permission prompt: shown when Android blocks the Nearby devices dialog.
    if b.conn_state == 7 {
        let grant = b.t("Allow Bluetooth permission", "اسمح بإذن البلوتوث");
        b.action_button(&grant, Action::GrantPermission, true);
    }

    // Primary actions with vector icons; Settings carries the yellow update
    // alert when a new release is ready.
    let has_update = b.upd.state == UPD_AVAILABLE;
    b.action_button_icon(
        &b.t("SETTINGS", "الإعدادات"),
        Action::OpenSettings(1),
        true,
        Some(IconKind::Settings),
        has_update,
    );
    b.action_button_icon(
        &b.t("PAIR A PC", "اقترن بجهاز كمبيوتر"),
        Action::Pairing,
        false,
        Some(IconKind::Pair),
        false,
    );
    b.action_button_icon(
        &b.t("PC has no Bluetooth?", "الكمبيوتر لا يوجد به بلوتوث؟"),
        Action::OpenHelp,
        false,
        Some(IconKind::Help),
        false,
    );

    // Paired PCs chosen directly from the app.
    if !b.bt_devices.is_empty() {
        b.section(&b.t("Paired PCs", "الأجهزة المقترنة"));
        let (start, card_top) = b.card_begin();
        for (i, (addr, name)) in b.bt_devices.iter().enumerate() {
            let shown = if name.trim().is_empty() { addr.clone() } else { name.clone() };
            let maxw = b.cw - b.dp(130.0);
            let lbl = fit_label(b, shown, b.dp(14.0), maxw.max(b.dp(60.0)));
            let val = if b.conn_state == 4 && b.host == name.as_str() {
                b.t("Connected", "متصل")
            } else {
                b.t("Connect", "اتصال")
            };
            b.nav_row(&lbl, &val, Action::ConnectBt(addr.clone()), i == 0, false, None);
        }
        b.card_end(start, card_top);
        b.y += b.dp(10.0);
    }

    b.y += b.dp(14.0);
    let foot_size = b.dp(11.0);
    let foot = "R-Controlatron 9.24-Rust".to_string();
    b.text_at(
        b.x + b.cw / 2.0,
        b.y + foot_size,
        foot_size,
        blend(b.pal.text, b.pal.bg, 0.50),
        foot,
        Align::Center,
        false,
    );
    b.y += foot_size * 2.0 + b.dp(6.0);
}

fn build_settings(b: &mut B, tab: usize) {
    match tab {
        0 => {
            // Pad tab: game presets and sizes.
            b.section(&b.t("Game presets", "إعدادات اللعب الجاهزة"));
            b.preset_grid();
            b.y += b.dp(6.0);
            b.section(&b.t("Size", "الحجم"));
            let (start, top) = b.card_begin();
            b.slider_row(&b.t("Pad scale", "حجم اللوحة"), SliderField::UiScale, "%", true);
            b.slider_row(&b.t("Stick size", "حجم العصا"), SliderField::StickScale, "%", false);
            b.slider_row(&b.t("Button size", "حجم الأزرار"), SliderField::ButtonPct, "%", false);
            b.slider_row(&b.t("Menu button size", "حجم زر القائمة"), SliderField::MenuScale, "%", false);
            b.card_end(start, top);
            b.y += b.dp(6.0);
            b.action_button(&b.t("Edit layout", "تعديل أماكن الأزرار"), Action::OpenLayout, false);
            b.hint(&b.t(
                "Drag a button to move it. Select a button, then use - and + to change its size.",
                "اسحب الزر لتحريكه. اختر زراً ثم استعمل - و + لتغيير حجمه.",
            ));
        }
        1 => {
            // Look tab: 8 themes, stick style and button style.
            b.section(&b.t("Theme", "السمة"));
            b.theme_rows();
            b.y += b.dp(6.0);
            b.section(&b.t("Stick style", "شكل العصا"));
            let (start, top) = b.card_begin();
            let auto_lbl = b.t("Auto", "تلقائي");
            let n_lbl = b.button_style_name(0);
            let x_lbl = b.button_style_name(1);
            let p_lbl = b.button_style_name(2);
            let cur_stick = b.cfg.stick_style_override;
            let stick_options = vec![
                (auto_lbl, Action::StickStyle(-1), cur_stick < 0),
                (n_lbl, Action::StickStyle(0), cur_stick == 0),
                (x_lbl, Action::StickStyle(1), cur_stick == 1),
                (p_lbl, Action::StickStyle(2), cur_stick == 2),
            ];
            let lbl = b.t("Style", "الشكل");
            b.choice_row(&lbl, stick_options, true);
            let bs = b.cfg.button_style;
            let face_lbl = b.t("Button style", "شكل الأزرار");
            let face_options = vec![
                (b.button_style_name(0), Action::ButtonStyle(0), bs == 0),
                (b.button_style_name(1), Action::ButtonStyle(1), bs == 1),
                (b.button_style_name(2), Action::ButtonStyle(2), bs == 2),
            ];
            b.choice_row(&face_lbl, face_options, false);
            b.card_end(start, top);
        }
        2 => {
            // Feel tab: stick, haptics, buttons and performance.
            b.section(&b.t("Stick", "العصا"));
            let (start, top) = b.card_begin();
            let floating = b.cfg.floating_stick;
            let mode_lbl = b.t("Stick mode", "نمط العصا");
            let mobile = b.t("Mobile", "متحرك");
            let fixed = b.t("Fixed", "ثابت");
            b.choice_row(
                &mode_lbl,
                vec![
                    (mobile, Action::ToggleFloating, floating),
                    (fixed, Action::ToggleFloating, !floating),
                ],
                true,
            );
            b.slider_row(&b.t("Stick travel", "مدى العصا"), SliderField::StickRange, "%", false);
            b.slider_row(&b.t("Knob travel", "حركة المقبض"), SliderField::StickFreePct, "%", false);
            b.slider_row(&b.t("Deadzone", "المنطقة الميتة"), SliderField::Deadzone, "%", false);
            let invx = b.t("Invert X", "اعكس المحور الأفقي");
            b.toggle_row(&invx, b.cfg.invert_x, Action::ToggleInvertX, false);
            let invy = b.t("Invert Y", "اعكس المحور العمودي");
            b.toggle_row(&invy, b.cfg.invert_y, Action::ToggleInvertY, false);
            b.card_end(start, top);
            b.y += b.dp(4.0);

            b.section(&b.t("Haptics", "الاهتزاز"));
            let (start, top) = b.card_begin();
            let hap = b.t("Touch haptics", "اهتزاز اللمس");
            b.toggle_row(&hap, b.cfg.haptics, Action::ToggleHaptics, true);
            b.slider_row(&b.t("Haptic strength", "قوة الاهتزاز"), SliderField::HapticStrength, "%", false);
            b.slider_row(&b.t("Haptic length", "مدة الاهتزاز"), SliderField::HapticMs, " ms", false);
            b.card_end(start, top);
            b.y += b.dp(6.0);
            b.action_button_icon(
                &b.t("Test vibration", "اختبار الاهتزاز"),
                Action::TestHaptic,
                false,
                Some(IconKind::Vibrate),
                false,
            );

            b.section(&b.t("Buttons", "الأزرار"));
            let (start, top) = b.card_begin();
            let sf = b.t("Swap A/B and X/Y", "بدّل A/B و X/Y");
            b.toggle_row(&sf, b.cfg.swap_face, Action::ToggleSwapFace, true);
            let ss = b.t("Swap left and right sticks", "بدّل العصا اليسرى واليمنى");
            b.toggle_row(&ss, b.cfg.swap_sticks, Action::ToggleSwapSticks, false);
            let st = b.t("Swap L/R and ZL/ZR", "بدّل L/R و ZL/ZR");
            b.toggle_row(&st, b.cfg.swap_triggers, Action::ToggleSwapTriggers, false);
            let ml = b.t("Menu button on the left", "زر القائمة على اليسار");
            b.toggle_row(&ml, b.cfg.menu_left, Action::ToggleMenuLeft, false);
            for (bit, en, ar) in [
                (0usize, "Turbo A", "توربو A"),
                (1, "Turbo B", "توربو B"),
                (2, "Turbo X", "توربو X"),
                (3, "Turbo Y", "توربو Y"),
            ] {
                let tl = b.t(en, ar);
                let on = (b.cfg.turbo_mask & (1 << bit)) != 0;
                b.toggle_row(&tl, on, Action::ToggleTurbo(bit), false);
            }
            b.slider_row(&b.t("Turbo speed", "سرعة التوربو"), SliderField::TurboHz, " Hz", false);
            b.card_end(start, top);
            b.y += b.dp(4.0);

            b.section(&b.t("Performance", "الأداء"));
            let (start, top) = b.card_begin();
            let curve_lbl = b.t("Response curve", "منحنى الاستجابة");
            let curve_names: Vec<String> = vec![
                b.t("Linear", "خطي"),
                b.t("Precision", "دقيق"),
                b.t("Responsive", "سريع"),
                b.t("Turbo", "توربو"),
            ];
            let cur_curve = b.cfg.curve.clamp(0, 3) as usize;
            let curve_opts = curve_names
                .into_iter()
                .enumerate()
                .map(|(i, n)| (n, Action::Curve(i), i == cur_curve))
                .collect();
            b.choice_row(&curve_lbl, curve_opts, true);
            let rate_lbl = b.t("Report rate", "معدل الإرسال");
            let cur_rate = b.cfg.report_rate.clamp(0, 2) as usize;
            let rates: Vec<(String, Action, bool)> = [
                ("125 Hz", 0usize),
                ("250 Hz", 1),
                ("500 Hz", 2),
            ]
            .into_iter()
            .map(|(n, i)| (n.to_string(), Action::ReportRate(i), i == cur_rate))
            .collect();
            b.choice_row(&rate_lbl, rates, false);
            b.card_end(start, top);
        }
        _ => {
            // System tab: language, update, startup, profiles, about, reset.
            b.section(&b.t("Language", "اللغة"));
            b.language_grid();

            b.section(&b.t("Update", "التحديث"));
            let (start, top) = b.card_begin();
            let mut clickable = true;
            let mut chevron = true;
            let mut hint_on = false;
            let upd_lbl: String;
            let upd_val: String;
            match b.upd.state {
                UPD_CHECKING => {
                    upd_lbl = b.t("Checking for updates", "جارٍ التحقق من التحديثات");
                    upd_val = "…".to_string();
                    clickable = false;
                    chevron = false;
                }
                UPD_UP_TO_DATE => {
                    upd_lbl = b.t("Check for updates", "التحقق من التحديثات");
                    upd_val = b.t("Up to date", "محدّث");
                }
                UPD_AVAILABLE => {
                    upd_lbl = b.t("Update available", "يتوفر تحديث");
                    upd_val = if b.upd.asset.is_empty() {
                        b.upd.version.clone()
                    } else {
                        format!("{} · {}", b.upd.version, b.upd.asset)
                    };
                    hint_on = true;
                }
                UPD_DOWNLOADING => {
                    upd_lbl = b.t("Downloading update", "جارٍ تنزيل التحديث");
                    upd_val = format!("{}%", b.upd.progress.clamp(0, 100));
                    clickable = false;
                    chevron = false;
                    hint_on = true;
                }
                UPD_INSTALLING => {
                    upd_lbl = b.t("Installing update", "جارٍ تثبيت التحديث");
                    upd_val = "…".to_string();
                    clickable = false;
                    chevron = false;
                    hint_on = true;
                }
                UPD_FAILED => {
                    upd_lbl = b.t("Update failed", "فشل التحديث");
                    upd_val = b.t("Tap to retry", "اضغط لإعادة المحاولة");
                }
                UPD_NEED_PERMISSION => {
                    upd_lbl = b.t("Allow app installs", "اسمح بتثبيت التطبيقات");
                    upd_val = b.t("Tap to open", "اضغط للفتح");
                }
                UPD_NEED_OVERLAY => {
                    upd_lbl = b.t(
                        "Allow display over other apps",
                        "اسمح بالعرض فوق التطبيقات الأخرى",
                    );
                    upd_val = b.t("Tap to open", "اضغط للفتح");
                }
                UPD_NEED_UNINSTALL => {
                    upd_lbl = b.t("Update needs a fresh install", "التحديث يحتاج تثبيتًا جديدًا");
                    upd_val = b.t("Tap to remove old app", "اضغط لإزالة التطبيق القديم");
                    hint_on = true;
                }
                _ => {
                    upd_lbl = b.t("Checking for updates", "جارٍ التحقق من التحديثات");
                    upd_val = "…".to_string();
                    clickable = false;
                    chevron = false;
                }
            }
            let upd_act = if clickable { Action::UpdateNow } else { Action::SetTab(3) };
            let lead = match b.upd.state {
                UPD_AVAILABLE => Lead::Badge,
                UPD_CHECKING | UPD_DOWNLOADING | UPD_INSTALLING => Lead::Spinner,
                _ => Lead::Icon(IconKind::Update),
            };
            b.nav_row(&upd_lbl, &upd_val, upd_act, true, chevron, Some(lead));
            b.card_end(start, top);
            if hint_on {
                if b.upd.state == UPD_NEED_UNINSTALL {
                    b.hint(&b.t(
                        "The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK.",
                        "حُفظ التحديث الجديد في مجلد التنزيلات. لا يستطيع أندرويد تثبيته فوق النسخة القديمة لأن مفتاح التوقيع تغيّر. اضغط الصف، وأكّد الإزالة، ثم افتح التنزيلات وثبّت ملف APK الجديد.",
                    ));
                } else if b.upd.state == UPD_AVAILABLE {
                    let notes = b.upd.notes.trim();
                    if !notes.is_empty() {
                        let mut n: String = notes.chars().take(700).collect();
                        if notes.chars().count() > 700 {
                            n.push('…');
                        }
                        let flat: String = n
                            .lines()
                            .map(|l| l.trim_start_matches('#').trim())
                            .filter(|l| !l.is_empty())
                            .collect::<Vec<_>>()
                            .join(" ");
                        b.hint(&flat);
                    }
                    b.hint(&b.t(
                        "The app downloads the APK that matches this build: universal, arm64 or armv7.",
                        "ينزّل التطبيق ملف APK المطابق لهذه النسخة: شامل أو arm64 أو armv7.",
                    ));
                } else {
                    b.hint(&b.t(
                        "Android asks you to confirm the install. Controlatron reopens after the update.",
                        "يطلب أندرويد تأكيد التثبيت. يعيد Controlatron فتحه بعد التحديث.",
                    ));
                }
            } else if b.upd.state == UPD_NEED_OVERLAY {
                b.hint(&b.t(
                    "Needed so Controlatron can reopen itself after the update.",
                    "مطلوب لكي يعيد Controlatron فتح نفسه بعد التحديث.",
                ));
            } else if b.upd.state == UPD_FAILED {
                b.hint(&b.t(
                    "Could not check or download the update. Check the internet connection and tap again.",
                    "تعذّر التحقق أو تنزيل التحديث. تحقق من اتصال الإنترنت واضغط مرة أخرى.",
                ));
            }

            // Live link diagnostics: state, PC, link time, latency, counters.
            // The report can be shared with the developer for support.
            b.section(&b.t("Diagnostics", "التشخيص"));
            let (start, top) = b.card_begin();
            let link_txt = match b.conn_state {
                4 => b.t("Connected", "متصل"),
                3 => b.t("Ready", "جاهز"),
                5 => b.t("Reconnecting", "إعادة المحاولة"),
                6 => b.t("Bluetooth off", "البلوتوث مغلق"),
                7 => b.t("Permission needed", "إذن مطلوب"),
                0 | 1 | 2 => b.t("Starting", "جارٍ التشغيل"),
                _ => b.t("Bluetooth error - retrying", "خطأ في البلوتوث - إعادة المحاولة"),
            };
            let link_lbl = b.t("Link", "الاتصال");
            b.info_row(&link_lbl, &link_txt, true);
            let pc_val = if b.conn_state == 4 && !b.host.is_empty() {
                b.host.to_string()
            } else {
                b.t("No PC connected", "لا يوجد كمبيوتر متصل")
            };
            let pc_lbl = b.t("PC", "الكمبيوتر");
            b.info_row(&pc_lbl, &pc_val, false);
            let tsec = b.conn_link_secs.max(0);
            let link_time = if b.conn_state == 4 && tsec > 0 {
                if tsec >= 3600 {
                    format!("{}:{:02}:{:02}", tsec / 3600, (tsec % 3600) / 60, tsec % 60)
                } else {
                    format!("{:02}:{:02}", tsec / 60, tsec % 60)
                }
            } else {
                "—".to_string()
            };
            let lt_lbl = b.t("Link time", "مدة الاتصال");
            b.info_row(&lt_lbl, &link_time, false);
            let lat_val = format!("{} ms", b.conn_latency.max(0));
            let lat_lbl = b.t("Latency", "زمن الاستجابة");
            b.info_row(&lat_lbl, &lat_val, false);
            let mode_val = b.t("Gamepad", "يد اللعب");
            let mode_lbl = b.t("Mode", "الوضع");
            b.info_row(&mode_lbl, &mode_val, false);
            let rate_hz = match b.cfg.report_rate {
                0 => 125,
                1 => 250,
                _ => 500,
            };
            let rate_val = format!("{} Hz", rate_hz);
            let rate_lbl = b.t("Report rate", "معدل الإرسال");
            b.info_row(&rate_lbl, &rate_val, false);
            let sent_val = b.conn_sent.to_string();
            let sent_lbl = b.t("Reports sent", "التقارير المرسلة");
            b.info_row(&sent_lbl, &sent_val, false);
            let fail_val = b.conn_failed.to_string();
            let fail_lbl = b.t("Send failures", "فشل الإرسال");
            b.info_row(&fail_lbl, &fail_val, false);
            let rec_val = b.conn_reconnects.to_string();
            let rec_lbl = b.t("Reconnects", "إعادة الاتصال");
            b.info_row(&rec_lbl, &rec_val, false);
            b.card_end(start, top);
            b.y += b.dp(6.0);
            b.action_button(
                &b.t("Share diagnostics", "مشاركة التشخيص"),
                Action::ShareDiag,
                false,
            );
            b.action_button(
                &b.t("Reset counters", "تصفير العدادات"),
                Action::ResetStats,
                false,
            );

            b.section(&b.t("Startup", "بدء التشغيل"));
            let (start, top) = b.card_begin();
            let sp = b.t("Show splash screen", "إظهار شاشة البداية");
            b.toggle_row(&sp, b.cfg.show_splash, Action::ToggleSplash, true);
            let ks = b.t("Keep screen on", "إبقاء الشاشة مضاءة");
            b.toggle_row(&ks, b.cfg.keep_screen_on, Action::ToggleKeepScreenOn, false);
            let sn = b.t("Snooze when idle", "الوضع الخفيف عند الخمول");
            b.toggle_row(&sn, b.cfg.idle_snooze, Action::ToggleIdleSnooze, false);
            b.slider_row(&b.t("Snooze after", "الخمول بعد"), SliderField::IdleMinutes, " min", false);
            b.card_end(start, top);
            b.y += b.dp(4.0);
            b.hint(&b.t(
                "Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake.",
                "الوضع الخفيف يوقف إرسال تقارير الإدخال عند عدم لمس اللوحة لمدة، لتوفير البطارية. اضغط على الشاشة للإيقاظ.",
            ));
            b.hint(&b.t(
                "Snooze also lets the screen turn off, to save battery.",
                "الوضع الخفيف يسمح أيضاً بإطفاء الشاشة لتوفير البطارية.",
            ));
            b.y += b.dp(6.0);
            b.action_button(&b.t("Show tutorial again", "إظهار الشرح مرة أخرى"), Action::ShowTutorial, false);

            b.section(&b.t("Profiles", "الملفات الشخصية"));
            b.profile_rows();
            b.hint(&b.t(
                "A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot.",
                "الخانة التي تحفظها أثناء اتصال كمبيوتر تتذكر ذلك الكمبيوتر وتُحمَّل عند اتصاله. اضغط على الاسم لإعادة تسميته، أو حذف لإزالة الخانة.",
            ));

            b.section(&b.t("About", "حول التطبيق"));
            let (start, top) = b.card_begin();
            let app_lbl = b.t("App", "التطبيق");
            b.info_row(&app_lbl, "R-Controlatron", true);
            let dev_lbl = b.t("Developer", "المطوّر");
            b.info_row(&dev_lbl, "Mouhamed Dhia Chemkhi", false);
            let pub_lbl = b.t("Publisher", "الناشر");
            b.info_row(&pub_lbl, "Xoventic", false);
            let ver = b.t("Version", "الإصدار");
            b.info_row(&ver, "9.24-Rust", false);
            b.card_end(start, top);

            b.section(&b.t("Reset", "إعادة الضبط"));
            b.action_button(&b.t("Reset all settings", "إعادة ضبط كل الإعدادات"), Action::ResetAll, false);
        }
    }
}

// ---- UI state and drawing ---------------------------------------------------

struct DragState {
    ptr: i32,
    start_y: f32,
    start_scroll: f32,
    moved: bool,
    last_y: f32,
    last_t: Instant,
    vel: f32,
}

pub struct TouchOutcome {
    pub redraw: bool,
    pub changed: bool,
    pub action: Option<Action>,
}

#[derive(PartialEq)]
struct ContentKey {
    screen: Screen,
    tab: usize,
    cfg: Config,
    dev_key: String,
    conn_state: i32,
    conn_sent: i32,
    conn_failed: i32,
    conn_latency: i32,
    conn_link_secs: i64,
    conn_reconnects: i32,
    upd_state: i32,
    upd_progress: i32,
    upd_version: String,
    upd_asset: String,
    upd_notes: String,
    w: u32,
    h: u32,
}

/// Widget list rendered into a pixmap once, then reused every frame until the
/// settings or the connection state change.
struct ContentCache {
    key: ContentKey,
    buf: Pixmap,
    base: Option<Pixmap>,
    hits: Vec<Hot>,
    hit_btns: Vec<Option<usize>>,
    btns: Vec<BtnFace>,
    scroll_max: f32,
    content_h: f32,
    origin_x: f32,
    origin_y: f32,
    area: RectF,
    spinner: Option<(f32, f32, f32)>,
}

struct Built {
    buf: Pixmap,
    base: Option<Pixmap>,
    hits: Vec<Hot>,
    hit_btns: Vec<Option<usize>>,
    btns: Vec<BtnFace>,
    scroll_max: f32,
    content_h: f32,
    area: RectF,
    spinner: Option<(f32, f32, f32)>,
}

pub struct Ui {
    screen: Option<Screen>,
    anim: f32,
    anim_start: Instant,
    anim_dur: Duration,
    tab: usize,
    menu_scroll: f32,
    scroll: [f32; 4],
    hits: Vec<Hot>,
    hit_btns: Vec<Option<usize>>,
    active_ptr: Option<i32>,
    down_hit: Option<(RectF, Action, i32, Option<usize>)>,
    press: Option<PressAnim>,
    slider_drag: Option<(i32, SliderField, RectF)>,
    scroll_drag: Option<DragState>,
    content_area: Option<RectF>,
    scroll_max: f32,
    conn_state: i32,
    conn_host: String,
    conn_sent: i32,
    conn_failed: i32,
    conn_latency: i32,
    conn_link_secs: i64,
    conn_reconnects: i32,
    upd: UpdateInfo,
    tutorial: Option<usize>,
    help: bool,
    crash: bool,
    cache: Option<ContentCache>,
    fling: f32,
    fling_last: Instant,
    dp: f32,
    toast: Option<(String, Instant)>,
    devices: [String; 5],
    names: [String; 5],
    bt_devices: Vec<(String, String)>,
    dev_key: String,
    layout_sel: Option<i32>,
    layout_drag: Option<(i32, i32, f32, f32)>,
    w: f32,
    h: f32,
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Screen {
    Menu,
    Settings,
    Layout,
}

impl Ui {
    pub fn new() -> Self {
        Self {
            screen: None,
            anim: 0.0,
            anim_start: Instant::now(),
            anim_dur: Duration::ZERO,
            tab: 1,
            menu_scroll: 0.0,
            scroll: [0.0; 4],
            hits: Vec::new(),
            hit_btns: Vec::new(),
            active_ptr: None,
            down_hit: None,
            press: None,
            slider_drag: None,
            scroll_drag: None,
            content_area: None,
            scroll_max: 0.0,
            conn_state: 0,
            conn_host: String::new(),
            conn_sent: 0,
            conn_failed: 0,
            conn_latency: 0,
            conn_link_secs: 0,
            conn_reconnects: 0,
            upd: UpdateInfo::default(),
            tutorial: None,
            help: false,
            crash: false,
            cache: None,
            fling: 0.0,
            fling_last: Instant::now(),
            dp: 2.6,
            toast: None,
            devices: [
                String::new(), String::new(), String::new(), String::new(), String::new(),
            ],
            names: [
                String::new(), String::new(), String::new(), String::new(), String::new(),
            ],
            bt_devices: Vec::new(),
            dev_key: String::new(),
            layout_sel: None,
            layout_drag: None,
            w: 0.0,
            h: 0.0,
        }
    }

    /// Device names and custom names of the five saved slots.
    pub fn set_devices(&mut self, d: &[String; 5], names: &[String; 5]) {
        self.devices = d.clone();
        self.names = names.clone();
        self.rebuild_key();
    }

    /// Bonded Bluetooth devices shown in the drawer; true when the list changed.
    pub fn set_bt_devices(&mut self, v: Vec<(String, String)>) -> bool {
        if self.bt_devices == v {
            return false;
        }
        self.bt_devices = v;
        self.rebuild_key();
        true
    }

    fn rebuild_key(&mut self) {
        let mut k = String::new();
        for i in 0..5 {
            k.push_str(&self.devices[i]);
            k.push('|');
            k.push_str(&self.names[i]);
            k.push('\n');
        }
        for (a, n) in &self.bt_devices {
            k.push_str(a);
            k.push('\t');
            k.push_str(n);
            k.push('\n');
        }
        self.dev_key = k;
    }

    /// Shows a short message pill near the bottom for 1.6 s.
    pub fn show_toast(&mut self, s: String) {
        self.toast = Some((s, Instant::now()));
    }

    pub fn set_connection(
        &mut self,
        state: i32,
        host: &str,
        sent: i32,
        failed: i32,
        latency_ms: i32,
        link_secs: i64,
        reconnects: i32,
    ) -> bool {
        let changed = self.conn_state != state
            || self.conn_host != host
            || self.conn_sent != sent
            || self.conn_failed != failed
            || self.conn_latency != latency_ms
            || self.conn_link_secs != link_secs
            || self.conn_reconnects != reconnects;
        self.conn_state = state;
        self.conn_host.clear();
        self.conn_host.push_str(host);
        self.conn_sent = sent;
        self.conn_failed = failed;
        self.conn_latency = latency_ms;
        self.conn_link_secs = link_secs;
        self.conn_reconnects = reconnects;
        changed
    }

    pub fn conn_state(&self) -> i32 {
        self.conn_state
    }

    /// Update state from the Java bridge; returns true when the UI must redraw.
    pub fn set_update(
        &mut self,
        state: i32,
        version: &str,
        progress: i32,
        asset: &str,
        notes: &str,
    ) -> bool {
        let changed = self.upd.state != state
            || self.upd.progress != progress
            || self.upd.version != version
            || self.upd.asset != asset
            || self.upd.notes != notes;
        self.upd.state = state;
        self.upd.progress = progress;
        self.upd.version.clear();
        self.upd.version.push_str(version);
        self.upd.asset.clear();
        self.upd.asset.push_str(asset);
        self.upd.notes.clear();
        self.upd.notes.push_str(notes);
        changed
    }

    pub fn is_open(&self) -> bool {
        self.screen.is_some() || self.tutorial.is_some() || self.help || self.crash
    }

    /// Shows the "recovered from a crash" card over the pad.
    pub fn show_crash(&mut self) {
        self.crash = true;
        self.reset_drag();
        self.hits.clear();
    }

    /// The settings page covers the whole screen, so the pad below it can be
    /// skipped while it is open.
    pub fn full_cover(&self) -> bool {
        self.tutorial.is_none() && !self.help && matches!(self.screen, Some(Screen::Settings))
    }

    pub fn open_tutorial(&mut self) {
        self.tutorial = Some(0);
        self.help = false;
        self.reset_drag();
        self.hits.clear();
    }

    pub fn open_help(&mut self) {
        self.help = true;
        self.reset_drag();
        self.hits.clear();
    }

    pub fn open_layout(&mut self) {
        self.screen = Some(Screen::Layout);
        self.help = false;
        self.crash = false;
        self.anim = 1.0;
        self.anim_dur = Duration::ZERO;
        self.reset_drag();
        self.hits.clear();
        self.layout_sel = None;
        self.layout_drag = None;
    }

    fn close_tutorial(&mut self) {
        self.tutorial = None;
        self.reset_drag();
        self.hits.clear();
    }

    pub fn is_animating(&self) -> bool {
        (self.screen.is_some()
            && self.anim_dur > Duration::ZERO
            && self.anim_start.elapsed() < self.anim_dur)
            || (self.fling != 0.0 && self.screen.is_some() && self.scroll_drag.is_none())
            || self.press.as_ref().map_or(false, |p| !p.done())
            || self
                .toast
                .as_ref()
                .map_or(false, |(_, t)| t.elapsed() < Duration::from_millis(1600))
            || (self.screen.is_some()
                && matches!(
                    self.upd.state,
                    UPD_CHECKING | UPD_DOWNLOADING | UPD_INSTALLING
                ))
    }

    fn start_anim(&mut self, ms: u64) {
        self.anim = 0.0;
        self.anim_dur = Duration::from_millis(ms);
        self.anim_start = Instant::now();
    }

    pub fn open_menu(&mut self) {
        self.screen = Some(Screen::Menu);
        self.help = false;
        self.crash = false;
        self.start_anim(90);
        self.reset_drag();
        self.hits.clear();
    }

    pub fn close(&mut self) {
        self.screen = None;
        self.help = false;
        self.crash = false;
        self.anim = 0.0;
        self.anim_dur = Duration::ZERO;
        self.reset_drag();
        self.hits.clear();
        self.content_area = None;
        self.cache = None;
    }

    pub fn go_menu(&mut self) {
        self.screen = Some(Screen::Menu);
        self.help = false;
        self.crash = false;
        self.anim = 1.0;
        self.anim_dur = Duration::ZERO;
        self.reset_drag();
        self.hits.clear();
    }

    pub fn open_settings(&mut self, tab: usize) {
        self.tab = tab.min(3);
        self.help = false;
        self.crash = false;
        self.screen = Some(Screen::Settings);
        self.start_anim(90);
        self.reset_drag();
        self.hits.clear();
    }

    fn reset_drag(&mut self) {
        self.active_ptr = None;
        self.down_hit = None;
        self.slider_drag = None;
        self.scroll_drag = None;
        self.fling = 0.0;
        self.press = None;
    }

    fn apply_tab(&mut self, tab: usize) {
        self.tab = tab.min(3);
        self.reset_drag();
        self.hits.clear();
    }

    /// Android Back key: close the tutorial, go back from settings to the
    /// menu, or close the menu. Returns true when the key was used.
    pub fn handle_back(&mut self, cfg: &mut Config) -> bool {
        if self.crash {
            self.crash = false;
            self.reset_drag();
            self.hits.clear();
            return true;
        }
        if self.help {
            self.help = false;
            self.reset_drag();
            self.hits.clear();
            return true;
        }
        if self.tutorial.is_some() {
            self.close_tutorial();
            cfg.seen_intro = true;
            return true;
        }
        match self.screen {
            Some(Screen::Layout) => {
                self.layout_sel = None;
                self.layout_drag = None;
                self.open_settings(0);
                true
            }
            Some(Screen::Settings) => {
                self.go_menu();
                true
            }
            Some(Screen::Menu) => {
                self.close();
                true
            }
            None => false,
        }
    }

    pub fn on_touch(
        &mut self,
        action: MotionAction,
        pid: i32,
        x: f32,
        y: f32,
        cfg: &mut Config,
    ) -> TouchOutcome {
        let mut out = TouchOutcome { redraw: false, changed: false, action: None };
        if self.screen.is_none() && self.tutorial.is_none() {
            return out;
        }
        out.redraw = true;
        if self.tutorial.is_some() || self.help || self.crash {
            match action {
                MotionAction::Down | MotionAction::PointerDown => {
                    if self.active_ptr.is_none() {
                        self.active_ptr = Some(pid);
                        if let Some((_, Hot { rect, hit: Hit::Click(a), .. })) = self.hit_at(x, y) {
                            self.down_hit = Some((rect, a, pid, None));
                        }
                    }
                }
                MotionAction::Up | MotionAction::PointerUp | MotionAction::Cancel => {
                    if let Some((rect, a, dpid, _)) = self.down_hit.take() {
                        self.active_ptr = None;
                        if dpid == pid
                            && matches!(action, MotionAction::Up | MotionAction::PointerUp)
                            && rect.contains(x, y)
                        {
                            out.action = Some(a);
                        }
                    } else {
                        self.active_ptr = None;
                    }
                }
                _ => {}
            }
            return out;
        }
        if self.screen == Some(Screen::Layout) {
            match action {
                MotionAction::Down | MotionAction::PointerDown => {
                    if self.active_ptr.is_some() {
                        return out;
                    }
                    self.active_ptr = Some(pid);
                    if let Some((_, Hot { rect, hit: Hit::Click(a), .. })) = self.hit_at(x, y) {
                        self.down_hit = Some((rect, a.clone(), pid, None));
                        return out;
                    }
                    let g = Geometry::new(self.w, self.h, cfg);
                    let mut best: Option<(i32, f32)> = None;
                    for id in 1..N_CTL {
                        let p = g.pc[id];
                        let dx = x - p[0];
                        let dy = y - p[1];
                        let d2 = dx * dx + dy * dy;
                        let rr = (p[2] * 1.35).max(self.w.min(self.h) * 0.05);
                        if d2 <= rr * rr && best.map_or(true, |(_, bd)| d2 < bd) {
                            best = Some((id as i32, d2));
                        }
                    }
                    if let Some((id, _)) = best {
                        self.layout_sel = Some(id);
                        self.layout_drag = Some((pid, id, x, y));
                    } else {
                        self.layout_drag = None;
                    }
                }
                MotionAction::Move => {
                    if let Some((dpid, id, lx, ly)) = self.layout_drag {
                        if dpid == pid {
                            let screen_mm = self.w.min(self.h);
                            let mm = screen_mm * (cfg.ui_scale_pct as f32 / 100.0);
                            if mm > 1.0 {
                                // Aligned grid: snap the control centre to
                                // the nearest grid point (5 % of the screen)
                                // so controls line up cleanly, never randomly.
                                let step = (screen_mm * 0.05).max(1.0);
                                let cur = cfg.layout[id as usize - 1];
                                let mut base_cfg = *cfg;
                                base_cfg.layout = [[0, 0, 100]; 20];
                                let gb = Geometry::new(self.w, self.h, &base_cfg);
                                let base = gb.pc[id as usize];
                                let want_x = base[0] + cur[0] as f32 / 1000.0 * mm + (x - lx);
                                let want_y = base[1] + cur[1] as f32 / 1000.0 * mm + (y - ly);
                                let snap_x = (want_x / step).round() * step;
                                let snap_y = (want_y / step).round() * step;
                                let ndx = ((snap_x - base[0]) / mm * 1000.0)
                                    .round()
                                    .clamp(-1000.0, 1000.0) as i16;
                                let ndy = ((snap_y - base[1]) / mm * 1000.0)
                                    .round()
                                    .clamp(-1000.0, 1000.0) as i16;
                                if ndx != cur[0] || ndy != cur[1] {
                                    cfg.layout[id as usize - 1][0] = ndx;
                                    cfg.layout[id as usize - 1][1] = ndy;
                                    self.layout_drag = Some((dpid, id, x, y));
                                    out.changed = true;
                                }
                            }
                        }
                    }
                }
                MotionAction::Up | MotionAction::PointerUp | MotionAction::Cancel => {
                    if let Some((rect, a, dpid, _)) = self.down_hit.take() {
                        if dpid == pid
                            && matches!(action, MotionAction::Up | MotionAction::PointerUp)
                            && rect.contains(x, y)
                        {
                            out.action = Some(a);
                        }
                    }
                    self.layout_drag = None;
                    self.active_ptr = None;
                }
                _ => {}
            }
            return out;
        }
        match action {
            MotionAction::Down | MotionAction::PointerDown => {
                self.fling = 0.0;
                if self.active_ptr.is_some() {
                    return out;
                }
                self.active_ptr = Some(pid);
                match self.hit_at(x, y) {
                    Some((_, Hot { hit: Hit::Slider(field, track), .. })) => {
                        self.slider_drag = Some((pid, field, track));
                        if let Some(v) = self.slider_value_at(field, track, x, cfg) {
                            slider_apply(cfg, field, v);
                            out.changed = true;
                        }
                    }
                    Some((hidx, Hot { rect, hit: Hit::Click(a), .. })) => {
                        let btn = self.hit_btns.get(hidx).copied().flatten();
                        if let Some(bi) = btn {
                            self.begin_press(bi, x, y);
                        }
                        self.down_hit = Some((rect, a, pid, btn));
                        if let Some(area) = self.content_area {
                            if area.contains(x, y) {
                                self.scroll_drag = Some(DragState {
                                    ptr: pid,
                                    start_y: y,
                                    start_scroll: self.current_scroll(),
                                    moved: false,
                                    last_y: y,
                                    last_t: Instant::now(),
                                    vel: 0.0,
                                });
                            }
                        }
                    }
                    None => {
                        if let Some(area) = self.content_area {
                            if area.contains(x, y) {
                                self.scroll_drag = Some(DragState {
                                    ptr: pid,
                                    start_y: y,
                                    start_scroll: self.current_scroll(),
                                    moved: false,
                                    last_y: y,
                                    last_t: Instant::now(),
                                    vel: 0.0,
                                });
                            }
                        }
                    }
                }
            }
            MotionAction::Move => {
                let mut cancel_press = false;
                if let Some((dpid, field, track)) = self.slider_drag {
                    if dpid == pid {
                        if let Some(v) = self.slider_value_at(field, track, x, cfg) {
                            if slider_value(cfg, field) != v {
                                slider_apply(cfg, field, v);
                                out.changed = true;
                            }
                        }
                    }
                } else if let Some(drag) = self.scroll_drag.as_mut() {
                    if drag.ptr == pid {
                        let now = Instant::now();
                        let dt = now.duration_since(drag.last_t).as_secs_f32();
                        if dt > 0.0005 {
                            let inst = (drag.last_y - y) / dt;
                            if inst.abs() < 12000.0 {
                                drag.vel = drag.vel * 0.55 + inst * 0.45;
                            }
                            drag.last_y = y;
                            drag.last_t = now;
                        }
                        let dy = drag.start_y - y;
                        let slop = 8.0 * self.dp.max(1.0);
                        if dy.abs() > slop {
                            drag.moved = true;
                            cancel_press = true;
                        }
                        let ns = (drag.start_scroll + dy).clamp(0.0, self.scroll_max);
                        self.set_current_scroll(ns);
                    }
                }
                if cancel_press {
                    self.down_hit = None;
                    self.end_press();
                }
            }
            MotionAction::Up | MotionAction::PointerUp | MotionAction::Cancel => {
                if let Some(drag) = self.scroll_drag.take() {
                    if drag.ptr == pid {
                        self.active_ptr = None;
                        if drag.moved {
                            self.down_hit = None;
                            let fresh = drag.last_t.elapsed() < Duration::from_millis(90);
                            let v = drag.vel.clamp(-8000.0, 8000.0);
                            self.fling = if fresh && v.abs() >= 150.0 { v } else { 0.0 };
                            self.fling_last = Instant::now();
                            return out;
                        }
                    }
                }
                if let Some((dpid, _, _)) = self.slider_drag.take() {
                    if dpid == pid {
                        self.active_ptr = None;
                        self.down_hit = None;
                        return out;
                    }
                }
                if let Some((rect, a, dpid, btn)) = self.down_hit.take() {
                    self.active_ptr = None;
                    if dpid == pid && matches!(action, MotionAction::Up | MotionAction::PointerUp) && rect.contains(x, y) {
                        if btn.is_some() {
                            self.end_press();
                        }
                        out.action = Some(a);
                    } else {
                        self.end_press();
                    }
                } else {
                    self.active_ptr = None;
                    self.end_press();
                }
            }
            _ => {}
        }
        out
    }

    fn hit_at(&self, x: f32, y: f32) -> Option<(usize, Hot)> {
        for (i, hot) in self.hits.iter().enumerate().rev() {
            if hot.rect.contains(x, y) {
                return Some((i, hot.clone()));
            }
        }
        None
    }

    /// Starts the press animation of the 3D button under the finger.
    /// The face tilts toward the touch point, like a real 3D button.
    fn begin_press(&mut self, btn: usize, x: f32, y: f32) {
        let rect = self.btn_rect(btn);
        let cx = rect.x + rect.w * 0.5;
        let cy = rect.y + rect.h * 0.5;
        let dx = ((x - cx) / (rect.w * 0.5).max(1.0)).clamp(-1.0, 1.0);
        let dy = ((y - cy) / (rect.h * 0.5).max(1.0)).clamp(-1.0, 1.0);
        self.press = Some(PressAnim {
            btn,
            rect,
            start: Instant::now(),
            from: 0.0,
            to: 1.0,
            dur: Duration::from_millis(90),
            overshoot: false,
            dir: [dx, dy],
        });
    }

    /// Lets the pressed button pop back up with a small bounce.
    fn end_press(&mut self) {
        if let Some(p) = self.press {
            if p.to > 0.0 {
                self.press = Some(PressAnim {
                    btn: p.btn,
                    rect: p.rect,
                    start: Instant::now(),
                    from: p.value().max(0.0),
                    to: 0.0,
                    dur: Duration::from_millis(150),
                    overshoot: true,
                    dir: p.dir,
                });
            }
        }
    }

    fn btn_rect(&self, idx: usize) -> RectF {
        self.cache
            .as_ref()
            .and_then(|c| c.btns.get(idx))
            .map_or(RectF::new(0.0, 0.0, 0.0, 0.0), |b| b.rect)
    }

    /// Draws the 3D button that is pressed or popping back, on top of the
    /// cached content. The face slides down over its lip; the label and icon
    /// move with it. `clip` keeps the overlay inside the content area.
    fn draw_press(
        &mut self,
        frame: &mut Pixmap,
        text: &TextEngine,
        rtl: bool,
        ox: f32,
        oy: f32,
        clip: RectF,
    ) {
        let Some(p) = self.press else { return };
        let done = p.done();
        let v = p.value();
        if done && p.to <= 0.0 {
            self.press = None;
            return;
        }
        if v.abs() <= 0.002 {
            return;
        }
        let btn = {
            let Some(c) = self.cache.as_ref() else { return };
            match c.btns.get(p.btn) {
                Some(b)
                    if (b.rect.x - p.rect.x).abs() < 1.0
                        && (b.rect.y - p.rect.y).abs() < 1.0
                        && (b.rect.w - p.rect.w).abs() < 1.0
                        && (b.rect.h - p.rect.h).abs() < 1.0 =>
                {
                    b.clone()
                }
                _ => {
                    self.press = None;
                    return;
                }
            }
        };
        let r = RectF::new(btn.rect.x + ox, btn.rect.y + oy, btn.rect.w, btn.rect.h);
        let rad = btn.radius.min(r.w.min(r.h) / 2.0);
        // Tilt toward the finger on both axes; a centre touch sinks down a
        // little so every press still shows clear feedback.
        let vv = v.clamp(-0.18, 1.15);
        let off_x = btn.depth * p.dir[0] * 0.70 * vv;
        let off_y = btn.depth * (p.dir[1] * 0.70 + 0.22) * vv;

        let Some(mask) = clip_mask(frame, clip) else { return };

        // Soft glow ring around the pressed button for a clear touch response.
        let glow_a = (v.max(0.0) * 0.45 * 255.0).clamp(0.0, 255.0) as u8;
        if glow_a > 2 {
            let gc = blend(btn.face, 0xFFFFFFFF, 0.55);
            let ring = RectF::new(
                r.x - 2.0,
                r.y - 2.0,
                r.w + 4.0,
                r.h + btn.depth + 4.0,
            );
            let rr = rad + 2.0;
            if let Some(path) = round_rect_path(ring.x, ring.y, ring.w, ring.h, [rr; 4]) {
                let mut gp = Paint::default();
                gp.anti_alias = true;
                gp.set_color(argb_with_alpha(gc, glow_a));
                let stroke = Stroke {
                    width: 2.0,
                    line_cap: LineCap::Round,
                    ..Default::default()
                };
                frame.stroke_path(&path, &gp, &stroke, Transform::identity(), Some(&mask));
            }
        }

        // The whole button body in the dark edge colour: at rest only the
        // bottom lip shows; when pressed it also shows as the strip the face
        // uncovers on top. No background pixels are copied, so gradients and
        // cards behind the button stay clean.
        let body = RectF::new(r.x, r.y, r.w, r.h + btn.depth);
        if let Some(path) = round_rect_path(body.x, body.y, body.w, body.h, [rad; 4]) {
            let mut lp = Paint::default();
            lp.anti_alias = true;
            lp.set_color(argb(btn.edge));
            frame.fill_path(&path, &lp, tiny_skia::FillRule::Winding, Transform::identity(), Some(&mask));
        }
        let face = blend(btn.face, 0xFF000000, 0.10 * v.max(0.0));
        let face_rect = RectF::new(r.x + off_x, r.y + off_y, r.w, r.h);
        draw_btn_face(frame, face_rect, [rad; 4], face, Some(&mask));
        // Thin top highlight so the sunk face still reads as a button.
        if v.max(0.0) > 0.05 {
            let hl = RectF::new(
                face_rect.x + rad * 0.6,
                face_rect.y + 1.2,
                (face_rect.w - rad * 1.2).max(1.0),
                1.4,
            );
            fill_round(frame, hl, [0.7; 4], 0x26FFFFFF);
        }
        for part in &btn.parts {
            if let Some(moved) = shift_part(part, ox + off_x, oy + off_y) {
                draw_widget(frame, &moved, text, rtl);
            }
        }
    }

    fn slider_value_at(&self, field: SliderField, track: RectF, x: f32, cfg: &Config) -> Option<i32> {
        let (min, max, step) = slider_spec(field);
        let mut ratio = ((x - track.x) / track.w).clamp(0.0, 1.0);
        if cfg.rtl() {
            ratio = 1.0 - ratio;
        }
        let raw = min as f32 + ratio * (max - min) as f32;
        let snapped = min + ((raw - min as f32) / step as f32).round() as i32 * step;
        Some(snapped.clamp(min, max))
    }

    fn current_scroll(&self) -> f32 {
        match self.screen {
            Some(Screen::Menu) => self.menu_scroll,
            Some(Screen::Settings) => self.scroll[self.tab.min(3)],
            _ => 0.0,
        }
    }

    fn set_current_scroll(&mut self, v: f32) {
        match self.screen {
            Some(Screen::Menu) => self.menu_scroll = v,
            Some(Screen::Settings) => self.scroll[self.tab.min(3)] = v,
            _ => {}
        }
    }

    fn step_fling(&mut self) {
        if self.fling == 0.0
            || self.scroll_drag.is_some()
            || self.slider_drag.is_some()
            || self.screen.is_none()
        {
            return;
        }
        let now = Instant::now();
        let dt = now.duration_since(self.fling_last).as_secs_f32().clamp(0.0, 0.05);
        self.fling_last = now;
        if dt <= 0.0 {
            return;
        }
        let cur = self.current_scroll();
        let raw = cur + self.fling * dt;
        let ns = raw.clamp(0.0, self.scroll_max);
        self.set_current_scroll(ns);
        if (ns - raw).abs() > 0.5 {
            self.fling = 0.0;
            return;
        }
        self.fling *= (-3.5f32 * dt).exp();
        if self.fling.abs() < 20.0 {
            self.fling = 0.0;
        }
    }

    /// Draws the open overlay on top of the pad frame.
    pub fn draw(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
    ) {
        if self.crash {
            self.hits.clear();
            self.hit_btns.clear();
            let w = frame.width() as f32;
            let h = frame.height() as f32;
            let lang = cfg.lang();
            let title = i18n::tr(lang, "Recovered from a crash", "تم التعافي من خطأ");
            let body = i18n::tr(
                lang,
                "The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer.",
                "أُغلق التشغيل السابق بسبب خطأ. حُفظ ملف سجل في مجلد التطبيق. إن تكرر الأمر فأرسل ذلك السجل إلى المطوّر.",
            );
            self.draw_card(frame, cfg, pal, text, w, h, title, body, true);
            return;
        }
        if self.help {
            self.hits.clear();
            self.hit_btns.clear();
            let w = frame.width() as f32;
            let h = frame.height() as f32;
            self.draw_help(frame, cfg, pal, text, w, h);
            return;
        }
        if self.tutorial.is_some() {
            self.hits.clear();
            self.hit_btns.clear();
            let w = frame.width() as f32;
            let h = frame.height() as f32;
            self.draw_tutorial(frame, cfg, pal, text, w, h);
            return;
        }
        let Some(screen) = self.screen else {
            self.hits.clear();
            self.hit_btns.clear();
            return;
        };
        self.w = frame.width() as f32;
        self.h = frame.height() as f32;
        self.step_fling();
        if self.anim_dur.is_zero() {
            self.anim = 1.0;
        } else {
            let t = (self.anim_start.elapsed().as_secs_f32()
                / self.anim_dur.as_secs_f32())
            .clamp(0.0, 1.0);
            self.anim = t;
        }
        let ease = 1.0 - (1.0 - self.anim).powi(3);
        self.hits.clear();
        self.hit_btns.clear();
        let w = frame.width() as f32;
        let h = frame.height() as f32;
        self.dp = w.min(h) / 411.43;
        match screen {
            Screen::Menu => self.draw_menu(frame, cfg, pal, text, w, h, ease),
            Screen::Settings => self.draw_settings(frame, cfg, pal, text, w, h, ease),
            Screen::Layout => self.draw_layout(frame, cfg, pal, text, w, h),
        }
        self.draw_toast(frame, pal, text, w, h, cfg.rtl());
    }

    /// Draws the snooze overlay pill on the dimmed pad. Wake with a tap.
    pub fn draw_snooze(&self, frame: &mut Pixmap, cfg: &Config, pal: &Palette, text: &TextEngine) {
        let w = frame.width() as f32;
        let h = frame.height() as f32;
        let dp = w.min(h) / 411.43;
        let rtl = cfg.rtl();
        let msg = i18n::tr(
            cfg.lang(),
            "Snooze - tap to wake",
            "الوضع الخفيف - اضغط للإيقاظ",
        );
        let mut sc = Paint::default();
        sc.set_color(Color::from_rgba8(0, 0, 0, 0x6E));
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            frame.fill_rect(r, &sc, Transform::identity(), None);
        }
        let size = 15.0 * dp;
        let tw = text.measure(msg, size, rtl, true);
        let icon_w = 22.0 * dp;
        let gap = 10.0 * dp;
        let pad_x = 18.0 * dp;
        let bw = (tw + icon_w + gap + pad_x * 2.0).min(w - 32.0 * dp);
        let bh = 46.0 * dp;
        let bx = (w - bw) / 2.0;
        let by = h - bh - 30.0 * dp;
        let rect = RectF::new(bx, by, bw, bh);
        let rad = bh / 2.0;
        fill_round(frame, rect, [rad; 4], blend(pal.panel, pal.accent, 0.20));
        stroke_round(
            frame,
            rect,
            [rad; 4],
            blend(pal.accent, 0xFFFFFFFF, 0.35),
            1.5 * dp,
        );
        let icon_cx = if rtl {
            bx + bw - pad_x - icon_w / 2.0
        } else {
            bx + pad_x + icon_w / 2.0
        };
        draw_icon(
            frame,
            IconKind::Moon,
            icon_cx,
            by + bh / 2.0,
            icon_w,
            pal.accent_bright(),
            2.0 * dp,
        );
        let tx = if rtl {
            bx + bw - pad_x - icon_w - gap
        } else {
            bx + pad_x + icon_w + gap
        };
        let align = if rtl { Align::Right } else { Align::Left };
        text.draw(
            frame,
            msg,
            size,
            pal.text,
            tx,
            by + bh / 2.0 + size * 0.35,
            align,
            rtl,
            true,
        );
    }

    fn draw_toast(
        &mut self,
        frame: &mut Pixmap,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
        rtl: bool,
    ) {
        let elapsed = match self.toast.as_ref() {
            Some((_, t)) => t.elapsed().as_secs_f32(),
            None => return,
        };
        if elapsed >= 1.6 {
            self.toast = None;
            return;
        }
        let msg = match self.toast.as_ref() {
            Some((m, _)) => m.clone(),
            None => return,
        };
        let alpha = if elapsed > 1.25 {
            ((1.6 - elapsed) / 0.35).clamp(0.0, 1.0)
        } else {
            1.0
        };
        let dp = w.min(h) / 411.43;
        let with_a = |c: u32| {
            let a = (((c >> 24) & 0xFF) as f32 * alpha).round().clamp(0.0, 255.0) as u32;
            (c & 0x00FFFFFF) | (a << 24)
        };
        let size = 14.0 * dp;
        let tw = text.measure(&msg, size, rtl, true);
        let pad_x = 18.0 * dp;
        let bh = size + 20.0 * dp;
        let bw = (tw + pad_x * 2.0).min(w - 32.0 * dp);
        let bx = (w - bw) / 2.0;
        let by = h - bh - 26.0 * dp;
        let rect = RectF::new(bx, by, bw, bh);
        let rad = bh / 2.0;
        fill_round(frame, rect, [rad; 4], with_a(blend(pal.panel, pal.accent, 0.22)));
        text.draw(
            frame,
            &msg,
            size,
            with_a(pal.text),
            bx + bw / 2.0,
            by + bh / 2.0 + size * 0.35,
            Align::Center,
            rtl,
            true,
        );
    }

    /// Centered message card with one GOT IT button. Closes on the button,
    /// an outside tap or Back.
    fn draw_card(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
        title: &str,
        body: &str,
        share: bool,
    ) {
        let lang = cfg.lang();
        let rtl = i18n::rtl(lang);
        let zh = i18n::is_zh(lang);
        let dp = w.min(h) / 411.43;
        let mut p = Paint::default();
        p.set_color(Color::from_rgba8(0, 0, 0, 0xE6));
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            frame.fill_rect(r, &p, Transform::identity(), None);
        }
        let pad_x = 22.0 * dp;
        let pad_top = 20.0 * dp;
        let card_w = (380.0 * dp).min(w * 0.86);
        let max_text_w = card_w - 2.0 * pad_x;
        let title_size = 21.0 * dp;
        let body_size = 14.0 * dp;
        let line_h = body_size + 6.0 * dp;
        let lines = wrap_text(text, body, body_size, rtl, zh, max_text_w);
        let body_h = if lines.is_empty() {
            body_size
        } else {
            lines.len() as f32 * line_h - 6.0 * dp
        };
        let gap = 14.0 * dp;
        let button_h = 46.0 * dp;
        let depth = 4.0 * dp;
        let card_h = pad_top + title_size + gap + body_h + gap + button_h + pad_top;
        let card_x = (w - card_w) / 2.0;
        let card_y = (h - card_h) / 2.0;
        let rad = 24.0 * dp;
        if let Some(path) = round_rect_path(card_x, card_y, card_w, card_h, [rad; 4]) {
            let mut cp = Paint::default();
            cp.anti_alias = true;
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(card_x, card_y),
                Point::from_xy(card_x, card_y + card_h),
                vec![
                    GradientStop::new(0.0, argb(blend(pal.panel, 0xFFFFFFFF, 0.09))),
                    GradientStop::new(1.0, argb(blend(pal.panel, 0xFF000000, 0.16))),
                ],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                cp.shader = sh;
            }
            frame.fill_path(&path, &cp, tiny_skia::FillRule::Winding, Transform::identity(), None);
        }
        let anchor_x = if rtl { card_x + card_w - pad_x } else { card_x + pad_x };
        let align = if rtl { Align::Right } else { Align::Left };
        let mut y = card_y + pad_top;
        text.draw(frame, title, title_size, pal.text, anchor_x, y + title_size * 0.9, align, rtl, true);
        y += title_size + gap;
        let body_col = pal.label_text();
        for (i, line) in lines.iter().enumerate() {
            text.draw(
                frame,
                line,
                body_size,
                body_col,
                anchor_x,
                y + body_size + i as f32 * line_h,
                align,
                rtl,
                false,
            );
        }
        y += body_h + gap;
        let full_w = card_w - 2.0 * pad_x;
        let br = 14.0 * dp;
        let edge = if pal.light_panel() {
            blend(pal.panel, 0xFF000000, 0.22)
        } else {
            blend(pal.panel, 0xFF000000, 0.42)
        };
        let lsize = 15.0 * dp;
        self.hits.push(Hot { rect: RectF::new(0.0, 0.0, w, h), hit: Hit::Click(Action::CloseHelp) });
        if share {
            let gap_b = 10.0 * dp;
            let bw = (full_w - gap_b) / 2.0;
            let ok_btn = RectF::new(card_x + pad_x, y, bw, button_h);
            let send_btn = RectF::new(card_x + pad_x + bw + gap_b, y, bw, button_h);
            for (r, primary, lbl_en, lbl_ar, act) in [
                (ok_btn, false, "GOT IT", "فهمت", Action::CloseHelp),
                (send_btn, true, "SEND LOG", "أرسل السجل", Action::ShareCrash),
            ] {
                fill_round(frame, RectF::new(r.x, r.y + depth, r.w, r.h), [br; 4], edge);
                if primary {
                    draw_btn_face(frame, r, [br; 4], pal.accent, None);
                } else {
                    draw_btn_face(frame, r, [br; 4], pal.panel, None);
                }
                let color = if primary { pal.on_accent() } else { pal.label_text() };
                text.draw(
                    frame,
                    i18n::tr(lang, lbl_en, lbl_ar),
                    lsize,
                    color,
                    r.x + r.w / 2.0,
                    r.y + r.h / 2.0 + lsize * 0.35,
                    Align::Center,
                    rtl,
                    true,
                );
                self.hits.push(Hot { rect: r.inflate(4.0 * dp), hit: Hit::Click(act) });
            }
        } else {
            let btn = RectF::new(card_x + pad_x, y, full_w, button_h);
            fill_round(frame, RectF::new(btn.x, btn.y + depth, btn.w, btn.h), [br; 4], edge);
            draw_btn_face(frame, btn, [br; 4], pal.accent, None);
            let lbl = i18n::tr(lang, "GOT IT", "فهمت");
            text.draw(
                frame,
                lbl,
                lsize,
                pal.on_accent(),
                btn.x + btn.w / 2.0,
                btn.y + btn.h / 2.0 + lsize * 0.35,
                Align::Center,
                rtl,
                true,
            );
            self.hits.push(Hot { rect: btn.inflate(4.0 * dp), hit: Hit::Click(Action::CloseHelp) });
        }
    }

    /// Help card from the side menu: how to connect a PC that has no Bluetooth.
    fn draw_help(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
    ) {
        let lang = cfg.lang();
        let title = i18n::tr(lang, "PC has no Bluetooth?", "الكمبيوتر لا يوجد به بلوتوث؟");
        let body = i18n::tr(
            lang,
            "Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron.",
            "استعمل دونغل بلوتوث USB. تعريفه موجود داخل ويندوز، فلا يحتاج الكمبيوتر أي برنامج أو تطبيق. أدخل الدونغل، واضغط اقترن بجهاز كمبيوتر، ثم في ويندوز افتح الإعدادات > Bluetooth والأجهزة > إضافة جهاز واختر Controlatron.",
        );
        self.draw_card(frame, cfg, pal, text, w, h, title, body, false);
    }

    /// First-run tutorial: dim scrim, centered card, 4 pages, SKIP / NEXT / START.
    fn draw_tutorial(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
    ) {
        let lang = cfg.lang();
        let rtl = i18n::rtl(lang);
        let zh = i18n::is_zh(lang);
        let step = self.tutorial.unwrap_or(0).min(3);
        let dp = w.min(h) / 411.43;
        let mut p = Paint::default();
        p.set_color(Color::from_rgba8(0, 0, 0, 0xE6));
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            frame.fill_rect(r, &p, Transform::identity(), None);
        }
        let pages = i18n::tutorial_pages(lang);
        let (title, body) = pages[step];

        let pad_x = 20.0 * dp;
        let pad_top = 18.0 * dp;
        let pad_bottom = 16.0 * dp;
        let card_w = (380.0 * dp).min(w * 0.86);
        let max_text_w = card_w - 2.0 * pad_x;
        let count_size = 11.0 * dp;
        let title_size = 24.0 * dp;
        let body_size = 14.0 * dp;
        let line_h = body_size + 5.0 * dp;

        let lines = wrap_text(text, body, body_size, rtl, zh, max_text_w);
        let body_h = if lines.is_empty() { body_size } else { lines.len() as f32 * line_h - 5.0 * dp };
        let dots_h = 7.0 * dp;
        let btn_depth = 4.0 * dp;
        let button_h = 50.0 * dp;
        let card_h = pad_top + count_size + 6.0 * dp + title_size + 10.0 * dp + body_h
            + 16.0 * dp + dots_h + 16.0 * dp + button_h + pad_bottom;
        let card_x = (w - card_w) / 2.0;
        let card_y = (h - card_h) / 2.0;
        let rad = 26.0 * dp;
        if let Some(path) = round_rect_path(card_x, card_y, card_w, card_h, [rad; 4]) {
            let mut cp = Paint::default();
            cp.anti_alias = true;
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(card_x, card_y),
                Point::from_xy(card_x, card_y + card_h),
                vec![
                    GradientStop::new(0.0, argb(blend(pal.panel, 0xFFFFFFFF, 0.09))),
                    GradientStop::new(1.0, argb(blend(pal.panel, 0xFF000000, 0.16))),
                ],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                cp.shader = sh;
            }
            frame.fill_path(&path, &cp, tiny_skia::FillRule::Winding, Transform::identity(), None);
        }

        let anchor_x = if rtl { card_x + card_w - pad_x } else { card_x + pad_x };
        let align = if rtl { Align::Right } else { Align::Left };
        let mut y = card_y + pad_top;
        let count = format!("{} / 4", step + 1);
        text.draw(frame, &count, count_size, pal.accent, anchor_x, y + count_size, align, rtl, true);
        y += count_size + 6.0 * dp;
        text.draw(frame, title, title_size, pal.text, anchor_x, y + title_size, align, rtl, true);
        y += title_size + 10.0 * dp;
        let quiet = pal.quiet_text();
        for (i, line) in lines.iter().enumerate() {
            let by = y + body_size + i as f32 * line_h;
            text.draw(frame, line, body_size, quiet, anchor_x, by, align, rtl, false);
        }
        y += body_h + 16.0 * dp;

        // Page dots.
        let mut dx = if rtl { card_x + card_w - pad_x } else { card_x + pad_x };
        for i in 0..4 {
            let dw = if i == step { 18.0 * dp } else { 7.0 * dp };
            let x0 = if rtl { dx - dw } else { dx };
            let col = if i == step { pal.accent } else { blend(pal.text, pal.bg, 0.72) };
            fill_round(frame, RectF::new(x0, y, dw, dots_h), [3.5 * dp; 4], col);
            dx += if rtl { -(dw + 5.0 * dp) } else { dw + 5.0 * dp };
        }
        y += dots_h + 16.0 * dp;

        // Actions: SKIP outline + NEXT/START filled.
        let gap = 8.0 * dp;
        let total_w = card_w - 2.0 * pad_x;
        let skip_w = (total_w - gap) * 0.4;
        let next_w = (total_w - gap) * 0.6;
        let content_left = card_x + pad_x;
        let content_right = card_x + card_w - pad_x;
        let (skip_x, next_x) = if rtl {
            (content_right - skip_w, content_left)
        } else {
            (content_left, content_left + skip_w + gap)
        };
        let skip_rect = RectF::new(skip_x, y, skip_w, button_h - btn_depth);
        let next_rect = RectF::new(next_x, y, next_w, button_h - btn_depth);
        let br = 14.0 * dp;
        let skip_edge = if pal.light_panel() {
            blend(pal.panel, 0xFF000000, 0.22)
        } else {
            blend(pal.panel, 0xFF000000, 0.42)
        };
        let next_edge = blend(pal.accent, 0xFF000000, 0.38);
        fill_round(
            frame,
            RectF::new(skip_rect.x, skip_rect.y + btn_depth, skip_w, skip_rect.h),
            [br; 4],
            skip_edge,
        );
        fill_round(frame, skip_rect, [br; 4], pal.surface());
        fill_round(
            frame,
            RectF::new(next_rect.x, next_rect.y + btn_depth, next_w, next_rect.h),
            [br; 4],
            next_edge,
        );
        fill_round(frame, next_rect, [br; 4], pal.accent);
        let skip_lbl = i18n::tutorial_skip(lang);
        let next_lbl = i18n::tutorial_next(lang, step == 3);
        let skip_size = 14.5 * dp;
        let next_size = 15.0 * dp;
        text.draw(
            frame,
            skip_lbl,
            skip_size,
            pal.accent_bright(),
            skip_rect.x + skip_rect.w / 2.0,
            skip_rect.y + skip_rect.h / 2.0 + skip_size * 0.35,
            Align::Center,
            rtl,
            true,
        );
        text.draw(
            frame,
            next_lbl,
            next_size,
            pal.on_accent(),
            next_rect.x + next_rect.w / 2.0,
            next_rect.y + next_rect.h / 2.0 + next_size * 0.35,
            Align::Center,
            rtl,
            true,
        );
        self.hits.push(Hot {
            rect: skip_rect.inflate(4.0 * dp),
            hit: Hit::Click(Action::TutorialSkip),
        });
        self.hits.push(Hot {
            rect: next_rect.inflate(4.0 * dp),
            hit: Hit::Click(Action::TutorialNext),
        });
    }

    /// Layout editor: rings over every control of the pad below; drag a ring
    /// to move the control; bottom bar: Done, Reset, and size -/+ for the
    /// selected control.
    fn draw_layout(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
    ) {
        let lang = cfg.lang();
        let rtl = i18n::rtl(lang);
        let mm = w.min(h);
        let dp = mm / 411.43;
        let g = Geometry::new(w, h, cfg);

        // Soft scrim so the rings read clearly on the pad below.
        let mut sc = Paint::default();
        sc.set_color(Color::from_rgba8(0, 0, 0, 0x4A));
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            frame.fill_rect(r, &sc, Transform::identity(), None);
        }

        // Aligned grid (same step as the drag snap).
        let step = (mm * 0.05).max(1.0);
        let mut gp = Paint::default();
        gp.anti_alias = false;
        gp.set_color(Color::from_rgba8(255, 255, 255, 0x26));
        let lw = (1.0 * dp).max(1.0);
        let mut gx = step;
        while gx < w {
            if let Some(r) = Rect::from_xywh(gx - lw * 0.5, 0.0, lw, h) {
                frame.fill_rect(r, &gp, Transform::identity(), None);
            }
            gx += step;
        }
        let mut gy = step;
        while gy < h {
            if let Some(r) = Rect::from_xywh(0.0, gy - lw * 0.5, w, lw) {
                frame.fill_rect(r, &gp, Transform::identity(), None);
            }
            gy += step;
        }

        // Control rings.
        for id in 1..N_CTL {
            let p = g.pc[id];
            let sel = self.layout_sel == Some(id as i32);
            let rr = p[2] * 1.18;
            if sel {
                fill_circle_color(frame, p[0], p[1], rr, 0x33FFFFFF);
                stroke_circle_color(frame, p[0], p[1], rr, pal.accent_bright(), 4.0 * dp);
                stroke_circle_color(frame, p[0], p[1], rr + 5.0 * dp, pal.accent, 1.6 * dp);
            } else {
                stroke_circle_color(frame, p[0], p[1], rr, 0x99FFFFFF, 2.0 * dp);
            }
        }

        // Title at the top.
        let title = i18n::tr(lang, "Edit layout", "تعديل أماكن الأزرار");
        let tsize = 20.0 * dp;
        let title_w = text.measure(title, tsize, rtl, true) + 28.0 * dp;
        let tx = (w - title_w) / 2.0;
        let ty = mm * 0.035;
        let pr = (tsize + 18.0 * dp) / 2.0;
        fill_round(frame, RectF::new(tx, ty, title_w, pr * 2.0), [pr; 4], pal.surface());
        text.draw(
            frame,
            title,
            tsize,
            pal.text,
            w / 2.0,
            ty + (tsize + 18.0 * dp) / 2.0 + tsize * 0.35,
            Align::Center,
            rtl,
            true,
        );

        // Selected control size value.
        if let Some(id) = self.layout_sel {
            let scale = cfg.layout[(id as usize - 1).min(19)][2];
            let s = format!("{}%", scale);
            let ssize = 14.0 * dp;
            text.draw(
                frame,
                &s,
                ssize,
                pal.accent_bright(),
                w / 2.0,
                h - mm * 0.16,
                Align::Center,
                rtl,
                true,
            );
        }

        // Bottom bar buttons.
        let bh = 46.0 * dp;
        let depth = 3.5 * dp;
        let by = h - bh - mm * 0.035;
        let gap = 8.0 * dp;
        let mut items: Vec<(String, Action, bool)> = Vec::new();
        if self.layout_sel.is_some() {
            items.push(("-".to_string(), Action::LayoutSize(-5), false));
            items.push(("+".to_string(), Action::LayoutSize(5), false));
        }
        items.push((i18n::tr(lang, "Reset layout", "إعادة ضبط الأماكن").to_string(), Action::LayoutReset, false));
        items.push((i18n::tr(lang, "Done", "تم").to_string(), Action::LayoutDone, true));
        let margin = mm * 0.04;
        let small_w = 54.0 * dp;
        let n_small = if self.layout_sel.is_some() { 2 } else { 0 };
        let other_n = items.len() - n_small;
        let fixed = small_w * n_small as f32 + gap * (items.len() - 1) as f32;
        let other_w = ((w - 2.0 * margin - fixed) / other_n as f32).max(60.0 * dp);
        let face_h = bh - depth;
        let mut x = margin;
        let mut rects: Vec<(RectF, Action, bool)> = Vec::new();
        for (i, (_lbl, act, primary)) in items.iter().enumerate() {
            let bw = if i < n_small { small_w } else { other_w };
            rects.push((RectF::new(x, by, bw, face_h), act.clone(), *primary));
            x += bw + gap;
        }
        if rtl {
            // Re-layout positions from the right edge in reading order.
            let mut rx = w - margin;
            for i in 0..items.len() {
                let bw = if i < n_small { small_w } else { other_w };
                rx -= bw;
                rects[i].0.x = rx;
                rx -= gap;
            }
        }
        for (i, (lbl, act, primary)) in items.iter().enumerate() {
            let r = rects[i].0;
            let edge = if *primary {
                b_edge(pal.accent)
            } else {
                edge_neutral(pal)
            };
            let face = if *primary { pal.accent } else { pal.surface() };
            fill_round(frame, RectF::new(r.x, r.y + depth, r.w, r.h), [r.h / 2.0; 4], edge);
            draw_btn_face(frame, r, [r.h / 2.0; 4], face, None);
            let lsize = 14.0 * dp;
            let col = if *primary { pal.on_accent() } else { pal.label_text() };
            text.draw(
                frame,
                lbl,
                lsize,
                col,
                r.x + r.w / 2.0,
                r.y + r.h / 2.0 + lsize * 0.35,
                Align::Center,
                rtl,
                true,
            );
            let _ = act;
            self.hits.push(Hot {
                rect: RectF::new(r.x, r.y, r.w, r.h + depth).inflate(3.0 * dp),
                hit: Hit::Click(act.clone()),
            });
        }
        let _ = (h, 0);
    }

    fn draw_menu(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
        ease: f32,
    ) {
        let rtl = cfg.rtl();
        let mm = w.min(h);
        // Scrim over the pad.
        {
            let a0 = (0xE0 as f32 * ease) as u8;
            let a1 = (0xB4 as f32 * ease) as u8;
            let mut p = Paint::default();
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(0.0, 0.0),
                Point::from_xy(w, h),
                vec![
                    GradientStop::new(0.0, Color::from_rgba8(0, 0, 0, a0)),
                    GradientStop::new(1.0, Color::from_rgba8(0, 0, 0, a1)),
                ],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                p.shader = sh;
            }
            if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
                frame.fill_rect(r, &p, Transform::identity(), None);
            }
        }
        let dp = mm / 411.43;
        let dw = (w * 0.44).max(320.0 * dp).min(w * 0.50);
        let dx = if rtl { w - dw * ease } else { -(dw * (1.0 - ease)) };
        let r = mm * 0.030;
        let radii = if rtl { [r, 0.0, 0.0, r] } else { [0.0, r, r, 0.0] };
        let rect = RectF::new(dx, 0.0, dw, h);
        // Panel gradient.
        if let Some(path) = round_rect_path(rect.x, rect.y, rect.w, rect.h, radii) {
            let mut p = Paint::default();
            p.anti_alias = true;
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(dx + dw, 0.0),
                Point::from_xy(dx, h),
                vec![
                    GradientStop::new(0.0, argb(blend(pal.panel, 0xFFFFFFFF, 0.06))),
                    GradientStop::new(1.0, argb(blend(pal.panel, 0xFF000000, 0.28))),
                ],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                p.shader = sh;
            }
            frame.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), None);
        }

        let pad = 16.0 * dp;
        let area_x = dx + pad;
        let area_w = dw - 2.0 * pad;
        let area_y = 12.0 * dp;
        let area_h = h - area_y - 18.0 * dp;

        let key = ContentKey {
            screen: Screen::Menu,
            tab: 0,
            cfg: *cfg,
            dev_key: self.dev_key.clone(),
            conn_state: self.conn_state,
            conn_sent: 0,
            conn_failed: 0,
            conn_latency: 0,
            conn_link_secs: 0,
            conn_reconnects: 0,
            upd_state: self.upd.state,
            upd_progress: 0,
            upd_version: self.upd.version.clone(),
            upd_asset: String::new(),
            upd_notes: String::new(),
            w: w as u32,
            h: h as u32,
        };
        if self.cache.as_ref().map_or(true, |c| c.key != key) {
            match build_menu_cache(
                cfg,
                pal,
                text,
                self.conn_state,
                &self.conn_host,
                &self.devices,
                &self.names,
                &self.bt_devices,
                self.upd.state,
                w,
                h,
            ) {
                Some(b) => {
                    self.cache = Some(ContentCache {
                        key,
                        buf: b.buf,
                        base: b.base,
                        hits: b.hits,
                        hit_btns: b.hit_btns,
                        btns: b.btns,
                        scroll_max: b.scroll_max,
                        content_h: b.content_h,
                        origin_x: 0.0,
                        origin_y: 0.0,
                        area: b.area,
                        spinner: b.spinner,
                    });
                }
                None => {
                    self.cache = None;
                    return;
                }
            }
        }
        let Some(c) = self.cache.as_ref() else { return };
        let scroll_max = c.scroll_max;
        self.scroll_max = scroll_max;
        self.menu_scroll = self.menu_scroll.clamp(0.0, scroll_max);
        let area = RectF::new(area_x, area_y, area_w, area_h);
        self.content_area = Some(area);
        let scroll = self.menu_scroll;
        let ax = area_x.round() as i32;
        let ay = area_y.round() as i32;
        let dy = (area_y - scroll) as i32;
        blit(
            frame,
            &c.buf,
            ax,
            dy,
            (
                ax,
                ay,
                (area_x + area_w).round() as i32,
                (area_y + area_h).round() as i32,
            ),
        );
        // Hit areas: scrim first, then drawer content.
        self.hits.push(Hot { rect: RectF::new(0.0, 0.0, w, h), hit: Hit::Click(Action::CloseMenu) });
        self.hit_btns.push(None);
        for (i, hot) in c.hits.iter().enumerate() {
            let shifted = RectF::new(
                hot.rect.x + area_x,
                hot.rect.y + area_y - scroll,
                hot.rect.w,
                hot.rect.h,
            );
            let hit = match &hot.hit {
                Hit::Click(a) => Hit::Click(a.clone()),
                Hit::Slider(f, t) => Hit::Slider(
                    *f,
                    RectF::new(t.x + area_x, t.y + area_y - scroll, t.w, t.h),
                ),
            };
            self.hits.push(Hot { rect: shifted, hit });
            self.hit_btns.push(c.hit_btns.get(i).copied().flatten());
        }
        draw_scrollbar(frame, RectF::new(dx, area_y, dw, area_h), scroll, scroll_max, rtl, pal, dp);
        self.draw_press(frame, text, rtl, area_x, area_y - scroll, area);
    }

    fn draw_settings(
        &mut self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
        ease: f32,
    ) {
        let mm = w.min(h);
        let dp = mm / 411.43;
        let tab = self.tab.min(3);
        let key = ContentKey {
            screen: Screen::Settings,
            tab,
            cfg: *cfg,
            dev_key: self.dev_key.clone(),
            conn_state: self.conn_state,
            conn_sent: self.conn_sent,
            conn_failed: self.conn_failed,
            conn_latency: self.conn_latency,
            conn_link_secs: self.conn_link_secs,
            conn_reconnects: self.conn_reconnects,
            upd_state: self.upd.state,
            upd_progress: self.upd.progress,
            upd_version: self.upd.version.clone(),
            upd_asset: self.upd.asset.clone(),
            upd_notes: self.upd.notes.clone(),
            w: w as u32,
            h: h as u32,
        };
        if self.cache.as_ref().map_or(true, |c| c.key != key) {
            match build_settings_cache(
                cfg,
                pal,
                text,
                self.conn_state,
                self.conn_sent,
                self.conn_failed,
                self.conn_latency,
                self.conn_link_secs,
                self.conn_reconnects,
                &self.upd,
                &self.devices,
                &self.names,
                &self.bt_devices,
                tab,
                w,
                h,
            ) {
                Some(b) => {
                                        self.cache = Some(ContentCache {
                        key,
                        buf: b.buf,
                        base: b.base,
                        hits: b.hits,
                        hit_btns: b.hit_btns,
                        btns: b.btns,
                        scroll_max: b.scroll_max,
                        content_h: b.content_h,
                        origin_x: 0.0,
                        origin_y: 0.0,
                        area: b.area,
                        spinner: b.spinner,
                    });
                }
                None => {
                    self.cache = None;
                    return;
                }
            }
        }
        let Some(c) = self.cache.as_ref() else { return };
        let scroll_max = c.scroll_max;
        self.scroll_max = scroll_max;
        self.scroll[tab] = self.scroll[tab].clamp(0.0, scroll_max);
        self.content_area = Some(c.area);
        let scroll = self.scroll[tab];
        let slide = (1.0 - ease) * 26.0 * dp;
        let fw = frame.width() as i32;
        let fh = frame.height() as i32;
        if let Some(base) = c.base.as_ref() {
            if base.width() == frame.width() && base.height() == frame.height() {
                frame.data_mut().copy_from_slice(base.data());
            }
        }
        let dy = (slide - scroll).round() as i32;
        blit(frame, &c.buf, 0, dy, (0, 0, fw, fh));
        if matches!(self.upd.state, UPD_CHECKING | UPD_DOWNLOADING | UPD_INSTALLING) {
            if let Some((sx, sy, sr)) = c.spinner {
                draw_spinner(frame, sx, sy + slide - scroll, sr, pal, dp);
            }
        }
        for (i, hot) in c.hits.iter().enumerate() {
            let shifted = RectF::new(
                hot.rect.x,
                hot.rect.y - scroll + slide,
                hot.rect.w,
                hot.rect.h,
            );
            let hit = match &hot.hit {
                Hit::Click(a) => Hit::Click(a.clone()),
                Hit::Slider(f, t) => Hit::Slider(
                    *f,
                    RectF::new(t.x, t.y - scroll + slide, t.w, t.h),
                ),
            };
            self.hits.push(Hot { rect: shifted, hit });
            self.hit_btns.push(c.hit_btns.get(i).copied().flatten());
        }
        draw_scrollbar(
            frame,
            RectF::new(0.0, 12.0 * dp, w, h - 24.0 * dp),
            scroll,
            scroll_max,
            cfg.rtl(),
            pal,
            dp,
        );
        self.draw_press(frame, text, cfg.rtl(), 0.0, slide - scroll, RectF::new(0.0, 0.0, w, h));
    }
}

/// Slim scroll indicator for menu and settings when the list scrolls.
fn draw_scrollbar(
    frame: &mut Pixmap,
    area: RectF,
    scroll: f32,
    scroll_max: f32,
    rtl: bool,
    pal: &Palette,
    dp: f32,
) {
    if scroll_max <= 1.0 || area.h <= 0.0 {
        return;
    }
    let tw = 3.5 * dp;
    let pad = 5.0 * dp;
    let x = if rtl { area.x + pad } else { area.x + area.w - tw - pad };
    let mut bh = (area.h * area.h / (area.h + scroll_max)).max(28.0 * dp);
    if bh > area.h {
        bh = area.h;
    }
    let frac = (scroll / scroll_max).clamp(0.0, 1.0);
    let y = area.y + (area.h - bh) * frac;
    let c = blend(pal.text, pal.bg, 0.55);
    let mut p = Paint::default();
    p.anti_alias = true;
    p.set_color(Color::from_rgba8(
        ((c >> 16) & 0xFF) as u8,
        ((c >> 8) & 0xFF) as u8,
        (c & 0xFF) as u8,
        125,
    ));
    let half = tw / 2.0;
    if let Some(path) = round_rect_path(x, y, tw, bh, [half, half, half, half]) {
        frame.fill_path(&path, &p, tiny_skia::FillRule::Winding, Transform::identity(), None);
    }
}

fn build_menu_cache(
    cfg: &Config,
    pal: &Palette,
    text: &TextEngine,
    conn_state: i32,
    host: &str,
    devices: &[String; 5],
    names: &[String; 5],
    bt_devices: &[(String, String)],
    upd_state: i32,
    w: f32,
    h: f32,
) -> Option<Built> {
    let lang = cfg.lang();
    let rtl = i18n::rtl(lang);
    let mm = w.min(h);
    let dp = mm / 411.43;
    let dw = (w * 0.44).max(320.0 * dp).min(w * 0.50);
    let pad = 16.0 * dp;
    let area_w = dw - 2.0 * pad;
    let area_y = 12.0 * dp;
    let area_h = h - area_y - 18.0 * dp;
    let mut b = B {
        x: 0.0,
        cw: area_w,
        d: dp,
        rtl,
        lang,
        pal: *pal,
        text,
        cfg,
        devices,
        names,
        bt_devices,
        conn_state,
        host,
        conn_sent: 0,
        conn_failed: 0,
        conn_latency: 0,
        conn_link_secs: 0,
        conn_reconnects: 0,
        upd: UpdateInfo { state: upd_state, ..UpdateInfo::default() },
        spinner: None,
        y: 0.0,
        ws: Vec::new(),
        hits: Vec::new(),
    };
    build_menu(&mut b);
    let content_h = b.y.ceil().max(1.0);
    let max_scroll = (content_h - area_h).max(0.0);
    let btns = collect_btns(&b.ws);
    let hit_btns = collect_hit_btns(&btns, &b.hits);
    let mut buf = Pixmap::new(area_w.ceil().max(1.0) as u32, content_h as u32)?;
    for wi in &b.ws {
        draw_widget(&mut buf, wi, text, rtl);
    }
    Some(Built {
        buf,
        base: None,
        hits: b.hits,
        hit_btns,
        btns,
        scroll_max: max_scroll,
        content_h,
        area: RectF::new(0.0, 0.0, area_w, area_h),
        spinner: b.spinner,
    })
}

fn build_settings_cache(
    cfg: &Config,
    pal: &Palette,
    text: &TextEngine,
    conn_state: i32,
    conn_sent: i32,
    conn_failed: i32,
    conn_latency: i32,
    conn_link_secs: i64,
    conn_reconnects: i32,
    upd: &UpdateInfo,
    devices: &[String; 5],
    names: &[String; 5],
    bt_devices: &[(String, String)],
    tab: usize,
    w: f32,
    h: f32,
) -> Option<Built> {
    let lang = cfg.lang();
    let rtl = i18n::rtl(lang);
    let mm = w.min(h);
    let dp = mm / 411.43;
    let wpx = w.ceil().max(1.0) as u32;
    let hscreen = h.ceil().max(1.0) as u32;
    let mut base = Pixmap::new(wpx, hscreen)?;
    {
        let mut p = Paint::default();
        if let Some(sh) = LinearGradient::new(
            Point::from_xy(w, 0.0),
            Point::from_xy(0.0, h),
            vec![
                GradientStop::new(0.0, argb(blend(pal.panel, 0xFFFFFFFF, 0.06))),
                GradientStop::new(1.0, argb(blend(pal.panel, 0xFF000000, 0.28))),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            p.shader = sh;
        }
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            base.fill_rect(r, &p, Transform::identity(), None);
        }
    }

    let col_w = w.min(620.0 * dp);
    let col_x = (w - col_w) / 2.0;
    let pad_x = col_x + 16.0 * dp;
    let cw = col_w - 32.0 * dp;

    let mut b = B {
        x: pad_x,
        cw,
        d: dp,
        rtl,
        lang,
        pal: *pal,
        text,
        cfg,
        devices,
        names,
        bt_devices,
        conn_state,
        host: "",
        conn_sent,
        conn_failed,
        conn_latency,
        conn_link_secs,
        conn_reconnects,
        upd: upd.clone(),
        spinner: None,
        y: 14.0 * dp,
        ws: Vec::new(),
        hits: Vec::new(),
    };

    // Back pill.
    let pill_h = 38.0 * dp;
    let pill_depth = 3.0 * dp;
    let pill_face_h = pill_h - pill_depth;
    let back_txt = i18n::tr(lang, "Back", "رجوع");
    let back_size = 13.5 * dp;
    let back_arrow = 12.0 * dp;
    let back_tw = b.measure(back_txt, back_size, false);
    let back_w = back_tw + back_arrow + 34.0 * dp;
    let pill_x = if rtl { pad_x + cw - back_w } else { pad_x };
    let pill_y = b.y;
    let pill = RectF::new(pill_x, pill_y, back_w, pill_face_h);
    b.ws.push(W::Btn3d {
        rect: pill,
        radius: pill_face_h / 2.0,
        face: b.neutral_face(),
        edge: b.neutral_edge(),
        depth: pill_depth,
    });
    let group_w = back_arrow + back_tw;
    let group_x = pill_x + (back_w - group_w) / 2.0;
    let pill_cy = pill_y + pill_face_h / 2.0;
    let (chev_cx, text_x, align) = if rtl {
        (group_x + back_tw + back_arrow / 2.0, group_x, Align::Left)
    } else {
        (group_x + back_arrow / 2.0, group_x + back_arrow, Align::Left)
    };
    b.ws.push(W::Chevron {
        cx: chev_cx,
        cy: pill_cy,
        size: 8.0 * dp,
        color: pal.label_text(),
        width: 2.0 * dp,
        dir: if rtl { 1 } else { -1 },
    });
    b.text_at(
        text_x,
        pill_cy + back_size * 0.35,
        back_size,
        pal.label_text(),
        back_txt.to_string(),
        align,
        false,
    );
    b.hits.push(Hot {
        rect: pillow_hit(RectF::new(pill_x, pill_y, back_w, pill_h), dp),
        hit: Hit::Click(Action::GoMenu),
    });

    // Title.
    let title_size = 26.0 * dp;
    let title_base = pill_y + pill_h + 36.0 * dp;
    let title_txt = i18n::tr(lang, "Settings", "الإعدادات");
    if rtl {
        b.text_at(pad_x + cw, title_base, title_size, pal.text, title_txt.to_string(), Align::Right, true);
    } else {
        b.text_at(pad_x, title_base, title_size, pal.text, title_txt.to_string(), Align::Left, true);
    }

    // Breadcrumb pieces drawn separately so Arabic words keep their shape.
    let sub_size = 11.5 * dp;
    let sub_base = title_base + 22.0 * dp;
    let sub_col = pal.quiet_text();
    let names = i18n::theme_names(lang);
    let theme_name = names[cfg.theme.min(names.len() - 1)];
    if rtl {
        let pieces = [
            "R-Controlatron".to_string(),
            " / السمة".to_string(),
            format!(" {theme_name}"),
        ];
        let mut x = pad_x + cw;
        for piece in pieces {
            let pw = b.measure(&piece, sub_size, false);
            b.text_at(x - pw, sub_base, sub_size, sub_col, piece, Align::Left, false);
            x -= pw;
        }
    } else {
        let sub = format!("R-Controlatron  /  {theme_name}");
        b.text_at(pad_x, sub_base, sub_size, sub_col, sub, Align::Left, false);
    }

    // Tabs.
    let tabs_y = sub_base + 13.0 * dp;
    let tabs_h = 46.0 * dp;
    let tabs = RectF::new(pad_x, tabs_y, cw, tabs_h);
    b.ws.push(W::Rect {
        rect: tabs,
        fill: Some(blend(pal.panel, 0xFFFFFFFF, 0.06)),
        border: None,
        radii: [tabs_h / 2.0; 4],
    });
    let tab_labels = [
        i18n::tr(lang, "Pad", "اليد"),
        i18n::tr(lang, "Look", "المظهر"),
        i18n::tr(lang, "Feel", "الإحساس"),
        i18n::tr(lang, "System", "النظام"),
    ];
    let slot_w = cw / 4.0;
    let tab_size = 13.5 * dp;
    let tab_depth = 2.5 * dp;
    let tab_inset = 3.0 * dp;
    let tab_face_h = tabs_h - 2.0 * tab_inset - tab_depth;
    for i in 0..4usize {
        let slot = if rtl { 3 - i } else { i };
        let sx = pad_x + slot as f32 * slot_w;
        let slot_rect = RectF::new(sx, tabs_y, slot_w, tabs_h);
        let on = tab == i;
        let face = RectF::new(
            sx + tab_inset,
            tabs_y + tab_inset,
            slot_w - 2.0 * tab_inset,
            tab_face_h,
        );
        if on {
            b.ws.push(W::Btn3d {
                rect: face,
                radius: tab_face_h / 2.0,
                face: b.accent_face(),
                edge: b.accent_edge(),
                depth: tab_depth,
            });
        } else {
            // Inactive tab: lighter, lower 3D face so every tab looks pressable.
            let idle_face = if pal.light_panel() {
                blend(pal.panel, 0xFF000000, 0.03)
            } else {
                blend(pal.panel, 0xFFFFFFFF, 0.10)
            };
            let idle_edge = if pal.light_panel() {
                blend(pal.panel, 0xFF000000, 0.20)
            } else {
                blend(pal.panel, 0xFF000000, 0.40)
            };
            b.ws.push(W::Btn3d {
                rect: face,
                radius: tab_face_h / 2.0,
                face: idle_face,
                edge: idle_edge,
                depth: tab_depth * 0.6,
            });
        }
        let color = if on { pal.on_accent() } else { pal.label_text() };
        let tab_face_cy = tabs_y + tab_inset + tab_face_h / 2.0;
        let base_y = tab_face_cy + tab_size * 0.35;
        let tab_icons = [IconKind::Pad, IconKind::Look, IconKind::Feel, IconKind::System];
        let isz = 14.0 * dp;
        let igap = 6.0 * dp;
        let tw = b.measure(&tab_labels[i], tab_size, on);
        let start = sx + (slot_w - (isz + igap + tw)) / 2.0;
        b.ws.push(W::Icon {
            kind: tab_icons[i],
            cx: start + isz / 2.0,
            cy: tab_face_cy,
            size: isz,
            color,
            width: 1.7 * dp,
        });
        b.text_at(
            start + isz + igap,
            base_y,
            tab_size,
            color,
            tab_labels[i].to_string(),
            Align::Left,
            on,
        );
        b.hits.push(Hot { rect: slot_rect, hit: Hit::Click(Action::SetTab(i)) });
    }

    // Whole page scrolls, header included.
    b.y = tabs_y + tabs_h + 12.0 * dp;
    build_settings(&mut b, tab);
    let content_h = (b.y + 18.0 * dp).ceil().max(1.0);
    let max_scroll = (content_h - h).max(0.0);
    let btns = collect_btns(&b.ws);
    let hit_btns = collect_hit_btns(&btns, &b.hits);
    let hpx = content_h as u32;
    let mut buf = Pixmap::new(wpx, hpx)?;
    for wi in &b.ws {
        draw_widget(&mut buf, wi, text, rtl);
    }
    Some(Built {
        buf,
        base: Some(base),
        hits: b.hits,
        hit_btns,
        btns,
        scroll_max: max_scroll,
        content_h,
        area: RectF::new(0.0, 0.0, w, h),
        spinner: b.spinner,
    })
}

/// Finds every 3D button in the built widget list and the label or icon
/// widgets that sit on its face.
fn collect_btns(ws: &[W]) -> Vec<BtnFace> {
    let mut out = Vec::new();
    for (i, w) in ws.iter().enumerate() {
        let W::Btn3d { rect, radius, face, edge, depth } = w else { continue };
        let mut parts = Vec::new();
        for w2 in &ws[i + 1..] {
            match w2 {
                W::Btn3d { .. } | W::Rect { .. } | W::Line { .. } | W::Slider { .. } => {
                    break
                }
                W::Switch { x, y, w, h, .. } => {
                    let cx = x + w / 2.0;
                    let cy = y + h / 2.0;
                    if cx >= rect.x
                        && cx <= rect.x + rect.w
                        && cy >= rect.y
                        && cy <= rect.y + rect.h + depth
                    {
                        parts.push(w2.clone());
                    }
                }
                W::Text { x, y, size, .. } => {
                    if *x >= rect.x
                        && *x <= rect.x + rect.w
                        && *y >= rect.y
                        && *y <= rect.y + rect.h + depth + *size * 0.6
                    {
                        parts.push(w2.clone());
                    }
                }
                W::XIcon { cx, cy, .. }
                | W::Chevron { cx, cy, .. }
                | W::Circle { cx, cy, .. }
                | W::Icon { cx, cy, .. } => {
                    if *cx >= rect.x
                        && *cx <= rect.x + rect.w
                        && *cy >= rect.y
                        && *cy <= rect.y + rect.h + depth
                    {
                        parts.push(w2.clone());
                    }
                }
                _ => {}
            }
        }
        out.push(BtnFace {
            rect: *rect,
            radius: *radius,
            face: *face,
            edge: *edge,
            depth: *depth,
            parts,
        });
    }
    out
}

/// Links each hit area to the 3D button it sits on, so a touch on a button
/// can play the pressed animation.
fn collect_hit_btns(btns: &[BtnFace], hits: &[Hot]) -> Vec<Option<usize>> {
    hits.iter()
        .map(|h| {
            let cx = h.rect.x + h.rect.w / 2.0;
            let cy = h.rect.y + h.rect.h / 2.0;
            btns.iter().position(|b| {
                RectF::new(b.rect.x, b.rect.y, b.rect.w, b.rect.h + b.depth)
                    .inflate(2.0)
                    .contains(cx, cy)
            })
        })
        .collect()
}
fn fill_circle_widget(ws: &mut Vec<W>, cx: f32, cy: f32, r: f32, fill: u32, border: Option<(u32, f32)>) {
    ws.push(W::Circle { cx, cy, r, fill: Some(fill), border });
}

fn pillow_hit(rect: RectF, dp: f32) -> RectF {
    rect.inflate(4.0 * dp)
}

// ---- actions applied by the event loop --------------------------------------

pub struct Applied {
    pub changed: bool,
    pub close: bool,
    pub pair: bool,
    pub permission: bool,
    pub update: bool,
    pub reset_stats: bool,
    pub test_haptic: bool,
    pub save_profile: Option<usize>,
    pub load_profile: Option<usize>,
    pub rename_profile: Option<usize>,
    pub delete_profile: Option<usize>,
    pub connect_bt: Option<String>,
    pub share_crash: bool,
    pub share_diag: bool,
}

pub fn apply_action(action: &Action, cfg: &mut Config, ui: &mut Ui) -> Applied {
    let mut changed = false;
    let mut close = false;
    let mut pair = false;
    let mut permission = false;
    let mut update = false;
    let mut reset_stats = false;
    let mut test_haptic = false;
    let mut save_profile = None;
    let mut load_profile = None;
    let mut rename_profile = None;
    let mut delete_profile = None;
    let mut connect_bt = None;
    let mut share_crash = false;
    let mut share_diag = false;
    match action {
        Action::CloseMenu => {
            ui.close();
            close = true;
        }
        Action::GoMenu => {
            ui.go_menu();
        }
        Action::OpenSettings(tab) => {
            ui.open_settings(*tab);
        }
        Action::SetTab(t) => {
            if ui.tab != *t {
                ui.apply_tab(*t);
            }
        }
        Action::Theme(i) => {
            cfg.theme = (*i).min(THEME_BG.len() - 1);
            changed = true;
        }
        Action::ButtonStyle(i) => {
            cfg.button_style = (*i).min(2);
            changed = true;
        }
        Action::StickStyle(v) => {
            cfg.stick_style_override = (*v).clamp(-1, 2);
            changed = true;
        }
        Action::Language(lang) => {
            cfg.lang = i18n::clamp_lang(*lang as i32) as i32;
            changed = true;
        }
        Action::Preset(i) => {
            apply_preset(cfg, *i);
            changed = true;
        }
        Action::SaveProfile(i) => {
            save_profile = Some((*i).min(4));
        }
        Action::LoadProfile(i) => {
            load_profile = Some((*i).min(4));
        }
        Action::RenameProfile(i) => {
            rename_profile = Some((*i).min(4));
        }
        Action::DeleteProfile(i) => {
            delete_profile = Some((*i).min(4));
        }
        Action::ConnectBt(a) => {
            connect_bt = Some(a.clone());
            close = true;
        }
        Action::ShareCrash => {
            share_crash = true;
            ui.crash = false;
            ui.reset_drag();
        }
        Action::ShareDiag => {
            share_diag = true;
        }
        Action::ToggleTurbo(bit) => {
            cfg.turbo_mask ^= 1 << (*bit).min(3);
            changed = true;
        }
        Action::ToggleIdleSnooze => {
            cfg.idle_snooze = !cfg.idle_snooze;
            changed = true;
        }
        Action::ShowTutorial => {
            cfg.seen_intro = false;
            ui.open_tutorial();
            changed = true;
        }
        Action::ResetStats => {
            reset_stats = true;
        }
        Action::TestHaptic => {
            test_haptic = true;
        }
        Action::ToggleFloating => {
            cfg.floating_stick = !cfg.floating_stick;
            changed = true;
        }
        Action::ToggleInvertX => {
            cfg.invert_x = !cfg.invert_x;
            changed = true;
        }
        Action::ToggleInvertY => {
            cfg.invert_y = !cfg.invert_y;
            changed = true;
        }
        Action::ResetAll => {
            let seen = cfg.seen_intro;
            let lang = cfg.lang;
            *cfg = Config::default();
            cfg.seen_intro = seen;
            cfg.lang = lang;
            changed = true;
        }
        Action::Pairing => {
            pair = true;
        }
        Action::GrantPermission => {
            permission = true;
        }
        Action::OpenHelp => {
            ui.open_help();
        }
        Action::CloseHelp => {
            ui.help = false;
            ui.crash = false;
            ui.reset_drag();
        }
        Action::UpdateNow => {
            update = true;
        }
        Action::Curve(i) => {
            cfg.curve = (*i).clamp(0, 3) as i32;
            changed = true;
        }
        Action::ReportRate(i) => {
            cfg.report_rate = (*i).clamp(0, 2) as i32;
            changed = true;
        }
        Action::ToggleHaptics => {
            cfg.haptics = !cfg.haptics;
            changed = true;
        }
        Action::ToggleSwapFace => {
            cfg.swap_face = !cfg.swap_face;
            changed = true;
        }
        Action::ToggleSwapSticks => {
            cfg.swap_sticks = !cfg.swap_sticks;
            changed = true;
        }
        Action::ToggleSwapTriggers => {
            cfg.swap_triggers = !cfg.swap_triggers;
            changed = true;
        }
        Action::ToggleKeepScreenOn => {
            cfg.keep_screen_on = !cfg.keep_screen_on;
            changed = true;
        }
        Action::ToggleMenuLeft => {
            cfg.menu_left = !cfg.menu_left;
            changed = true;
        }
        Action::ToggleSplash => {
            cfg.show_splash = !cfg.show_splash;
            changed = true;
        }
        Action::OpenLayout => {
            ui.open_layout();
        }
        Action::LayoutDone => {
            ui.layout_sel = None;
            ui.layout_drag = None;
            ui.open_settings(0);
        }
        Action::LayoutReset => {
            cfg.layout = [[0, 0, 100]; 20];
            changed = true;
        }
        Action::LayoutSize(delta) => {
            if let Some(id) = ui.layout_sel {
                let idx = (id as usize - 1).min(19);
                let cur = cfg.layout[idx][2];
                cfg.layout[idx][2] = (cur as i32 + *delta).clamp(50, 200) as i16;
                changed = true;
            }
        }
        Action::TutorialNext => {
            if let Some(step) = ui.tutorial {
                if step + 1 >= 4 {
                    ui.close_tutorial();
                    cfg.seen_intro = true;
                    changed = true;
                } else {
                    ui.tutorial = Some(step + 1);
                }
            }
        }
        Action::TutorialSkip => {
            ui.close_tutorial();
            cfg.seen_intro = true;
            changed = true;
        }
    }
    Applied {
        changed,
        close,
        pair,
        permission,
        update,
        reset_stats,
        test_haptic,
        save_profile,
        load_profile,
        rename_profile,
        delete_profile,
        connect_bt,
        share_crash,
        share_diag,
    }
}
