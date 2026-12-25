"""Builds the launcher icons for both apps.

Same gamepad artwork centered on a solid background, not zoomed: the artwork
takes about 58% of the square icon width. The artwork is the D2 icon set
gamepad icon (d2lang/d2, https://icons.d2lang.com/tech%2F048-gamepad.svg),
saved as assets/icon_d2.png.
Controlatron (Java): red background (#E01B24).
R-Controlatron (Rust): pure orange background (#FF8000).
"""
from PIL import Image, ImageDraw
import os
import shutil

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

RED = (224, 27, 36)
RUST = (255, 128, 0)

BASE = 512
ART = os.path.join(ROOT, 'assets', 'icon_d2.png')
ART_FULL = 0.58   # artwork width / square icon width (not zoomed)
ART_FG = 0.40     # artwork width / 432 px adaptive foreground layer


def icon_art():
    """The shared gamepad artwork, cropped to its visible pixels (RGBA)."""
    im = Image.open(ART).convert('RGBA')
    return im.crop(im.getbbox())


def place(bg, art, width):
    """Paste the artwork centered on bg, scaled to the given pixel width."""
    h = max(1, int(round(art.height * width / art.width)))
    a = art.resize((width, h), Image.LANCZOS)
    x = (bg.width - width) // 2
    y = (bg.height - h) // 2
    bg.alpha_composite(a, (x, y))
    return bg


def full_icon(color, art):
    bg = Image.new('RGBA', (BASE, BASE), color + (255,))
    place(bg, art, int(round(BASE * ART_FULL)))
    return bg.convert('RGB')


def build_app(app_dir, color, art, master):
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

    # foreground: the artwork inside the safe zone of the 108dp layer
    fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
    place(fg, art, int(round(432 * ART_FG)))
    fg.save(os.path.join(res, 'drawable-nodpi', 'ic_launcher_fg.png'), optimize=True)

    # full square icon (about screen and previews)
    full = full_icon(color, art)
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
    art = icon_art()
    os.makedirs(os.path.join(ROOT, 'docs', 'images'), exist_ok=True)

    build_app(
        os.path.join(ROOT, 'Controlatron'), RED, art,
        lambda im: im.save(os.path.join(ROOT, 'assets', 'app_icon_controlatron.png'), optimize=True),
    )
    build_app(
        os.path.join(ROOT, 'R-Controlatron'), RUST, art,
        lambda im: im.save(os.path.join(ROOT, 'assets', 'app_icon_rcontrolatron.png'), optimize=True),
    )
    # keep assets/app_icon.png as the Java app icon (about/docs use)
    full_icon(RED, art).save(os.path.join(ROOT, 'assets', 'app_icon.png'), optimize=True)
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
