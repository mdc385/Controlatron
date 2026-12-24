//! Embedded artwork and bitmap drawing helpers.

use tiny_skia::{FilterQuality, Paint, Pixmap, Transform};

macro_rules! png {
    ($name:literal) => {
        include_bytes!(concat!("../../../res/drawable-nodpi/", $name, ".png"))
    };
}

pub const ART: [(&str, &[u8]); 48] = [
    // D-pad (same in every button style).
    ("ic_dup", png!("ic_dup")),
    ("ic_dright", png!("ic_dright")),
    ("ic_ddown", png!("ic_ddown")),
    ("ic_dleft", png!("ic_dleft")),
    // Style 0: Nintendo.
    ("ic_x", png!("ic_x")),
    ("ic_y", png!("ic_y")),
    ("ic_a", png!("ic_a")),
    ("ic_b", png!("ic_b")),
    ("ic_l", png!("ic_l")),
    ("ic_r", png!("ic_r")),
    ("ic_zl", png!("ic_zl")),
    ("ic_zr", png!("ic_zr")),
    ("ic_minus", png!("ic_minus")),
    ("ic_plus", png!("ic_plus")),
    ("ic_home", png!("ic_home")),
    ("ic_capture", png!("ic_capture")),
    ("stick_nin_base", png!("stick_nin_base")),
    ("stick_nin_knob", png!("stick_nin_knob")),
    // Style 1: Xbox.
    ("xb_x", png!("xb_x")),
    ("xb_y", png!("xb_y")),
    ("xb_a", png!("xb_a")),
    ("xb_b", png!("xb_b")),
    ("xb_l", png!("xb_l")),
    ("xb_r", png!("xb_r")),
    ("xb_zl", png!("xb_zl")),
    ("xb_zr", png!("xb_zr")),
    ("xb_minus", png!("xb_minus")),
    ("xb_plus", png!("xb_plus")),
    ("xb_home", png!("xb_home")),
    ("xb_capture", png!("xb_capture")),
    ("stick_xb_base", png!("stick_xb_base")),
    ("stick_xb_knob", png!("stick_xb_knob")),
    // Style 2: PlayStation.
    ("ps_x", png!("ps_x")),
    ("ps_y", png!("ps_y")),
    ("ps_a", png!("ps_a")),
    ("ps_b", png!("ps_b")),
    ("ps_l", png!("ps_l")),
    ("ps_r", png!("ps_r")),
    ("ps_zl", png!("ps_zl")),
    ("ps_zr", png!("ps_zr")),
    ("ps_minus", png!("ps_minus")),
    ("ps_plus", png!("ps_plus")),
    ("ps_home", png!("ps_home")),
    ("ps_capture", png!("ps_capture")),
    ("stick_ps_base", png!("stick_ps_base")),
    ("stick_ps_knob", png!("stick_ps_knob")),
    // L3 / R3 (same in every style).
    ("ic_l3", png!("ic_l3")),
    ("ic_r3", png!("ic_r3")),
];

const NO_ART: usize = usize::MAX;

pub struct Assets {
    art: Vec<(&'static str, Pixmap)>,
    pub face: [[usize; 4]; 3],
    pub sys: [[usize; 8]; 3],
    pub st_base: [usize; 3],
    pub st_knob: [usize; 3],
    pub dpad: [usize; 4],
    pub l3: usize,
    pub r3: usize,
}

impl Assets {
    pub fn new() -> Self {
        let mut art: Vec<(&'static str, Pixmap)> = Vec::with_capacity(ART.len());
        for (name, bytes) in ART {
            match Pixmap::decode_png(bytes) {
                Ok(p) => art.push((name, p)),
                Err(e) => log::warn!("art {name}: {e}"),
            }
        }
        let idx = |name: &str| art.iter().position(|(n, _)| *n == name).unwrap_or(NO_ART);
        let face = [
            [idx("ic_x"), idx("ic_y"), idx("ic_a"), idx("ic_b")],
            [idx("xb_x"), idx("xb_y"), idx("xb_a"), idx("xb_b")],
            [idx("ps_x"), idx("ps_y"), idx("ps_a"), idx("ps_b")],
        ];
        let sys = [
            [
                idx("ic_l"), idx("ic_r"), idx("ic_zl"), idx("ic_zr"),
                idx("ic_minus"), idx("ic_plus"), idx("ic_home"), idx("ic_capture"),
            ],
            [
                idx("xb_l"), idx("xb_r"), idx("xb_zl"), idx("xb_zr"),
                idx("xb_minus"), idx("xb_plus"), idx("xb_home"), idx("xb_capture"),
            ],
            [
                idx("ps_l"), idx("ps_r"), idx("ps_zl"), idx("ps_zr"),
                idx("ps_minus"), idx("ps_plus"), idx("ps_home"), idx("ps_capture"),
            ],
        ];
        let st_base = [idx("stick_nin_base"), idx("stick_xb_base"), idx("stick_ps_base")];
        let st_knob = [idx("stick_nin_knob"), idx("stick_xb_knob"), idx("stick_ps_knob")];
        let dpad = [idx("ic_dup"), idx("ic_dright"), idx("ic_ddown"), idx("ic_dleft")];
        let l3 = idx("ic_l3");
        let r3 = idx("ic_r3");
        Self { art, face, sys, st_base, st_knob, dpad, l3, r3 }
    }

    pub fn get(&self, i: usize) -> Option<&Pixmap> {
        self.art.get(i).map(|(_, p)| p)
    }
}

pub fn fill_circle(pix: &mut Pixmap, cx: f32, cy: f32, r: f32, paint: &Paint) {
    if r <= 0.0 {
        return;
    }
    if let Some(path) = tiny_skia::PathBuilder::from_circle(cx, cy, r) {
        pix.fill_path(&path, paint, tiny_skia::FillRule::Winding, Transform::identity(), None);
    }
}

pub fn stroke_circle(
    pix: &mut Pixmap,
    cx: f32,
    cy: f32,
    r: f32,
    paint: &Paint,
    width: f32,
) {
    if let Some(path) = tiny_skia::PathBuilder::from_circle(cx, cy, r) {
        let stroke = tiny_skia::Stroke {
            width,
            line_cap: tiny_skia::LineCap::Butt,
            line_join: tiny_skia::LineJoin::Miter,
            ..Default::default()
        };
        pix.stroke_path(&path, paint, &stroke, Transform::identity(), None);
    }
}

/// Draws a decoded bitmap into the square (cx, cy, size) with an area
/// (box) filter. Every destination pixel averages all source pixels under
/// it, so a 512 px art bitmap drawn at 40 px stays sharp instead of
/// dropping pixels (which made the old icons look jagged and blocky).
pub fn draw_bitmap(
    pix: &mut Pixmap,
    art: &Pixmap,
    cx: f32,
    cy: f32,
    size: f32,
    _quality: FilterQuality,
    opacity: f32,
) {
    let aw = art.width() as usize;
    let ah = art.height() as usize;
    if aw == 0 || ah == 0 || size <= 0.0 || opacity <= 0.0 {
        return;
    }
    let pw = pix.width() as i32;
    let ph = pix.height() as i32;
    if pw <= 0 || ph <= 0 {
        return;
    }
    let x0 = cx - size / 2.0;
    let y0 = cy - size / 2.0;
    let x1 = x0 + size;
    let y1 = y0 + size;
    let dx0 = x0.floor().max(0.0) as i32;
    let dx1 = x1.ceil().min(pw as f32) as i32;
    let dy0 = y0.floor().max(0.0) as i32;
    let dy1 = y1.ceil().min(ph as f32) as i32;
    if dx0 >= dx1 || dy0 >= dy1 {
        return;
    }
    let src = art.data();
    let dst = pix.data_mut();
    let pw_us = pw as usize;
    let op = opacity.clamp(0.0, 1.0);
    for py in dy0..dy1 {
        let pyf = py as f32;
        let cy0 = pyf.max(y0);
        let cy1 = (pyf + 1.0).min(y1);
        let cov_y = cy1 - cy0;
        if cov_y <= 0.0 {
            continue;
        }
        let sy0 = (cy0 - y0) / size * ah as f32;
        let sy1 = (cy1 - y0) / size * ah as f32;
        let fy0 = sy0.floor().max(0.0) as usize;
        let fy1 = (sy1.ceil() as usize).min(ah);
        for px in dx0..dx1 {
            let pxf = px as f32;
            let cx0 = pxf.max(x0);
            let cx1 = (pxf + 1.0).min(x1);
            let cov_x = cx1 - cx0;
            if cov_x <= 0.0 {
                continue;
            }
            let sx0 = (cx0 - x0) / size * aw as f32;
            let sx1 = (cx1 - x0) / size * aw as f32;
            let fx0 = sx0.floor().max(0.0) as usize;
            let fx1 = (sx1.ceil() as usize).min(aw);
            let mut acc = [0.0f32; 4];
            let mut wsum = 0.0f32;
            for sy in fy0..fy1 {
                let sf = sy as f32;
                let wy = (sf + 1.0).min(sy1) - sf.max(sy0);
                if wy <= 0.0 {
                    continue;
                }
                for sx in fx0..fx1 {
                    let sf2 = sx as f32;
                    let wx = (sf2 + 1.0).min(sx1) - sf2.max(sx0);
                    let w = wx * wy;
                    if w <= 0.0 {
                        continue;
                    }
                    let si = (sy * aw + sx) * 4;
                    acc[0] += src[si] as f32 * w;
                    acc[1] += src[si + 1] as f32 * w;
                    acc[2] += src[si + 2] as f32 * w;
                    acc[3] += src[si + 3] as f32 * w;
                    wsum += w;
                }
            }
            if wsum <= 0.0 {
                continue;
            }
            let cov = cov_x * cov_y * op;
            let inv_w = cov / wsum;
            let a = acc[3] * inv_w;
            if a <= 0.0 {
                continue;
            }
            let di = (py as usize * pw_us + px as usize) * 4;
            let keep = 1.0 - a / 255.0;
            dst[di] = (acc[0] * inv_w + dst[di] as f32 * keep).min(255.0) as u8;
            dst[di + 1] = (acc[1] * inv_w + dst[di + 1] as f32 * keep).min(255.0) as u8;
            dst[di + 2] = (acc[2] * inv_w + dst[di + 2] as f32 * keep).min(255.0) as u8;
            dst[di + 3] = (a + dst[di + 3] as f32 * keep).min(255.0) as u8;
        }
    }
}
