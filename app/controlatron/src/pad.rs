//! Pad rendering: direct port of the Java v8.1 PadView canvas drawing.

use tiny_skia::{
    Color, FillRule, FilterQuality, GradientStop, LineCap, LineJoin, LinearGradient, Paint,
    PathBuilder, Pixmap, Point, RadialGradient, Rect, SpreadMode, Stroke, Transform,
};
use android_activity::AndroidApp;

use crate::art::{draw_bitmap, fill_circle, stroke_circle, Assets};
use crate::config::{argb, blend, Config, Palette};
use crate::geom::*;
use crate::i18n;
use crate::input::Input;
use crate::text::TextEngine;

const ROUND_K: f32 = 0.552_284_8;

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

/// Experimental 3D pad buttons: a raised face with a coloured rim, a darker
/// lip and a soft shadow. D-pad keys get a rounded-square base, shoulders a
/// pill and the other keys a circle. The original glyph art sits on top so
/// the real button face stays visible.
fn draw_glyph_3d(
    pix: &mut Pixmap,
    assets: &Assets,
    pal: &Palette,
    ctl: i32,
    bmp_idx: usize,
    x: f32,
    y: f32,
    r: f32,
    on: bool,
    off: [f32; 2],
) {
    let (face_col, edge_col) = match ctl {
        C_A => (0xFF34D399u32, 0xFF0E8A5Cu32),
        C_B => (0xFFF87171u32, 0xFFB02A2Au32),
        C_X => (0xFF60A5FAu32, 0xFF2563EBu32),
        C_Y => (0xFFFBBF24u32, 0xFFB45309u32),
        _ => {
            let f = if pal.light_panel() {
                blend(pal.panel, 0xFF000000, 0.12)
            } else {
                blend(pal.panel, 0xFFFFFFFF, 0.30)
            };
            (f, blend(f, 0xFF000000, 0.52))
        }
    };
    let pill = matches!(ctl, C_L | C_R | C_ZL | C_ZR);
    let dpad = matches!(ctl, C_UP | C_RIGHT | C_DOWN | C_LEFT);
    let small = matches!(ctl, C_PLUS | C_MINUS | C_HOME | C_CAPTURE | C_L3 | C_R3);
    let depth = r * if pill { 0.24 } else if dpad { 0.22 } else if small { 0.34 } else { 0.26 };
    let depth = depth.max(2.0);
    // Real 3D press: the face tilts toward the side of the touch point.
    // Pressing the top edge sends the top edge in; the dark lip stays below
    // and shows on the opposite side. A centre touch sinks straight down.
    let press = if on { depth * 0.62 } else { 0.0 };
    let (ox, oy) = if on {
        let l = (off[0] * off[0] + off[1] * off[1]).sqrt();
        if l > 0.05 {
            let k = l.min(1.0) / l;
            (off[0] * k * press, off[1] * k * press)
        } else {
            (0.0, press * 0.55)
        }
    } else {
        (0.0, 0.0)
    };
    let fx = x + ox;
    let fy = y + oy;
    let lip_shift = if on { depth * 0.86 } else { depth };

    let mut shadow = Paint::default();
    shadow.anti_alias = true;
    shadow.set_color(Color::from_rgba8(0, 0, 0, if on { 0x40 } else { 0x60 }));

    let top_hi = if on { 0.08 } else { 0.38 };
    let bot_dark = if on { 0.26 } else { 0.20 };

    let (bw, bh, brad) = if pill {
        (r * 2.36, r * 1.82, r * 0.84)
    } else if dpad {
        (r * 2.26, r * 2.26, r * 0.62)
    } else {
        (0.0, 0.0, 0.0)
    };

    if bw > 0.0 {
        let base_x = x - bw / 2.0;
        let bx = fx - bw / 2.0;
        if let Some(path) = round_rect_path(base_x, y + depth * 1.18 - bh / 2.0, bw, bh, brad) {
            pix.fill_path(&path, &shadow, FillRule::Winding, Transform::identity(), None);
        }
        if let Some(path) = round_rect_path(base_x, y + lip_shift - bh / 2.0, bw, bh, brad) {
            let mut lp = Paint::default();
            lp.anti_alias = true;
            lp.set_color(argb(edge_col));
            pix.fill_path(&path, &lp, FillRule::Winding, Transform::identity(), None);
        }
        if let Some(path) = round_rect_path(bx, fy - bh / 2.0, bw, bh, brad) {
            let mut fp = Paint::default();
            fp.anti_alias = true;
            if let Some(sh) = LinearGradient::new(
                Point::from_xy(fx, fy - bh / 2.0),
                Point::from_xy(fx, fy + bh / 2.0),
                vec![
                    GradientStop::new(0.0, argb(blend(face_col, 0xFFFFFFFF, top_hi))),
                    GradientStop::new(0.52, argb(face_col)),
                    GradientStop::new(1.0, argb(blend(face_col, 0xFF000000, bot_dark))),
                ],
                SpreadMode::Pad,
                Transform::identity(),
            ) {
                fp.shader = sh;
            }
            pix.fill_path(&path, &fp, FillRule::Winding, Transform::identity(), None);
            // Thin light rim inset along the face edge.
            let inset = r * 0.07;
            if let Some(rim) = round_rect_path(
                bx + inset,
                fy - bh / 2.0 + inset,
                bw - inset * 2.0,
                bh - inset * 2.0,
                (brad - inset).max(0.0),
            ) {
                let mut rp = Paint::default();
                rp.anti_alias = true;
                rp.set_color(Color::from_rgba8(255, 255, 255, if on { 0x24 } else { 0x3C }));
                let stroke = Stroke {
                    width: 1.3f32.max(r * 0.045),
                    line_cap: LineCap::Round,
                    ..Default::default()
                };
                pix.stroke_path(&rim, &rp, &stroke, Transform::identity(), None);
            }
        }
    } else {
        let br = r * 1.22;
        fill_circle(pix, x, y + depth * 1.18, br * 1.02, &shadow);
        let mut lp = Paint::default();
        lp.anti_alias = true;
        lp.set_color(argb(edge_col));
        fill_circle(pix, x, y + lip_shift, br, &lp);
        let mut fp = Paint::default();
        fp.anti_alias = true;
        if let Some(sh) = RadialGradient::new(
            Point::from_xy(fx - br * 0.38, fy - br * 0.46),
            Point::from_xy(fx, fy),
            br * 1.75,
            vec![
                GradientStop::new(0.0, argb(blend(face_col, 0xFFFFFFFF, if on { 0.10 } else { 0.44 }))),
                GradientStop::new(0.55, argb(face_col)),
                GradientStop::new(1.0, argb(blend(face_col, 0xFF000000, bot_dark))),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            fp.shader = sh;
        }
        fill_circle(pix, fx, fy, br, &fp);
        // Soft specular dot near the top-left of the cap.
        let mut spec = Paint::default();
        spec.anti_alias = true;
        spec.set_color(Color::from_rgba8(255, 255, 255, if on { 0x20 } else { 0x40 }));
        fill_circle(pix, fx - br * 0.36, fy - br * 0.42, br * 0.17, &spec);
    }

    if let Some(b) = assets.get(bmp_idx) {
        let size = r * 2.06;
        draw_bitmap(
            pix,
            b,
            fx,
            fy,
            size,
            FilterQuality::Bilinear,
            if on { 0.88 } else { 1.0 },
        );
    }
    if on {
        let mut ring = Paint::default();
        ring.anti_alias = true;
        ring.set_color(Color::from_rgba8(255, 255, 255, 0x48));
        stroke_circle(pix, fx, fy, r * 0.98, &ring, 1.5f32.max(r * 0.06));
    }
}

fn draw_glyph(
    pix: &mut Pixmap,
    assets: &Assets,
    g: &Geometry,
    cfg: &Config,
    pal: &Palette,
    ctl: i32,
    bmp_idx: usize,
    on: bool,
    off: [f32; 2],
) {
    let p = g.pc[ctl as usize];
    let (x, y, r) = (p[0], p[1], p[2]);
    if cfg.buttons3d {
        draw_glyph_3d(pix, assets, pal, ctl, bmp_idx, x, y, r, on, off);
        return;
    }
    if on {
        let mut white = Paint::default();
        white.anti_alias = true;
        white.set_color(Color::from_rgba8(255, 255, 255, 85));
        fill_circle(pix, x, y, r * 1.22, &white);
    }
    if let Some(b) = assets.get(bmp_idx) {
        draw_bitmap(pix, b, x, y, r * 2.15, FilterQuality::Bilinear, 1.0);
    }
}

fn stick_style(cfg: &Config) -> usize {
    if cfg.stick_style_override >= 0 {
        cfg.stick_style_override.min(2) as usize
    } else {
        cfg.button_style.min(2)
    }
}

fn draw_stick_base(
    pix: &mut Pixmap,
    assets: &Assets,
    cfg: &Config,
    pal: &Palette,
    x: f32,
    y: f32,
    r: f32,
) {
    let style = stick_style(cfg);
    if let Some(b) = assets.get(assets.st_base[style]) {
        draw_bitmap(pix, b, x, y, r * 2.26, FilterQuality::Nearest, 1.0);
        return;
    }
    let mut fill = Paint::default();
    fill.anti_alias = true;
    fill.set_color(argb(blend(pal.panel, 0xFF000000, 0.30)));
    fill_circle(pix, x, y, r, &fill);
    let mut ring = Paint::default();
    ring.anti_alias = true;
    ring.set_color(argb(blend(pal.accent, 0xFFFFFFFF, 0.20)));
    stroke_circle(pix, x, y, r, &ring, 2.0);
}

fn draw_knob(
    pix: &mut Pixmap,
    assets: &Assets,
    cfg: &Config,
    pal: &Palette,
    x: f32,
    y: f32,
    r: f32,
) {
    let style = stick_style(cfg);
    if let Some(b) = assets.get(assets.st_knob[style]) {
        draw_bitmap(pix, b, x, y, r * 2.40, FilterQuality::Nearest, 1.0);
        return;
    }
    let mut fill = Paint::default();
    fill.anti_alias = true;
    fill.set_color(argb(blend(pal.accent, pal.panel, 0.34)));
    fill_circle(pix, x, y, r, &fill);
    let mut ring = Paint::default();
    ring.anti_alias = true;
    ring.set_color(argb(blend(pal.accent, 0xFFFFFFFF, 0.34)));
    stroke_circle(pix, x, y, r * 0.94, &ring, 2.0);
}

pub fn button_list(assets: &Assets, cfg: &Config) -> [(i32, usize); 18] {
    let style = cfg.button_style.min(2);
    let face = assets.face[style];
    let sys = assets.sys[style];
    let d = assets.dpad;
    [
        (C_UP, d[0]),
        (C_RIGHT, d[1]),
        (C_DOWN, d[2]),
        (C_LEFT, d[3]),
        (C_X, face[0]),
        (C_Y, face[1]),
        (C_A, face[2]),
        (C_B, face[3]),
        (C_L, sys[0]),
        (C_R, sys[1]),
        (C_ZL, sys[2]),
        (C_ZR, sys[3]),
        (C_MINUS, sys[4]),
        (C_PLUS, sys[5]),
        (C_HOME, sys[6]),
        (C_CAPTURE, sys[7]),
        (C_L3, assets.l3),
        (C_R3, assets.r3),
    ]
}

/// Bounding box of one dynamic element drawn over the static pad layer.
#[derive(Clone, Copy, PartialEq)]
struct DrawItem {
    cx: f32,
    cy: f32,
    half: f32,
}

/// Snapshot of what the last pad frame drew: pressed buttons and, for each
/// stick, the floating base (when shown) and the knob.
#[derive(Clone, PartialEq)]
struct DynState {
    pressed: [bool; N_CTL],
    sticks: [[Option<DrawItem>; 2]; 2],
}

fn item_rect(it: DrawItem) -> [f32; 4] {
    [it.cx - it.half, it.cy - it.half, it.cx + it.half, it.cy + it.half]
}

fn rects_touch(a: [f32; 4], b: [f32; 4]) -> bool {
    a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3]
}

pub struct Renderer {
    pub w: u32,
    pub h: u32,
    pub static_layer: Option<Pixmap>,
    pub frame: Option<Pixmap>,
    asset_store: Assets,
    pub text: TextEngine,
    pub cfg: Config,
    dyn_prev: Option<DynState>,
    dyn_w: f32,
    dyn_h: f32,
    win_geom: (i32, i32),
}

impl Renderer {
    pub fn new(cfg: Config) -> Self {
        Self {
            w: 0,
            h: 0,
            static_layer: None,
            frame: None,
            asset_store: Assets::new(),
            text: TextEngine::new(),
            cfg,
            dyn_prev: None,
            dyn_w: 0.0,
            dyn_h: 0.0,
            win_geom: (0, 0),
        }
    }

    /// The native window can be replaced after a pause/resume, so set the
    /// buffer geometry again on the next present.
    pub fn invalidate_window(&mut self) {
        self.win_geom = (0, 0);
    }

    pub fn assets(&self) -> &Assets {
        &self.asset_store
    }

    pub fn invalidate_static(&mut self) {
        self.static_layer = None;
        self.dyn_prev = None;
    }

    pub fn resize(&mut self, w: u32, h: u32) {
        if w == 0 || h == 0 || (w == self.w && h == self.h) {
            return;
        }
        self.w = w;
        self.h = h;
        self.frame = Pixmap::new(w, h);
        self.static_layer = None;
        self.dyn_prev = None;
        log::info!("resize {w}x{h}");
    }

    fn build_static(&mut self, g: &Geometry) {
        let w = self.w as f32;
        let h = self.h as f32;
        let mm = g.mm;
        let cfg = self.cfg;
        let pal = cfg.palette();
        let Some(mut pixmap) = Pixmap::new(self.w, self.h) else {
            return;
        };

        pixmap.fill(argb(pal.bg));

        // Vertical deck gradient bg() -> bgBottom().
        let mut deck = Paint::default();
        deck.anti_alias = true;
        if let Some(shader) = LinearGradient::new(
            Point::from_xy(0.0, 0.0),
            Point::from_xy(0.0, h),
            vec![
                GradientStop::new(0.0, argb(pal.bg)),
                GradientStop::new(1.0, argb(pal.bg2)),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            deck.shader = shader;
        }
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            pixmap.fill_rect(r, &deck, Transform::identity(), None);
        }

        // Radial glow: centre (w*0.5, h*0.30), radius max(w,h)*0.74.
        let radius = w.max(h) * 0.74;
        let mut glow = Paint::default();
        glow.anti_alias = true;
        let glow_c = blend(pal.accent, pal.bg, 0.72);
        if let Some(shader) = RadialGradient::new(
            Point::from_xy(w * 0.5, h * 0.30),
            Point::from_xy(w * 0.5, h * 0.30),
            radius,
            vec![
                GradientStop::new(0.0, argb(glow_c)),
                GradientStop::new(
                    1.0,
                    Color::from_rgba8(
                        ((glow_c >> 16) & 0xFF) as u8,
                        ((glow_c >> 8) & 0xFF) as u8,
                        (glow_c & 0xFF) as u8,
                        0,
                    ),
                ),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            glow.shader = shader;
        }
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            pixmap.fill_rect(r, &glow, Transform::identity(), None);
        }

        // Real 3D stick wells.
        let ls = g.pc[C_LSTICK as usize];
        let rs = g.pc[C_RSTICK as usize];
        draw_stick_base(&mut pixmap, &self.asset_store, &cfg, &pal, ls[0], ls[1], ls[2]);
        draw_stick_base(&mut pixmap, &self.asset_store, &cfg, &pal, rs[0], rs[1], rs[2]);

        // Buttons: D-pad, face, shoulders, system keys, L3/R3.
        for (ctl, bmp) in button_list(&self.asset_store, &cfg) {
            draw_glyph(&mut pixmap, &self.asset_store, g, &cfg, &pal, ctl, bmp, false, [0.0, 0.0]);
        }

        // MENU button: raised 3D gradient disc with a darker lip and white bars.
        let mr = g.menu_r;
        let mcx = g.menu_x;
        let mcy = g.menu_y;
        let mdepth = (mr * 0.18).max(mm * 0.008);
        let mut mshadow = Paint::default();
        mshadow.anti_alias = true;
        mshadow.set_color(Color::from_rgba8(0, 0, 0, 0x66));
        fill_circle(&mut pixmap, mcx, mcy + mdepth * 1.35, mr * 1.04, &mshadow);

        let mut mlip = Paint::default();
        mlip.anti_alias = true;
        mlip.set_color(argb(blend(pal.accent, 0xFF000000, 0.40)));
        fill_circle(&mut pixmap, mcx, mcy + mdepth, mr, &mlip);

        let face_cy = mcy - mdepth * 0.15;
        let mut mface = Paint::default();
        mface.anti_alias = true;
        if let Some(shader) = RadialGradient::new(
            Point::from_xy(mcx - mr * 0.38, face_cy - mr * 0.48),
            Point::from_xy(mcx, face_cy),
            mr * 1.55,
            vec![
                GradientStop::new(0.0, argb(blend(pal.accent, 0xFFFFFFFF, 0.42))),
                GradientStop::new(0.55, argb(pal.accent)),
                GradientStop::new(1.0, argb(blend(pal.accent, 0xFF000000, 0.22))),
            ],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            mface.shader = shader;
        }
        fill_circle(&mut pixmap, mcx, face_cy, mr * 0.93, &mface);

        let lw = mr * 0.90;
        let bar_w = (mr * 0.17).max(2.0);
        let mut lines = PathBuilder::new();
        for i in -1..=1 {
            let yy = face_cy + i as f32 * mr * 0.34;
            lines.move_to(mcx - lw / 2.0, yy);
            lines.line_to(mcx + lw / 2.0, yy);
        }
        if let Some(path) = lines.finish() {
            let mut line_paint = Paint::default();
            line_paint.anti_alias = true;
            line_paint.set_color(Color::WHITE);
            let stroke = Stroke {
                width: bar_w,
                line_cap: LineCap::Round,
                line_join: LineJoin::Round,
                ..Default::default()
            };
            pixmap.stroke_path(&path, &line_paint, &stroke, Transform::identity(), None);
        }

        // MENU label, baseline under the disc. Text uses the current language.
        let lang = cfg.lang();
        let label = if cfg.focus_mode {
            i18n::tr(lang, "TAP TO EXIT", "اضغط للخروج")
        } else {
            i18n::tr(lang, "MENU", "القائمة")
        };
        self.text.draw_pad_label(
            &mut pixmap,
            label,
            mm * 0.013,
            blend(pal.text, pal.bg, 0.20),
            g.menu_x,
            g.menu_y + g.menu_r + mm * 0.024,
            cfg.rtl(),
        );

        self.static_layer = Some(pixmap);
        self.dyn_prev = None;
    }

    fn draw_one_stick(
        frame: &mut Pixmap,
        assets: &Assets,
        cfg: &Config,
        pal: &Palette,
        g: &Geometry,
        input: &Input,
        s: usize,
    ) {
        let p = g.pc[if s == 0 { C_LSTICK } else { C_RSTICK } as usize];
        if cfg.floating_stick {
            if input.st_owner[s] >= 0 {
                draw_stick_base(frame, assets, cfg, pal, input.st_base_x[s], input.st_base_y[s], p[2]);
                draw_knob(frame, assets, cfg, pal, input.st_knob_x[s], input.st_knob_y[s], p[2] * 0.60);
            } else {
                draw_knob(frame, assets, cfg, pal, p[0], p[1], p[2] * 0.60);
            }
        } else {
            let (vx, vy) = if s == 0 { (input.lx, input.ly) } else { (input.rx, input.ry) };
            let vx = if cfg.invert_x { -vx } else { vx };
            let vy = if cfg.invert_y { -vy } else { vy };
            let travel = p[2]
                * if cfg.stick_free { 0.55 + cfg.stick_free_pct as f32 * 0.008 } else { 0.55 };
            draw_knob(frame, assets, cfg, pal, p[0] + vx * travel, p[1] + vy * travel, p[2] * 0.60);
        }
    }

    /// Draws the pad (static + sticks + pressed buttons) into the frame.
    ///
    /// With `force` the whole static layer is copied and every dynamic item is
    /// redrawn. Without it only the regions that changed since the last pad
    /// frame are restored from the static layer and repainted, so a stick drag
    /// or a button press touches a few hundred pixels instead of the full
    /// 2400x1080 frame.
    pub fn draw_pad(&mut self, g: &Geometry, input: &Input, force: bool) {
        if self.static_layer.is_none() {
            self.build_static(g);
        }
        let cfg = self.cfg;
        let pal = cfg.palette();
        let assets = &self.asset_store;
        let Some(static_layer) = self.static_layer.as_ref() else {
            return;
        };
        let Some(frame) = self.frame.as_mut() else {
            return;
        };
        let cur = current_dyn(&cfg, g, input);
        let same_geo = self.dyn_w == g.w && self.dyn_h == g.h;
        let full = force || !same_geo || self.dyn_prev.is_none();
        if full {
            frame.data_mut().copy_from_slice(static_layer.data());
            for s in 0..2 {
                Self::draw_one_stick(frame, assets, &cfg, &pal, g, input, s);
            }
            for (ctl, bmp) in button_list(assets, &cfg) {
                if input.pressed[ctl as usize] {
                    draw_glyph(
                        frame,
                        assets,
                        g,
                        &cfg,
                        &pal,
                        ctl,
                        bmp,
                        true,
                        input.press_off[ctl as usize],
                    );
                }
            }
            self.dyn_prev = Some(cur);
            self.dyn_w = g.w;
            self.dyn_h = g.h;
            return;
        }
        let prev = self.dyn_prev.as_ref().unwrap();
        if *prev == cur {
            return;
        }
        // Dirty boxes: every dynamic element that moved, appeared or vanished.
        let mut rects: Vec<[f32; 4]> = Vec::with_capacity(12);
        let mut stick_dirty = [false; 2];
        for s in 0..2 {
            for k in 0..2 {
                if prev.sticks[s][k] != cur.sticks[s][k] {
                    stick_dirty[s] = true;
                    if let Some(it) = prev.sticks[s][k] {
                        rects.push(item_rect(it));
                    }
                    if let Some(it) = cur.sticks[s][k] {
                        rects.push(item_rect(it));
                    }
                }
            }
        }
        let mut btn_dirty = [false; N_CTL];
        for ctl in C_L3..=C_CAPTURE {
            let i = ctl as usize;
            if prev.pressed[i] != cur.pressed[i] {
                btn_dirty[i] = true;
                let p = g.pc[i];
                rects.push(item_rect(DrawItem { cx: p[0], cy: p[1], half: p[2] * 1.35 + 8.0 }));
            }
        }
        for r in &rects {
            copy_region(frame, static_layer, *r);
        }
        // Repaint changed items and anything an unchanged item shares pixels
        // with, in the same order as a full frame (sticks, then buttons).
        for s in 0..2 {
            let mut need = stick_dirty[s];
            if !need {
                for k in 0..2 {
                    if let Some(it) = cur.sticks[s][k] {
                        let a = item_rect(it);
                        if rects.iter().any(|r| rects_touch(a, *r)) {
                            need = true;
                        }
                    }
                }
            }
            if need {
                Self::draw_one_stick(frame, assets, &cfg, &pal, g, input, s);
            }
        }
        for (ctl, bmp) in button_list(assets, &cfg) {
            let i = ctl as usize;
            if !input.pressed[i] {
                continue;
            }
            let mut need = btn_dirty[i];
            if !need {
                let p = g.pc[i];
                let a = item_rect(DrawItem { cx: p[0], cy: p[1], half: p[2] * 1.35 + 8.0 });
                need = rects.iter().any(|r| rects_touch(a, *r));
            }
            if need {
                draw_glyph(
                    frame,
                    assets,
                    g,
                    &cfg,
                    &pal,
                    ctl,
                    bmp,
                    true,
                    input.press_off[i],
                );
            }
        }
        self.dyn_prev = Some(cur);
    }

    pub fn present(&mut self, app: &AndroidApp) {
        let Some(window) = app.native_window() else {
            return;
        };
        let Some(pixmap) = self.frame.as_ref() else {
            return;
        };
        let ptr = window.ptr().as_ptr();
        unsafe {
            if self.win_geom != (self.w as i32, self.h as i32) {
                ndk_sys::ANativeWindow_setBuffersGeometry(
                    ptr,
                    self.w as i32,
                    self.h as i32,
                    WINDOW_FORMAT_RGBA_8888,
                );
                self.win_geom = (self.w as i32, self.h as i32);
            }
            let mut buf: ndk_sys::ANativeWindow_Buffer = std::mem::zeroed();
            if ndk_sys::ANativeWindow_lock(ptr, &mut buf, std::ptr::null_mut()) != 0 {
                return;
            }
            let bw = (buf.width as u32).min(pixmap.width()) as usize;
            let bh = (buf.height as u32).min(pixmap.height()) as usize;
            let stride = buf.stride as usize;
            let base = buf.bits as *mut u32;
            let src = pixmap.data();
            let sw = pixmap.width() as usize;
            // Frame pixels and RGBA_8888 window rows have the same byte order
            // on little-endian Android, so each row is one memcpy.
            if stride >= bw {
                for y in 0..bh {
                    let row = base.add(y * stride) as *mut u8;
                    let line = src.as_ptr().add(y * sw * 4);
                    std::ptr::copy_nonoverlapping(line, row, bw * 4);
                }
            } else {
                for y in 0..bh {
                    let row = base.add(y * stride);
                    let line = &src[y * sw * 4..y * sw * 4 + bw * 4];
                    std::ptr::copy_nonoverlapping(line.as_ptr(), row as *mut u8, bw * 4);
                }
            }
            ndk_sys::ANativeWindow_unlockAndPost(ptr);
        }
    }
}

const WINDOW_FORMAT_RGBA_8888: i32 = 1;

/// Snapshot of the dynamic pad elements for the given input state.
fn current_dyn(cfg: &Config, g: &Geometry, input: &Input) -> DynState {
    let mut pressed = [false; N_CTL];
    pressed.copy_from_slice(&input.pressed);
    let mut sticks = [[None, None]; 2];
    for s in 0..2 {
        let p = g.pc[if s == 0 { C_LSTICK } else { C_RSTICK } as usize];
        let r = p[2];
        // Knob bitmap is 2.40 * knob radius (0.60 r) wide; base is 2.26 r.
        let knob_half = r * 0.60 * 1.20 + 6.0;
        let base_half = r * 1.13 + 6.0;
        if cfg.floating_stick {
            if input.st_owner[s] >= 0 {
                sticks[s][0] = Some(DrawItem {
                    cx: input.st_base_x[s],
                    cy: input.st_base_y[s],
                    half: base_half,
                });
                sticks[s][1] = Some(DrawItem {
                    cx: input.st_knob_x[s],
                    cy: input.st_knob_y[s],
                    half: knob_half,
                });
            } else {
                sticks[s][1] = Some(DrawItem { cx: p[0], cy: p[1], half: knob_half });
            }
        } else {
            let (vx, vy) = if s == 0 { (input.lx, input.ly) } else { (input.rx, input.ry) };
            let vx = if cfg.invert_x { -vx } else { vx };
            let vy = if cfg.invert_y { -vy } else { vy };
            let travel = r
                * if cfg.stick_free { 0.55 + cfg.stick_free_pct as f32 * 0.008 } else { 0.55 };
            sticks[s][1] = Some(DrawItem {
                cx: p[0] + vx * travel,
                cy: p[1] + vy * travel,
                half: knob_half,
            });
        }
    }
    DynState { pressed, sticks }
}

/// Copies one rectangle of the static layer into the frame (same size).
fn copy_region(frame: &mut Pixmap, src: &Pixmap, r: [f32; 4]) {
    let fw = frame.width() as i32;
    let fh = frame.height() as i32;
    if src.width() as i32 != fw || src.height() as i32 != fh {
        return;
    }
    let x0 = (r[0].floor() as i32).clamp(0, fw);
    let y0 = (r[1].floor() as i32).clamp(0, fh);
    let x1 = (r[2].ceil() as i32).clamp(0, fw);
    let y1 = (r[3].ceil() as i32).clamp(0, fh);
    if x0 >= x1 || y0 >= y1 {
        return;
    }
    let row_bytes = (x1 - x0) as usize * 4;
    let fdata = frame.data_mut();
    let sdata = src.data();
    for y in y0..y1 {
        let start = ((y * fw + x0) * 4) as usize;
        fdata[start..start + row_bytes].copy_from_slice(&sdata[start..start + row_bytes]);
    }
}
