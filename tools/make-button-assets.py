import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 4                 # supersample
N = 256               # final size
C = N * S

WHITE = (247, 249, 252, 255)
INK   = (23, 27, 38, 255)
RIM   = (0, 0, 0, 40)

XG = (22, 163, 74, 255)     # xbox A green
XR = (225, 29, 46, 255)     # xbox B red
XB = (22, 104, 220, 255)    # xbox X blue
XY = (242, 177, 0, 255)     # xbox Y yellow
XBOX_GREEN = (16, 124, 16, 255)

PSGREEN = (34, 197, 94, 255)
PSRED   = (239, 68, 68, 255)
PSBLUE  = (59, 130, 246, 255)
PSPINK  = (244, 114, 182, 255)

FONT_DIR = r"C:\Windows\Fonts"

def font(size, bold=True, black=False):
    cands = []
    if black:
        cands = ["ariblk.ttf", "seguibl.ttf", "arialbd.ttf"]
    elif bold:
        cands = ["seguibl.ttf", "arialbd.ttf", "calibrib.ttf"]
    else:
        cands = ["segoeui.ttf", "arial.ttf"]
    for f in cands:
        p = os.path.join(FONT_DIR, f)
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def canvas():
    im = Image.new("RGBA", (C, C), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)

def out(im, path):
    im.resize((N, N), Image.LANCZOS).save(path, optimize=True)

def centered(d, xy, text, fnt, fill):
    x, y = xy
    b = d.textbbox((0, 0), text, font=fnt)
    d.text((x - (b[2] - b[0]) / 2 - b[0], y - (b[3] - b[1]) / 2 - b[1]), text, font=fnt, fill=fill)

def disc(d, r, fill, cy=None, cx=None):
    cx = C / 2 if cx is None else cx
    cy = C / 2 if cy is None else cy
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=fill)

def pill(d, box, rad, fill):
    d.rounded_rectangle(box, radius=rad, fill=fill)

def roundrect(d, box, rad, outline, width):
    d.rounded_rectangle(box, radius=rad, outline=outline, width=width)

def tri(d, cx, cy, size, direction, fill):
    h = size * 0.87
    if direction == "up":
        pts = [(cx, cy - h / 2), (cx + size / 2, cy + h / 2), (cx - size / 2, cy + h / 2)]
    elif direction == "down":
        pts = [(cx, cy + h / 2), (cx - size / 2, cy - h / 2), (cx + size / 2, cy - h / 2)]
    elif direction == "left":
        pts = [(cx - h / 2, cy), (cx + h / 2, cy - size / 2), (cx + h / 2, cy + size / 2)]
    else:
        pts = [(cx + h / 2, cy), (cx - h / 2, cy - size / 2), (cx - h / 2, cy + size / 2)]
    d.polygon(pts, fill=fill)

# ---------- shared white Nintendo-style shapes ----------
def nintendo_disc(text, fname, size=520, fnt=None):
    im, d = canvas()
    disc(d, 470, WHITE)
    d.ellipse((470, 470, 554, 554))  # no-op keep
    centered(d, (C / 2, C / 2), text, fnt or font(size, black=True), INK)
    return im

def nintendo_pill(text, fsize=300):
    im, d = canvas()
    pill(d, (26, 176, C - 26, C - 176), 176, WHITE)
    centered(d, (C / 2, C / 2), text, font(fsize, black=True), INK)
    return im

def dpad(direction):
    im, d = canvas()
    disc(d, 470, WHITE)
    tri(d, C / 2, C / 2, 470, direction, INK)
    return im

def plus_minus(kind):
    im, d = canvas()
    disc(d, 470, WHITE)
    w = 300; t = 74
    d.rounded_rectangle((C/2 - w/2, C/2 - t/2, C/2 + w/2, C/2 + t/2), radius=t/2, fill=INK)
    if kind == "plus":
        d.rounded_rectangle((C/2 - t/2, C/2 - w/2, C/2 + t/2, C/2 + w/2), radius=t/2, fill=INK)
    return im

def home_nintendo():
    im, d = canvas()
    disc(d, 470, WHITE)
    w = 258
    roof = [(C/2, C/2 - w*0.62), (C/2 + w, C/2 - w*0.02), (C/2 - w, C/2 - w*0.02)]
    d.polygon(roof, fill=INK)
    d.rounded_rectangle((C/2 - w*0.66, C/2 - w*0.02, C/2 + w*0.66, C/2 + w*0.66), radius=26, fill=INK)
    d.rounded_rectangle((C/2 - w*0.18, C/2 + w*0.14, C/2 + w*0.18, C/2 + w*0.66), radius=14, fill=WHITE)
    return im

def capture_switch():
    im, d = canvas()
    d.rounded_rectangle((26, 26, C-26, C-26), radius=150, fill=WHITE)
    roundrect(d, (C/2-140, C/2-140, C/2+140, C/2+140), 280, INK, 78)
    return im

def stick_button(letter):
    im, d = canvas()
    d.rounded_rectangle((C/2-86, C/2+150, C/2+86, C/2+372), radius=86, fill=WHITE)
    disc(d, 350, WHITE, cy=C/2 - 90)
    centered(d, (C/2, C/2 - 90), letter, font(360, bold=True), INK)
    return im

# ---------- PlayStation face symbols (PS4 look) ----------
PSTRI   = (62, 205, 122, 255)
PSCIR   = (242, 92, 101, 255)
PSCROSS = (86, 142, 252, 255)
PSSQ    = (236, 122, 190, 255)

def ps_disc():
    """White button with a soft shadow and a thin rim, like a PS4 face."""
    im, d = canvas()
    d.ellipse((44, 60, C - 44, C - 28), fill=(0, 0, 0, 70))
    disc(d, 452, (250, 251, 253, 255), cy=C / 2 - 10)
    d.ellipse((C / 2 - 452, C / 2 - 462, C / 2 + 452, C / 2 + 442),
              outline=(196, 201, 212, 255), width=12)
    return im, d

def sym_triangle(fill=None, disc_fill=None):
    im, d = ps_disc()
    cx, cy = C / 2, C / 2 - 4
    size = 372
    pts = [(cx, cy - size * 0.56), (cx + size * 0.52, cy + size * 0.40),
           (cx - size * 0.52, cy + size * 0.40)]
    d.line(pts + [pts[0]], fill=fill or PSTRI, width=86, joint="curve")
    for q in pts:
        d.ellipse((q[0] - 43, q[1] - 43, q[0] + 43, q[1] + 43), fill=fill or PSTRI)
    return im

def sym_circle(fill=None, disc_fill=None):
    im, d = ps_disc()
    d.ellipse((C / 2 - 196, C / 2 - 206, C / 2 + 196, C / 2 + 186),
              outline=fill or PSCIR, width=88)
    return im

def sym_cross(fill=None, disc_fill=None):
    im, d = ps_disc()
    col = fill or PSCROSS
    for a in (45, -45):
        limb = Image.new("RGBA", (C, C), (0, 0, 0, 0))
        ld = ImageDraw.Draw(limb)
        ld.rounded_rectangle((C / 2 - 48, C / 2 - 222, C / 2 + 48, C / 2 + 202),
                             radius=48, fill=col)
        limb = limb.rotate(a, resample=Image.BICUBIC, center=(C / 2, C / 2 - 10))
        im.alpha_composite(limb)
    return im

def sym_square(fill=None, disc_fill=None):
    im, d = ps_disc()
    d.rounded_rectangle((C / 2 - 182, C / 2 - 192, C / 2 + 182, C / 2 + 172),
                        radius=54, outline=fill or PSSQ, width=88)
    return im

def xbox_face(letter, color):
    im, d = canvas()
    disc(d, 470, color)
    d.ellipse((44, 44, C-44, C-44), outline=(255, 255, 255, 46), width=18)
    centered(d, (C / 2, C / 2 + 6), letter, font(500, black=True), (255, 255, 255, 255))
    return im

def xbox_pill(text, fsize=300):
    im, d = canvas()
    pill(d, (20, 176, C - 20, C - 176), 190, (236, 241, 248, 255))
    centered(d, (C / 2, C / 2), text, font(fsize, black=True), INK)
    return im

def xbox_sphere():
    im, d = canvas()
    disc(d, 470, (255, 255, 255, 255))
    # two crossing curved limbs = the Xbox nexus
    for ang in (42, -42):
        limb = Image.new("RGBA", (C, C), (0, 0, 0, 0))
        ld = ImageDraw.Draw(limb)
        ld.rounded_rectangle((C/2-78, C/2-330, C/2+78, C/2+330), radius=78, fill=XBOX_GREEN)
        limb = limb.filter(ImageFilter.GaussianBlur(0))
        limb = limb.rotate(ang, resample=Image.BICUBIC, center=(C/2, C/2))
        im.alpha_composite(limb)
    mask = Image.new("L", (C, C), 0)
    ImageDraw.Draw(mask).ellipse((34, 34, C-34, C-34), fill=255)
    r, g, b, a = im.split()
    im.putalpha(Image.composite(a, Image.new("L", (C, C), 0), mask))
    return im

def view_icon():
    im, d = canvas()
    pill(d, (26, 176, C-26, C-176), 190, (236, 241, 248, 255))
    roundrect(d, (C/2-210, C/2-120, C/2+40, C/2+110), 30, INK, 40)
    roundrect(d, (C/2-40, C/2-110, C/2+210, C/2+120), 30, INK, 40)
    return im

def menu_icon():
    im, d = canvas()
    pill(d, (26, 176, C-26, C-176), 190, (236, 241, 248, 255))
    for dy in (-120, 0, 120):
        d.rounded_rectangle((C/2-180, C/2+dy-30, C/2+180, C/2+dy+30), radius=30, fill=INK)
    return im

def share_icon():
    im, d = canvas()
    pill(d, (26, 176, C-26, C-176), 190, (236, 241, 248, 255))
    # android-style share: three nodes and two links
    for (x, y) in ((C/2+130, C/2-110), (C/2+130, C/2+110), (C/2-130, C/2)):
        d.ellipse((x-72, y-72, x+72, y+72), fill=INK)
    d.line((C/2-130, C/2, C/2+130, C/2-110), fill=INK, width=52)
    d.line((C/2-130, C/2, C/2+130, C/2+110), fill=INK, width=52)
    return im

def camera_icon():
    im, d = canvas()
    pill(d, (26, 176, C-26, C-176), 190, (236, 241, 248, 255))
    d.rounded_rectangle((C/2-170, C/2-80, C/2+170, C/2+120), radius=40, fill=INK)
    d.ellipse((C/2-70, C/2-40, C/2+70, C/2+100), fill=(236, 241, 248, 255))
    d.rounded_rectangle((C/2-40, C/2-140, C/2+40, C/2-80), radius=20, fill=INK)
    return im

def create_icon():
    im, d = canvas()
    pill(d, (26, 176, C-26, C-176), 190, (236, 241, 248, 255))
    roundrect(d, (C/2-210, C/2-130, C/2+40, C/2+120), 34, INK, 38)
    roundrect(d, (C/2-40, C/2-120, C/2+210, C/2+130), 34, INK, 38)
    return im

def ps_logo():
    im, d = canvas()
    disc(d, 470, WHITE)
    f = font(330, black=True)
    centered(d, (C/2, C/2 + 6), "PS", f, INK)
    return im

def ps_pill(text, fsize=300, accent=None):
    im, d = canvas()
    pill(d, (20, 176, C - 20, C - 176), 190, (236, 241, 248, 255))
    centered(d, (C / 2, C / 2), text, font(fsize, black=True), INK)
    return im

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "res", "drawable-nodpi")
DOCS_IMG = os.path.join(ROOT, "docs", "images")
def save(im, name):
    out(im, os.path.join(OUT, name))

# Nintendo / shared
for letter in "ABXY":
    save(nintendo_disc(letter, None), f"ic_{letter.lower()}.png")
save(nintendo_pill("L"), "ic_l.png")
save(nintendo_pill("R"), "ic_r.png")
save(nintendo_pill("ZL", 300), "ic_zl.png")
save(nintendo_pill("ZR", 300), "ic_zr.png")
save(plus_minus("minus"), "ic_minus.png")
save(plus_minus("plus"), "ic_plus.png")
save(home_nintendo(), "ic_home.png")
save(capture_switch(), "ic_capture.png")
save(dpad("up"), "ic_dup.png")
save(dpad("right"), "ic_dright.png")
save(dpad("down"), "ic_ddown.png")
save(dpad("left"), "ic_dleft.png")
save(stick_button("L"), "ic_l3.png")
save(stick_button("R"), "ic_r3.png")

# Xbox
save(xbox_face("A", XG), "xb_a.png")
save(xbox_face("B", XR), "xb_b.png")
save(xbox_face("X", XB), "xb_x.png")
save(xbox_face("Y", XY), "xb_y.png")
save(xbox_pill("LB"), "xb_l.png")
save(xbox_pill("RB"), "xb_r.png")
save(xbox_pill("LT"), "xb_zl.png")
save(xbox_pill("RT"), "xb_zr.png")
save(view_icon(), "xb_minus.png")
save(menu_icon(), "xb_plus.png")
save(xbox_sphere(), "xb_home.png")
save(share_icon(), "xb_capture.png")

# PlayStation
save(sym_triangle(), "ps_x.png")   # top    = triangle
save(sym_square(), "ps_y.png")     # left   = square
save(sym_circle(), "ps_a.png")     # right  = circle
save(sym_cross(), "ps_b.png")      # bottom = cross
save(ps_pill("L1"), "ps_l.png")
save(ps_pill("R1"), "ps_r.png")
save(ps_pill("L2"), "ps_zl.png")
save(ps_pill("R2"), "ps_zr.png")
save(create_icon(), "ps_minus.png")
save(menu_icon(), "ps_plus.png")
save(ps_logo(), "ps_home.png")
save(camera_icon(), "ps_capture.png")

# preview sheet
names = sorted(f for f in os.listdir(OUT) if f.endswith('.png') and not f.startswith('app_icon'))
cols, cell = 8, 150
rows = (len(names) + cols - 1) // cols
sheet = Image.new("RGB", (cols*cell, rows*cell), (18, 20, 26))
sd = ImageDraw.Draw(sheet)
for i, n in enumerate(names):
    im = Image.open(os.path.join(OUT, n)).convert("RGBA").resize((128, 128), Image.LANCZOS)
    x, y = (i % cols)*cell+10, (i // cols)*cell+6
    sheet.paste(im, (x, y), im)
    sd.text((x, y+130), n[:-4], fill=(190, 210, 255))
sheet.save(os.path.join(DOCS_IMG, "button-assets-preview.png"))
print("wrote", len(names), "assets")
