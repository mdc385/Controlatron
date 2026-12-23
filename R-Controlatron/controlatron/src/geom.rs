//! Pad geometry: exact copy of Java PadView.recompute().

use crate::config::Config;

pub const C_LSTICK: i32 = 1;
pub const C_RSTICK: i32 = 2;
pub const C_L3: i32 = 3;
pub const C_R3: i32 = 4;
pub const C_UP: i32 = 5;
pub const C_RIGHT: i32 = 6;
pub const C_DOWN: i32 = 7;
pub const C_LEFT: i32 = 8;
pub const C_A: i32 = 9;
pub const C_B: i32 = 10;
pub const C_X: i32 = 11;
pub const C_Y: i32 = 12;
pub const C_L: i32 = 13;
pub const C_R: i32 = 14;
pub const C_ZL: i32 = 15;
pub const C_ZR: i32 = 16;
pub const C_PLUS: i32 = 17;
pub const C_MINUS: i32 = 18;
pub const C_HOME: i32 = 19;
pub const C_CAPTURE: i32 = 20;
pub const N_CTL: usize = 21;
pub const N_PTR: usize = 32;

pub struct Geometry {
    pub w: f32,
    pub h: f32,
    pub mm: f32,
    pub pc: [[f32; 3]; N_CTL],
    pub menu_x: f32,
    pub menu_y: f32,
    pub menu_r: f32,
}

fn set(pc: &mut [[f32; 3]; N_CTL], id: i32, x: f32, y: f32, r: f32) {
    pc[id as usize] = [x, y, r];
}

impl Geometry {
    pub fn new(w: f32, h: f32, cfg: &Config) -> Self {
        let mm = w.min(h) * (cfg.ui_scale_pct as f32 / 100.0);
        let r = mm * 0.105 * (cfg.stick_scale_pct as f32 / 100.0);
        let face_r = mm * 0.041 * (cfg.button_pct as f32 / 100.0);
        let shoulder_r = mm * 0.052 * (cfg.button_pct as f32 / 100.0);
        let small_r = mm * 0.030 * (cfg.button_pct as f32 / 100.0);
        let face_off = mm * 0.095;

        let mut pc = [[0.0f32; 3]; N_CTL];
        set(&mut pc, C_LSTICK, w * 0.28, h * 0.64, r);
        set(&mut pc, C_RSTICK, w * 0.72, h * 0.64, r);
        let ls = pc[C_LSTICK as usize];
        let rs = pc[C_RSTICK as usize];
        set(&mut pc, C_L3, ls[0], (h * 0.93).min(ls[1] + r + mm * 0.045), mm * 0.026);
        set(&mut pc, C_R3, rs[0], (h * 0.93).min(rs[1] + r + mm * 0.045), mm * 0.026);

        let safe_x = mm * 0.06;
        let dpad_cx = (w * 0.10).max(safe_x + face_off + face_r);
        let face_cx = (w * 0.90).min(w - safe_x - face_off - face_r);
        set(&mut pc, C_UP, dpad_cx, h * 0.42, face_r);
        set(&mut pc, C_RIGHT, dpad_cx + face_off, h * 0.52, face_r);
        set(&mut pc, C_DOWN, dpad_cx, h * 0.62, face_r);
        set(&mut pc, C_LEFT, dpad_cx - face_off, h * 0.52, face_r);
        set(&mut pc, C_X, face_cx, h * 0.42, face_r);
        set(&mut pc, C_A, face_cx + face_off, h * 0.52, face_r);
        set(&mut pc, C_B, face_cx, h * 0.62, face_r);
        set(&mut pc, C_Y, face_cx - face_off, h * 0.52, face_r);
        set(&mut pc, C_L, w * 0.07, h * 0.16, shoulder_r);
        set(&mut pc, C_R, w * 0.93, h * 0.16, shoulder_r);
        set(&mut pc, C_ZL, w * 0.07, h * 0.27, shoulder_r * 0.82);
        set(&mut pc, C_ZR, w * 0.93, h * 0.27, shoulder_r * 0.82);
        set(&mut pc, C_PLUS, w * 0.56, h * 0.28, small_r);
        set(&mut pc, C_MINUS, w * 0.44, h * 0.28, small_r);
        set(&mut pc, C_HOME, w * 0.47, h * 0.16, small_r);
        set(&mut pc, C_CAPTURE, w * 0.53, h * 0.16, small_r);

        for i in 1..N_CTL {
            pc[i][0] = pc[i][0].max(mm * 0.04).min(w - mm * 0.04);
            pc[i][1] = pc[i][1].max(h * 0.14).min(h * 0.88);
        }

        // Per-button layout edits: move and resize single controls.
        for id in 1..N_CTL {
            let l = cfg.layout[id as usize - 1];
            if l != [0, 0, 100] {
                pc[id as usize][0] += mm * l[0] as f32 / 1000.0;
                pc[id as usize][1] += mm * l[1] as f32 / 1000.0;
                pc[id as usize][2] *= l[2] as f32 / 100.0;
            }
        }
        for i in 1..N_CTL {
            pc[i][0] = pc[i][0].max(mm * 0.04).min(w - mm * 0.04);
            pc[i][1] = pc[i][1].max(h * 0.14).min(h * 0.88);
        }

        let menu_on_right = cfg.rtl() ^ cfg.menu_left;
        let menu_x = if menu_on_right { w - mm * 0.075 } else { mm * 0.075 };
        let menu_y = h - mm * 0.105;
        let menu_r = mm * 0.045 * (cfg.menu_scale_pct as f32 / 100.0);
        Self { w, h, mm, pc, menu_x, menu_y, menu_r }
    }
}
