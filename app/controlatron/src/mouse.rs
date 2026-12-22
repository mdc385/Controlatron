//! Mouse mode: the phone works as a Bluetooth HID mouse.
//!
//! Touch rules:
//!   - one finger drag on the pad moves the cursor
//!   - one finger tap = left click
//!   - two finger drag = wheel scroll
//!   - two finger tap = right click
//!   - the two bottom buttons hold left / right click
//!   - the top corner button opens the app menu

use std::time::Instant;

use android_activity::input::{MotionAction, MotionEvent};
use tiny_skia::{
    Color, FillRule, GradientStop, LineCap, LinearGradient, Paint, PathBuilder, Pixmap, Point, Rect,
    SpreadMode, Stroke, Transform,
};

use crate::config::{argb, blend, Config, Palette};
use crate::i18n;
use crate::text::{Align, TextEngine};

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

fn fill_round(pix: &mut Pixmap, x: f32, y: f32, w: f32, h: f32, r: f32, color: u32) {
    if let Some(path) = round_rect_path(x, y, w, h, r) {
        let mut p = Paint::default();
        p.anti_alias = true;
        p.set_color(argb(color));
        pix.fill_path(&path, &p, FillRule::Winding, Transform::identity(), None);
    }
}

fn stroke_round(pix: &mut Pixmap, x: f32, y: f32, w: f32, h: f32, r: f32, color: u32, width: f32) {
    if let Some(path) = round_rect_path(x, y, w, h, r) {
        let mut p = Paint::default();
        p.anti_alias = true;
        p.set_color(argb(color));
        let stroke = Stroke { width, line_cap: LineCap::Butt, ..Default::default() };
        pix.stroke_path(&path, &p, &stroke, Transform::identity(), None);
    }
}

/// Bottom click buttons, touchpad area and top menu button for a screen.
pub struct Layout {
    pub left: [f32; 4],
    pub middle: [f32; 4],
    pub right: [f32; 4],
    pub pad: [f32; 4],
    pub menu_x: f32,
    pub menu_y: f32,
    pub menu_r: f32,
}

fn layout(w: f32, h: f32, cfg: &Config) -> Layout {
    let mm = w.min(h);
    let margin = mm * 0.04;
    let gap = mm * 0.025;
    let bh = mm * 0.15;
    let by = h - bh - mm * 0.055;
    let bw = (w - 2.0 * margin - 2.0 * gap) / 3.0;
    let menu_x = if cfg.rtl() ^ cfg.menu_left { w - mm * 0.09 } else { mm * 0.09 };
    let menu_y = mm * 0.115;
    let menu_r = mm * 0.05;
    Layout {
        left: [margin, by, bw, bh],
        middle: [margin + bw + gap, by, bw, bh],
        right: [margin + 2.0 * (bw + gap), by, bw, bh],
        pad: [margin, mm * 0.22, w - 2.0 * margin, by - mm * 0.22 - mm * 0.03],
        menu_x,
        menu_y,
        menu_r,
    }
}

fn inside(r: [f32; 4], x: f32, y: f32) -> bool {
    x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]
}

pub struct Mouse {
    left_down: bool,
    right_down: bool,
    mid_down: bool,
    left_ptr: i32,
    right_ptr: i32,
    mid_ptr: i32,
    /// Held on-screen button bits: 1 = left, 2 = right.
    btn_state: u8,
    sent_buttons: u8,
    ax: f32,
    ay: f32,
    wheel_acc: f32,
    click_q: Vec<u8>,
    wheel_q: Vec<i8>,
    // One-finger gesture.
    touch_ptr: i32,
    last_x: f32,
    last_y: f32,
    down_t: Instant,
    moved: f32,
    // Two-finger gesture.
    two: bool,
    two_last_y: f32,
    two_moved: f32,
    two_t: Instant,
}

impl Mouse {
    pub fn new() -> Self {
        Self {
            left_down: false,
            right_down: false,
            mid_down: false,
            left_ptr: -1,
            right_ptr: -1,
            mid_ptr: -1,
            btn_state: 0,
            sent_buttons: 0,
            ax: 0.0,
            ay: 0.0,
            wheel_acc: 0.0,
            click_q: Vec::new(),
            wheel_q: Vec::new(),
            touch_ptr: -1,
            last_x: 0.0,
            last_y: 0.0,
            down_t: Instant::now(),
            moved: 0.0,
            two: false,
            two_last_y: 0.0,
            two_moved: 0.0,
            two_t: Instant::now(),
        }
    }

    /// Drop all touches and pending movement (mode switch, menu opened).
    pub fn reset(&mut self) {
        self.left_down = false;
        self.right_down = false;
        self.mid_down = false;
        self.left_ptr = -1;
        self.right_ptr = -1;
        self.mid_ptr = -1;
        self.btn_state = 0;
        self.ax = 0.0;
        self.ay = 0.0;
        self.wheel_acc = 0.0;
        self.click_q.clear();
        self.wheel_q.clear();
        self.touch_ptr = -1;
        self.moved = 0.0;
        self.two = false;
        self.two_moved = 0.0;
    }

    pub fn draw(
        &self,
        frame: &mut Pixmap,
        cfg: &Config,
        pal: &Palette,
        text: &TextEngine,
        w: f32,
        h: f32,
        connected: bool,
        host: &str,
    ) {
        let lang = cfg.lang();
        let rtl = i18n::rtl(lang);
        let mm = w.min(h);
        let lay = layout(w, h, cfg);

        // Background gradient.
        let mut bg = Paint::default();
        if let Some(sh) = LinearGradient::new(
            Point::from_xy(0.0, 0.0),
            Point::from_xy(0.0, h),
            vec![GradientStop::new(0.0, argb(pal.bg)), GradientStop::new(1.0, argb(pal.bg2))],
            SpreadMode::Pad,
            Transform::identity(),
        ) {
            bg.shader = sh;
        }
        if let Some(r) = Rect::from_xywh(0.0, 0.0, w, h) {
            frame.fill_rect(r, &bg, Transform::identity(), None);
        }

        // Touchpad card.
        fill_round(frame, lay.pad[0], lay.pad[1], lay.pad[2], lay.pad[3], mm * 0.045, pal.surface());
        stroke_round(frame, lay.pad[0], lay.pad[1], lay.pad[2], lay.pad[3], mm * 0.045, pal.hairline(), 2.0);

        // Title and status.
        let cx = w / 2.0;
        let title = i18n::tr(lang, "MOUSE", "الماوس");
        let tsize = mm * 0.034;
        text.draw(frame, title, tsize, pal.text, cx, mm * 0.105, Align::Center, rtl, true);
        let status = if connected && !host.is_empty() {
            format!("{}: {}", i18n::tr(lang, "Connected", "متصل"), host)
        } else if connected {
            i18n::tr(lang, "Connected", "متصل").to_string()
        } else {
            i18n::tr(lang, "Ready - pair from the PC", "جاهز - اقترن من الكمبيوتر").to_string()
        };
        let ssize = mm * 0.019;
        text.draw(frame, &status, ssize, pal.quiet_text(), cx, mm * 0.135, Align::Center, rtl, false);

        // Hint lines, centered in the touchpad.
        let hint = i18n::tr(
            lang,
            "Drag to move\nTap: left click\nTwo fingers: scroll\nTwo-finger tap: right click",
            "اسحب للتحريك\nلمسة: نقر يسار\nإصبعان: تمرير\nلمسة بإصبعين: نقر يمين",
        );
        let hsize = mm * 0.023;
        let lines: Vec<&str> = hint.split('\n').collect();
        let line_h = hsize * 1.75;
        let block_h = lines.len() as f32 * line_h;
        let pad_cy = lay.pad[1] + lay.pad[3] / 2.0;
        let mut ty = pad_cy - block_h / 2.0 + hsize;
        for line in lines {
            text.draw(frame, line, hsize, pal.quiet_text(), cx, ty, Align::Center, rtl, false);
            ty += line_h;
        }

        // Bottom left / middle / right click buttons.
        for (rect, down, bit, en, ar) in [
            (lay.left, self.left_down || (self.btn_state & 1) != 0, 1u8, "LEFT CLICK", "نقر يسار"),
            (lay.middle, self.mid_down || (self.btn_state & 4) != 0, 4u8, "MIDDLE CLICK", "نقر أوسط"),
            (lay.right, self.right_down || (self.btn_state & 2) != 0, 2u8, "RIGHT CLICK", "نقر يمين"),
        ] {
            let _ = bit;
            let r = rect[3] / 2.0 - rect[3] * 0.09;
            let depth = rect[3] * 0.10;
            let face = [rect[0], rect[1], rect[2], rect[3] - depth];
            let edge_c = if down { blend(pal.accent, 0xFF000000, 0.42) } else { blend(pal.panel, 0xFF000000, 0.42) };
            let face_c = if down { blend(pal.accent, 0xFF000000, 0.12) } else { pal.surface() };
            fill_round(frame, face[0], face[1] + depth, face[2], face[3], r, edge_c);
            let mut fp = Paint::default();
            fp.anti_alias = true;
            fp.set_color(argb(face_c));
            if let Some(path) = round_rect_path(face[0], face[1] + if down { depth * 0.5 } else { 0.0 }, face[2], face[3], r) {
                frame.fill_path(&path, &fp, FillRule::Winding, Transform::identity(), None);
            }
            let lbl = i18n::tr(lang, en, ar);
            let lsize = mm * 0.022;
            let col = if down { pal.on_accent() } else { pal.text };
            let cy = face[1] + face[3] / 2.0 + if down { depth * 0.5 } else { 0.0 };
            text.draw(frame, lbl, lsize, col, rect[0] + rect[2] / 2.0, cy + lsize * 0.35, Align::Center, rtl, true);
        }

        // Menu button: accent disc with three white bars.
        let mr = lay.menu_r;
        let mcx = lay.menu_x;
        let mcy = lay.menu_y;
        let mdepth = (mr * 0.16).max(mm * 0.006);
        let mut lip = Paint::default();
        lip.anti_alias = true;
        lip.set_color(argb(blend(pal.accent, 0xFF000000, 0.40)));
        if let Some(c) = tiny_skia::PathBuilder::from_circle(mcx, mcy + mdepth, mr) {
            frame.fill_path(&c, &lip, FillRule::Winding, Transform::identity(), None);
        }
        let mut facep = Paint::default();
        facep.anti_alias = true;
        facep.set_color(argb(pal.accent));
        if let Some(c) = tiny_skia::PathBuilder::from_circle(mcx, mcy, mr * 0.92) {
            frame.fill_path(&c, &facep, FillRule::Winding, Transform::identity(), None);
        }
        let lw = mr * 0.9;
        let bar_w = (mr * 0.17).max(2.0);
        let mut lines_pb = PathBuilder::new();
        for i in -1..=1 {
            let yy = mcy + i as f32 * mr * 0.34;
            lines_pb.move_to(mcx - lw / 2.0, yy);
            lines_pb.line_to(mcx + lw / 2.0, yy);
        }
        if let Some(path) = lines_pb.finish() {
            let mut lp = Paint::default();
            lp.anti_alias = true;
            lp.set_color(Color::WHITE);
            let stroke = Stroke { width: bar_w, line_cap: LineCap::Round, ..Default::default() };
            frame.stroke_path(&path, &lp, &stroke, Transform::identity(), None);
        }
    }

    /// Reads one touch event. Returns `(redraw, open_menu)`.
    pub fn touch(&mut self, m: &MotionEvent, cfg: &Config, w: f32, h: f32) -> (bool, bool) {
        let action = m.action();
        let idx = m.pointer_index();
        let ptr = m.pointer_at_index(idx);
        let pid = ptr.pointer_id();
        let x = ptr.x();
        let y = ptr.y();
        let mm = w.min(h);
        let lay = layout(w, h, cfg);

        if matches!(action, MotionAction::Cancel) {
            self.reset();
            return (true, false);
        }

        // Pointer count and average Y of all fingers on the touchpad.
        let mut n = 0usize;
        let mut sum_y = 0.0f32;
        for p in m.pointers() {
            let id = p.pointer_id();
            if id == pid {
                continue;
            }
            let (px, py) = (p.x(), p.y());
            if inside(lay.pad, px, py) {
                n += 1;
                sum_y += py;
            }
        }

        match action {
            MotionAction::Down | MotionAction::PointerDown => {
                let dx = x - lay.menu_x;
                let dy = y - lay.menu_y;
                if dx * dx + dy * dy <= lay.menu_r * lay.menu_r * 2.2 {
                    self.reset();
                    return (true, true);
                }
                if inside(lay.left, x, y) {
                    self.left_down = true;
                    self.left_ptr = pid;
                    self.btn_state |= 1;
                    return (true, false);
                }
                if inside(lay.middle, x, y) {
                    self.mid_down = true;
                    self.mid_ptr = pid;
                    self.btn_state |= 4;
                    return (true, false);
                }
                if inside(lay.right, x, y) {
                    self.right_down = true;
                    self.right_ptr = pid;
                    self.btn_state |= 2;
                    return (true, false);
                }
                if inside(lay.pad, x, y) {
                    if n >= 1 && self.touch_ptr >= 0 {
                        // Second finger down: switch to scroll gesture.
                        self.two = true;
                        self.two_moved = 0.0;
                        self.two_t = Instant::now();
                        self.two_last_y = (sum_y + y) / (n as f32 + 1.0);
                        self.ax = 0.0;
                        self.ay = 0.0;
                    } else {
                        self.touch_ptr = pid;
                        self.last_x = x;
                        self.last_y = y;
                        self.down_t = Instant::now();
                        self.moved = 0.0;
                        self.two = false;
                    }
                    return (false, false);
                }
                (false, false)
            }
            MotionAction::Move => {
                if self.two && n >= 1 {
                    let avg = (sum_y + y) / (n as f32 + 1.0);
                    let dy = avg - self.two_last_y;
                    self.two_last_y = avg;
                    self.two_moved += dy.abs();
                    // One wheel notch per 7 % of the small screen side, scaled
                    // by the Scroll speed setting. Same physical feel on every
                    // screen size; much slower than the old fixed 0.06 factor.
                    let px_notch = (mm * 0.07).max(1.0);
                    let sp = (1.0 / px_notch) * cfg.mouse_scroll_pct as f32 / 100.0;
                    let sp = if cfg.mouse_invert_scroll { -sp } else { sp };
                    self.wheel_acc += dy * sp;
                    let mut pushed = 0;
                    while self.wheel_acc >= 1.0 && pushed < 3 {
                        self.wheel_acc -= 1.0;
                        self.wheel_q.push(1);
                        pushed += 1;
                    }
                    while self.wheel_acc <= -1.0 && pushed < 3 {
                        self.wheel_acc += 1.0;
                        self.wheel_q.push(-1);
                        pushed += 1;
                    }
                    if pushed == 3 {
                        // Drop the rest of a very fast flick; it is already
                        // far beyond what the PC needs for one event.
                        self.wheel_acc = self.wheel_acc.clamp(-1.0, 1.0);
                    }
                    return (false, false);
                }
                if pid == self.touch_ptr {
                    let dx = x - self.last_x;
                    let dy = y - self.last_y;
                    self.last_x = x;
                    self.last_y = y;
                    self.moved += (dx * dx + dy * dy).sqrt();
                    // Cursor speed relative to the physical screen size:
                    // about 1.6 px per touch px on a 1080 px screen, slower
                    // on small phones and faster on big ones.
                    let sens = mm * 0.0015 * cfg.mouse_sens_pct as f32 / 100.0;
                    self.ax += dx * sens;
                    self.ay += dy * sens;
                    return (false, false);
                }
                (false, false)
            }
            MotionAction::Up | MotionAction::PointerUp => {
                if self.left_down && pid == self.left_ptr {
                    self.left_down = false;
                    self.left_ptr = -1;
                    self.btn_state &= !1;
                    return (true, false);
                }
                if self.mid_down && pid == self.mid_ptr {
                    self.mid_down = false;
                    self.mid_ptr = -1;
                    self.btn_state &= !4;
                    return (true, false);
                }
                if self.right_down && pid == self.right_ptr {
                    self.right_down = false;
                    self.right_ptr = -1;
                    self.btn_state &= !2;
                    return (true, false);
                }
                if self.two {
                    if n == 0 {
                        let quick = self.two_t.elapsed().as_millis() < 300;
                        if quick && self.two_moved < mm * 0.04 {
                            self.click_q.push(2);
                        }
                        self.two = false;
                        self.touch_ptr = -1;
                    }
                    return (true, false);
                }
                if pid == self.touch_ptr {
                    let quick = self.down_t.elapsed().as_millis() < 260;
                    if quick && self.moved < mm * 0.035 {
                        self.click_q.push(1);
                    }
                    self.touch_ptr = -1;
                }
                (true, false)
            }
            _ => (false, false),
        }
    }

    /// Builds the reports to send now. Each entry is `(report, urgent)`.
    pub fn drain_reports(&mut self) -> Vec<([u8; 4], bool)> {
        let mut out = Vec::new();
        if self.btn_state != self.sent_buttons {
            self.sent_buttons = self.btn_state;
            out.push(([self.btn_state, 0, 0, 0], true));
        }
        for b in self.click_q.drain(..) {
            out.push(([self.btn_state | b, 0, 0, 0], true));
            out.push(([self.btn_state, 0, 0, 0], true));
        }
        for w in self.wheel_q.drain(..) {
            out.push(([self.btn_state, 0, 0, w as u8], true));
        }
        // Keep the fraction for the next report; truncation (not rounding)
        // stops a slow finger drag from emitting +-1 px jitter.
        let sx = self.ax.trunc().clamp(-127.0, 127.0) as i32;
        let sy = self.ay.trunc().clamp(-127.0, 127.0) as i32;
        if sx != 0 || sy != 0 {
            self.ax -= sx as f32;
            self.ay -= sy as f32;
            // urgent: send at once, no report-rate timer and no coalescing.
            out.push(([self.btn_state, sx as u8, sy as u8, 0], true));
        }
        out
    }

    pub fn is_down(&self) -> bool {
        self.left_down || self.right_down || self.mid_down || self.touch_ptr >= 0 || self.two
    }
}
