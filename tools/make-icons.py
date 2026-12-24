"""Builds the launcher icons for both apps.

Controlatron (Java): white gamepad on solid red.
R-Controlatron (Rust): same white gamepad on solid rusty orange.
The glyph is drawn as vector shapes at 1024 px and downsampled with
LANCZOS, so edges stay sharp at every launcher size.
"""
from PIL import Image, ImageDraw, ImageFilter
import os
import shutil

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

RED = (224, 27, 36)
RUST = (201, 83, 15)

SS = 4  # supersample factor for the vector glyph
BASE = 512


def glyph_mask(size=512):
    """White gamepad silhouette as an alpha mask (size x size)."""
    big = size * SS
    k = big / 1024.0
    m = Image.new('L', (big, big), 0)
    d = ImageDraw.Draw(m)

    def rr(x0, y0, x1, y1, r, fill=255):
        d.rounded_rectangle(
            [x0 * k, y0 * k, x1 * k, y1 * k], radius=r * k, fill=fill
        )

    def el(x0, y0, x1, y1, fill=255):
        d.ellipse([x0 * k, y0 * k, x1 * k, y1 * k], fill=fill)

    # body and grips
    rr(196, 318, 828, 636, 150)
    el(150, 470, 430, 812)
    el(594, 470, 874, 812)
    # join grips to the body smoothly
    rr(258, 520, 766, 690, 90)

    # cut-outs: d-pad cross (left) and four face buttons (right)
    cut = 0
    rr(342, 452, 486, 504, 16, cut)
    rr(388, 406, 440, 550, 16, cut)
    for cx, cy in [(694, 454), (748, 508), (694, 562), (640, 508)]:
        el(cx - 24, cy - 24, cx + 24, cy + 24, cut)

    small = m.resize((size, size), Image.LANCZOS)
    small = small.filter(ImageFilter.SMOOTH)
    return small.point(lambda v: 0 if v < 10 else v)


def icon_for(color, glyph):
    bg = Image.new('RGB', (BASE, BASE), color)
    white = Image.new('RGB', (BASE, BASE), (255, 255, 255))
    bg.paste(white, (0, 0), glyph)
    return bg


def build_app(app_dir, color, glyph, master):
    res = os.path.join(app_dir, 'res-icon')
    if os.path.isdir(res):
        shutil.rmtree(res)
    for d in [
        'drawable', 'drawable-nodpi', 'mipmap-anydpi-v26',
        'mipmap-mdpi', 'mipmap-hdpi', 'mipmap-xhdpi',
        'mipmap-xxhdpi', 'mipmap-xxxhdpi',
    ]:
        os.makedirs(os.path.join(res, d), exist_ok=True)

    # adaptive icon background
    with open(os.path.join(res, 'drawable', 'ic_launcher_bg.xml'), 'w', newline='\n') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n'
                '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
                '    <solid android:color="#FF%02X%02X%02X" />\n'
                '</shape>\n' % (color[0], color[1], color[2]))
    with open(os.path.join(res, 'mipmap-anydpi-v26', 'ic_launcher.xml'), 'w', newline='\n') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@drawable/ic_launcher_bg" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_fg" />\n'
                '</adaptive-icon>\n')

    # foreground: white glyph in the safe zone of the 108dp layer
    art_w = 190
    crop = glyph.crop(glyph.getbbox())
    scale = art_w / crop.width
    crop = crop.resize(
        (art_w, max(1, int(round(crop.height * scale)))), Image.LANCZOS
    )
    fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
    white = Image.new('RGBA', crop.size, (255, 255, 255, 255))
    white.putalpha(crop)
    fg.paste(white, ((432 - white.width) // 2, (432 - white.height) // 2), white)
    fg.save(os.path.join(res, 'drawable-nodpi', 'ic_launcher_fg.png'), optimize=True)

    # full square icon (about screen and previews)
    full = icon_for(color, glyph)
    full.save(os.path.join(res, 'drawable-nodpi', 'app_icon.png'), optimize=True)
    master(full)

    # legacy mipmaps
    for folder, size in [
        ('mipmap-mdpi', 48), ('mipmap-hdpi', 72), ('mipmap-xhdpi', 96),
        ('mipmap-xxhdpi', 144), ('mipmap-xxxhdpi', 192),
    ]:
        small = full.resize((size, size), Image.LANCZOS).convert('RGB')
        out = os.path.join(res, folder)
        small.save(os.path.join(out, 'ic_launcher.png'), optimize=True)
        mask_c = Image.new('L', (size, size), 0)
        ImageDraw.Draw(mask_c).ellipse((0, 0, size - 1, size - 1), fill=255)
        rnd = Image.new('RGBA', (size, size), (0, 0, 0, 0))
        rnd.paste(small, (0, 0), mask_c)
        rnd.save(os.path.join(out, 'ic_launcher_round.png'), optimize=True)
    print('icons:', app_dir)


def main():
    glyph = glyph_mask()
    os.makedirs(os.path.join(ROOT, 'docs', 'images'), exist_ok=True)

    build_app(
        os.path.join(ROOT, 'Controlatron'), RED, glyph,
        lambda im: im.save(os.path.join(ROOT, 'assets', 'app_icon_controlatron.png'), optimize=True),
    )
    build_app(
        os.path.join(ROOT, 'R-Controlatron'), RUST, glyph,
        lambda im: im.save(os.path.join(ROOT, 'assets', 'app_icon_rcontrolatron.png'), optimize=True),
    )
    # keep assets/app_icon.png as the Java app icon (about/docs use)
    icon_for(RED, glyph).save(os.path.join(ROOT, 'assets', 'app_icon.png'), optimize=True)
    Image.open(os.path.join(ROOT, 'assets', 'app_icon_controlatron.png')).resize(
        (256, 256), Image.LANCZOS).save(
        os.path.join(ROOT, 'docs', 'images', 'icon-preview-java.png'))
    Image.open(os.path.join(ROOT, 'assets', 'app_icon_rcontrolatron.png')).resize(
        (256, 256), Image.LANCZOS).save(
        os.path.join(ROOT, 'docs', 'images', 'icon-preview-rust.png'))

    # Windows bench icon (unchanged artwork)
    ico_sizes = [16, 24, 32, 48, 64, 128, 256]
    ico_dir = os.path.join(ROOT, 'Testaron')
    test_src = os.path.join(ico_dir, 'Testaron_icon.png')
    if os.path.isdir(ico_dir) and os.path.exists(test_src):
        t = Image.open(test_src).convert('RGB')
        t.resize((256, 256), Image.LANCZOS).save(
            os.path.join(ico_dir, 'icon.ico'), sizes=[(s, s) for s in ico_sizes]
        )
    print('icons ok')


if __name__ == '__main__':
    main()
