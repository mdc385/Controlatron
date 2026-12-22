"""Build the 3D stick parts, the app icon and the UI sounds.

Everything is drawn here, so the project needs no downloaded art.
Run:  python tools/make_ui_assets.py
"""
import math
import os
import struct
import wave

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DRAW = os.path.join(ROOT, 'res', 'drawable-nodpi')
RAW = os.path.join(ROOT, 'res', 'raw')
os.makedirs(RAW, exist_ok=True)

S = 1024  # supersampled working size


def radial(size, inner, outer, cx=0.5, cy=0.5, r=0.5):
    """Round radial gradient as an RGBA image."""
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = im.load()
    ix, iy = int(cx * size), int(cy * size)
    rad = r * size
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - ix, y - iy) / rad
            if d > 1.0:
                continue
            t = d ** 1.35
            px[x, y] = tuple(int(inner[i] + (outer[i] - inner[i]) * t) for i in range(4))
    return im


def shade(col, k):
    return (max(0, min(255, int(col[0] * k))),
            max(0, min(255, int(col[1] * k))),
            max(0, min(255, int(col[2] * k))),
            col[3] if len(col) > 3 else 255)


def stick_base(rim, well_top, well_bottom):
    """A shallow 3D well: bevel ring, inner shadow, soft outer drop."""
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # drop shadow
    sh = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse((70, 96, S - 70, S - 44), fill=(0, 0, 0, 120))
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(26)))

    outer = (58, 58, S - 58, S - 58)
    # base plate
    plate = radial(S, shade(rim, 1.35), shade(rim, 0.62), 0.42, 0.32, 0.55)
    mask = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mask).ellipse(outer, fill=255)
    im.paste(plate, (0, 0), mask)
    d.ellipse(outer, outline=shade(rim, 1.55), width=10)

    # bevel: ring between plate and well
    ring = solid_ring(S, outer, 0.86)
    im.paste(radial(S, shade(rim, 1.22), shade(rim, 0.68), 0.40, 0.30, 0.5),
             (0, 0), ring)

    # the well itself
    inner = scaled(outer, 0.845)
    well = radial(S, shade(well_top, 0.85), well_bottom, 0.5, 0.62, 0.62)
    wm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(wm).ellipse(inner, fill=255)
    im.paste(well, (0, 0), wm)
    # inner shadow at the top edge of the well
    ish = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(ish).ellipse(inner, outline=(0, 0, 0, 190), width=26)
    im.alpha_composite(ish.filter(ImageFilter.GaussianBlur(14)))
    # rim highlight
    d.arc(scaled(outer, 0.98), 200, 340, fill=(255, 255, 255, 70), width=8)
    return im


def solid_ring(size, outer, inner_scale):
    m = Image.new('L', (size, size), 0)
    md = ImageDraw.Draw(m)
    md.ellipse(outer, fill=255)
    md.ellipse(scaled(outer, inner_scale), fill=0)
    return m


def scaled(box, k):
    cx = (box[0] + box[2]) / 2.0
    cy = (box[1] + box[3]) / 2.0
    hw = (box[2] - box[0]) / 2.0 * k
    hh = (box[3] - box[1]) / 2.0 * k
    return (cx - hw, cy - hh, cx + hw, cy + hh)


def stick_knob(top, bottom, rim, grip=False):
    """Convex cap: one smooth dome, no inner circles.

    v8.0: the three concentric grip rings read as a second, smaller circle in
    the middle of the stick on a phone screen. They are removed; a real cap is
    a smooth dome with a rim, one soft highlight and a lower shade.
    """
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    sh = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse((96, 126, S - 96, S - 54), fill=(0, 0, 0, 130))
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(24)))
    box = (86, 92, S - 86, S - 86)
    body = radial(S, top, bottom, 0.40, 0.32, 0.60)
    m = Image.new('L', (S, S), 0)
    ImageDraw.Draw(m).ellipse(box, fill=255)
    im.paste(body, (0, 0), m)
    d = ImageDraw.Draw(im)
    d.ellipse(box, outline=rim, width=10)
    # top specular
    spec = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(spec).ellipse((box[0] + 96, box[1] + 58,
                                  box[0] + 96 + 300, box[1] + 58 + 210),
                                 fill=(255, 255, 255, 105))
    im.alpha_composite(spec.filter(ImageFilter.GaussianBlur(30)))
    # A very soft inner sheen, not a ring: keeps the cap looking moulded.
    sheen = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(sheen).ellipse(scaled(box, 0.52), fill=(255, 255, 255, 16))
    im.alpha_composite(sheen.filter(ImageFilter.GaussianBlur(26)))
    # bottom shade
    bs = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(bs).arc(box, 20, 160, fill=(0, 0, 0, 90), width=18)
    im.alpha_composite(bs.filter(ImageFilter.GaussianBlur(8)))
    return im


STYLES = {
    # name       rim          well top     well bottom   knob top     knob bottom   knob rim
    'stick_nin': ((52, 56, 66), (24, 27, 33), (10, 12, 15), (74, 80, 92), (26, 29, 35), (150, 158, 172)),
    'stick_xb': ((44, 50, 46), (22, 27, 24), (9, 12, 10), (70, 82, 72), (22, 28, 24), (120, 160, 128)),
    'stick_ps': ((196, 201, 211), (128, 134, 146), (46, 50, 60), (247, 249, 253), (176, 183, 196), (255, 255, 255)),
}

for name, (rim, wt, wb, kt, kb, kr) in STYLES.items():
    base = stick_base(rim + (255,), wt + (255,), wb + (255,))
    base = base.resize((512, 512), Image.LANCZOS)
    base.save(os.path.join(DRAW, name + '_base.png'))
    knob = stick_knob(kt + (255,), kb + (255,), kr + (255,))
    knob = knob.resize((512, 512), Image.LANCZOS)
    knob.save(os.path.join(DRAW, name + '_knob.png'))
    print('stick', name)


# The launcher icon is the supplied assets/app_icon.png; tools/make-icons.py
# builds the Android adaptive icon and the Windows .ico from it.


# ---------------- sounds ----------------
def write_wav(name, samples, rate=44100):
    path = os.path.join(RAW, name)
    with wave.open(path, 'wb') as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(rate)
        f.writeframes(b''.join(struct.pack('<h', int(max(-1, min(1, s)) * 32767))
                               for s in samples))
    print('sound', name, round(len(samples) / rate, 2), 's')


def soft_lowpass(samples, k=0.55):
    """One-pole low pass: turns a raw sine into a warm, rounded UI sound."""
    out = []
    prev = 0.0
    for s in samples:
        prev = prev + (s - prev) * k
        out.append(prev)
    return out


def tone(freq, dur, rate=44100, vol=0.5, attack=0.004, decay=6.0):
    n = int(dur * rate)
    out = []
    for i in range(n):
        t = i / rate
        env = min(1.0, t / attack) * math.exp(-decay * t)
        # a touch of second harmonic gives the note body without a harsh beep
        out.append((math.sin(2 * math.pi * freq * t) * 0.88
                    + math.sin(4 * math.pi * freq * t) * 0.12) * env * vol)
    return out


def mix(a, b, gain=1.0):
    n = max(len(a), len(b))
    out = [0.0] * n
    for i in range(n):
        s = (a[i] if i < len(a) else 0.0) + (b[i] if i < len(b) else 0.0) * gain
        out[i] = max(-1.0, min(1.0, s))
    return out


def fade_tail(samples, n=1400):
    n = min(n, len(samples))
    for i in range(1, n + 1):
        samples[-i] *= i / float(n)
    return samples


# Menu tap: a soft wooden tick with weight under it. Quiet, short and rounded,
# so it never becomes annoying while navigating a long settings list.
body = tone(1320, 0.048, vol=0.26, decay=70.0)
wood = tone(190, 0.060, vol=0.18, decay=44.0)
click = soft_lowpass(mix(body, wood, 1.0), 0.72)
click = fade_tail(click, 420)
write_wav('menu_click.wav', click)

# Connected: a warm three-note marimba rise (C5 - E5 - G5).
def marimba(freq, dur=0.52, vol=0.20):
    return tone(freq, dur, vol=vol, decay=7.2, attack=0.006)

c = marimba(523.25)
e = [0.0] * int(0.075 * 44100) + marimba(659.25, 0.48, 0.18)
g = [0.0] * int(0.150 * 44100) + marimba(783.99, 0.62, 0.16)
conn = soft_lowpass(mix(mix(c, e, 1.0), g, 1.0), 0.82)
conn = fade_tail(conn, 2600)
write_wav('connected.wav', conn)

# Disconnected: the same instrument falling (G4 - E4), lower and shorter.
def marimba_low(freq, dur=0.46, vol=0.17):
    return tone(freq, dur, vol=vol, decay=8.0, attack=0.006)

g4 = marimba_low(392.00)
e4 = [0.0] * int(0.085 * 44100) + marimba_low(329.63, 0.52, 0.15)
disc = soft_lowpass(mix(g4, e4, 1.0), 0.80)
disc = fade_tail(disc, 2200)
write_wav('disconnected.wav', disc)
print('done')
