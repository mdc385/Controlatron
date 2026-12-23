//! Pad touch input: same rules as Java PadView.onTouchEvent.

use android_activity::input::{MotionAction, MotionEvent};

use crate::config::Config;
use crate::geom::*;

pub struct Input {
    pointer_control: [i32; N_PTR],
    pub pressed: [bool; N_CTL],
    pub lx: f32,
    pub ly: f32,
    pub rx: f32,
    pub ry: f32,
    pub st_owner: [i32; 2],
    pub st_base_x: [f32; 2],
    pub st_base_y: [f32; 2],
    pub st_knob_x: [f32; 2],
    pub st_knob_y: [f32; 2],
    /// Where the finger touched each button, relative to its centre
    /// (-1..1 on each axis). Used by the directional 3D press.
    pub press_off: [[f32; 2]; N_CTL],
}

fn stick_id(s: usize) -> i32 {
    if s == 0 { C_LSTICK } else { C_RSTICK }
}

impl Input {
    pub fn new() -> Self {
        Self {
            pointer_control: [-1; N_PTR],
            pressed: [false; N_CTL],
            lx: 0.0,
            ly: 0.0,
            rx: 0.0,
            ry: 0.0,
            st_owner: [-1; 2],
            st_base_x: [0.0; 2],
            st_base_y: [0.0; 2],
            st_knob_x: [0.0; 2],
            st_knob_y: [0.0; 2],
            press_off: [[0.0; 2]; N_CTL],
        }
    }

    fn clear_pointers(&mut self, g: &Geometry) {
        self.pointer_control = [-1; N_PTR];
        for s in 0..2 {
            let i = stick_id(s) as usize;
            self.st_owner[s] = -1;
            self.st_base_x[s] = g.pc[i][0];
            self.st_base_y[s] = g.pc[i][1];
            self.st_knob_x[s] = g.pc[i][0];
            self.st_knob_y[s] = g.pc[i][1];
        }
    }

    pub fn release_all(&mut self, g: &Geometry) {
        self.clear_pointers(g);
        self.pressed = [false; N_CTL];
        self.press_off = [[0.0; 2]; N_CTL];
        self.lx = 0.0;
        self.ly = 0.0;
        self.rx = 0.0;
        self.ry = 0.0;
    }

    fn release_stick(&mut self, g: &Geometry, ctl: i32) {
        let s = if ctl == C_LSTICK { 0 } else { 1 };
        let i = ctl as usize;
        self.st_owner[s] = -1;
        self.st_base_x[s] = g.pc[i][0];
        self.st_base_y[s] = g.pc[i][1];
        self.st_knob_x[s] = g.pc[i][0];
        self.st_knob_y[s] = g.pc[i][1];
    }

    fn release_control(&mut self, g: &Geometry, ctl: i32) {
        if ctl == C_LSTICK || ctl == C_RSTICK {
            self.release_stick(g, ctl);
            if ctl == C_LSTICK {
                self.lx = 0.0;
                self.ly = 0.0;
            } else {
                self.rx = 0.0;
                self.ry = 0.0;
            }
        } else if ctl > 0 && (ctl as usize) < N_CTL {
            self.pressed[ctl as usize] = false;
            self.press_off[ctl as usize] = [0.0, 0.0];
        }
    }

    fn set_stick_base(&mut self, g: &Geometry, cfg: &Config, s: usize, x: f32, y: f32) {
        let p = g.pc[stick_id(s) as usize];
        let lim = p[2] * if cfg.floating_stick { 1.90 } else { 0.42 };
        let bx = (p[0] - lim).max((p[0] + lim).min(x));
        let by = (p[1] - lim).max((p[1] + lim).min(y));
        self.st_base_x[s] = bx;
        self.st_base_y[s] = by;
        self.st_knob_x[s] = bx;
        self.st_knob_y[s] = by;
    }

    fn stick(&mut self, g: &Geometry, cfg: &Config, ctl: i32, x: f32, y: f32) {
        let s = if ctl == C_LSTICK { 0 } else { 1 };
        let p = g.pc[ctl as usize];
        let range = cfg.stick_range_pct as f32 / 100.0;
        let max = 1.0f32.max(p[2] * if cfg.floating_stick { 1.0 } else { 1.35 } * range);
        let mut dx = (x - self.st_base_x[s]) / max;
        let mut dy = (y - self.st_base_y[s]) / max;
        let len = (dx * dx + dy * dy).sqrt();
        if len > 1.0 {
            dx /= len;
            dy /= len;
        }
        if cfg.floating_stick {
            let knob_max = 1.0f32.max(
                p[2] * if cfg.stick_free { 0.58 + cfg.stick_free_pct as f32 * 0.010 } else { 0.58 },
            );
            let kx0 = (if cfg.invert_x { -dx } else { dx }) * max;
            let ky0 = (if cfg.invert_y { -dy } else { dy }) * max;
            let kl = (kx0 * kx0 + ky0 * ky0).sqrt();
            let (kx, ky) = if kl > knob_max {
                (kx0 / kl * knob_max, ky0 / kl * knob_max)
            } else {
                (kx0, ky0)
            };
            self.st_knob_x[s] = self.st_base_x[s] + kx;
            self.st_knob_y[s] = self.st_base_y[s] + ky;
        }
        let mut sx = dx;
        let mut sy = dy;
        if sx.abs() < 0.012 {
            sx = 0.0;
        }
        if sy.abs() < 0.012 {
            sy = 0.0;
        }
        if s == 0 {
            self.lx = sx;
            self.ly = sy;
        } else {
            self.rx = sx;
            self.ry = sy;
        }
    }
}

fn hit_non_stick(g: &Geometry, x: f32, y: f32) -> i32 {
    for id in C_L3..=C_CAPTURE {
        let p = g.pc[id as usize];
        let dx = x - p[0];
        let dy = y - p[1];
        if dx * dx + dy * dy <= p[2] * p[2] {
            return id;
        }
    }
    -1
}

fn stick_at(g: &Geometry, x: f32, y: f32) -> i32 {
    for s in 0..2 {
        let p = g.pc[stick_id(s) as usize];
        let rr = p[2] * 2.0;
        let dx = x - p[0];
        let dy = y - p[1];
        if dx * dx + dy * dy <= rr * rr {
            return s as i32;
        }
    }
    -1
}

fn reconcile(input: &mut Input, g: &Geometry, present: u32) {
    for p in 0..N_PTR {
        let ctl = input.pointer_control[p];
        if ctl >= 0 && (present & (1u32 << p)) == 0 {
            input.pointer_control[p] = -1;
            input.release_control(g, ctl);
        }
    }
}

/// Reads one motion event into the pad state.
/// Returns `(redraw, menu_tapped)`.
pub fn handle_motion(
    input: &mut Input,
    g: &Geometry,
    cfg: &Config,
    m: &MotionEvent,
) -> (bool, bool) {
    let action = m.action();
    let idx = m.pointer_index();
    let ptr = m.pointer_at_index(idx);
    let pid = ptr.pointer_id();
    if pid < 0 || pid >= N_PTR as i32 {
        return (false, false);
    }
    let pid_u = pid as usize;
    let x = ptr.x();
    let y = ptr.y();

    if matches!(action, MotionAction::Cancel) {
        input.release_all(g);
        return (true, false);
    }

    let mut present: u32 = 0;
    for p in m.pointers() {
        let id = p.pointer_id();
        if id >= 0 && id < N_PTR as i32 {
            present |= 1u32 << id;
        }
    }
    reconcile(input, g, present);

    match action {
        MotionAction::Down | MotionAction::PointerDown => {
            let dx = x - g.menu_x;
            let dy = y - g.menu_y;
            if dx * dx + dy * dy <= g.menu_r * g.menu_r * 2.2 {
                input.release_all(g);
                return (true, true);
            }
            let bctl = hit_non_stick(g, x, y);
            let sidx = if bctl < 0 { stick_at(g, x, y) } else { -1 };
            let new_control = if sidx >= 0 { stick_id(sidx as usize) } else { bctl };
            let old = input.pointer_control[pid_u];
            if old >= 0 && old == new_control && new_control > 0 {
                return (false, false);
            }
            if old >= 0 {
                input.release_control(g, old);
            }
            if sidx >= 0 {
                let sc = stick_id(sidx as usize);
                for i in 0..N_PTR {
                    if i != pid_u && input.pointer_control[i] == sc {
                        return (true, false);
                    }
                }
                input.pointer_control[pid_u] = sc;
                input.st_owner[sidx as usize] = pid;
                input.set_stick_base(g, cfg, sidx as usize, x, y);
                if sidx == 0 {
                    input.lx = 0.0;
                    input.ly = 0.0;
                } else {
                    input.rx = 0.0;
                    input.ry = 0.0;
                }
                return (true, false);
            }
            let control = bctl;
            if control > 0 {
                for i in 0..N_PTR {
                    if i != pid_u && input.pointer_control[i] == control {
                        return (true, false);
                    }
                }
            }
            input.pointer_control[pid_u] = control;
            if control > 0 && (control as usize) < N_CTL {
                input.pressed[control as usize] = true;
                let p = g.pc[control as usize];
                let r = p[2].max(1.0);
                let mut ox = (x - p[0]) / r;
                let mut oy = (y - p[1]) / r;
                let l = (ox * ox + oy * oy).sqrt();
                if l > 1.0 {
                    ox /= l;
                    oy /= l;
                }
                input.press_off[control as usize] = [ox, oy];
            }
            (true, false)
        }
        MotionAction::Move => {
            let mut changed = false;
            for p in m.pointers() {
                let id = p.pointer_id();
                if id < 0 || id >= N_PTR as i32 {
                    continue;
                }
                let ctl = input.pointer_control[id as usize];
                if ctl == C_LSTICK || ctl == C_RSTICK {
                    input.stick(g, cfg, ctl, p.x(), p.y());
                    changed = true;
                }
            }
            (changed, false)
        }
        MotionAction::Up | MotionAction::PointerUp => {
            let ctl = input.pointer_control[pid_u];
            input.pointer_control[pid_u] = -1;
            if ctl == C_LSTICK || ctl == C_RSTICK {
                input.release_stick(g, ctl);
                if ctl == C_LSTICK {
                    input.lx = 0.0;
                    input.ly = 0.0;
                } else {
                    input.rx = 0.0;
                    input.ry = 0.0;
                }
            } else if ctl > 0 && (ctl as usize) < N_CTL {
                input.pressed[ctl as usize] = false;
                input.press_off[ctl as usize] = [0.0, 0.0];
            }
            (true, false)
        }
        _ => (false, false),
    }
}
