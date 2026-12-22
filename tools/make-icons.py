from PIL import Image, ImageDraw, ImageFilter
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GLYPH = os.path.join(ROOT, 'assets', 'icon_glyph_src.png')

# Old orange Controlatron colour: top-left #FF9600 -> bottom-right #FF2E00.
C0 = (0xFF, 0x96, 0x00)
C1 = (0xFF, 0x2E, 0x00)


def orange_plate(size):
    """Diagonal orange gradient plate."""
    img = Image.new('RGB', (size, size))
    px = img.load()
    denom = max(1, (size - 1) * 2)
    for y in range(size):
        for x in range(size):
            t = (x + y) / denom
            px[x, y] = (
                int(C0[0] + (C1[0] - C0[0]) * t),
                int(C0[1] + (C1[1] - C0[1]) * t),
                int(C0[2] + (C1[2] - C0[2]) * t),
            )
    return img


def glyph_mask():
    """White gamepad from the old icon source, as an alpha mask."""
    im = Image.open(GLYPH).convert('RGB')
    w, h = im.size
    px = im.load()
    mask = Image.new('L', (w, h), 0)
    mp = mask.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            lum = max(r, g, b)
            mp[x, y] = int(max(0, min(255, (lum - 140) * 255 / 115)))
    mask = mask.filter(ImageFilter.SMOOTH)
    # Drop low-alpha haze from the old plate edge; keep only the gamepad.
    return mask.point(lambda v: 0 if v < 24 else v)


mask = glyph_mask()
print('glyph', mask.size, 'bbox', mask.getbbox())

# Legacy square icon: orange plate + old white gamepad (same layout as old art).
plate512 = orange_plate(512)
white_full = Image.new('RGB', (512, 512), (255, 255, 255))
plate512.paste(white_full, (0, 0), mask)
plate512 = plate512.convert('RGBA')

plate512.convert('RGB').save(os.path.join(ROOT, 'assets', 'app_icon.png'), optimize=True)
plate512.save(os.path.join(ROOT, 'assets', 'app_icon_master.png'), optimize=True)
plate512.resize((512, 512), Image.LANCZOS).save(
    os.path.join(ROOT, 'res', 'drawable-nodpi', 'app_icon.png'), optimize=True
)

# Adaptive foreground: the old white gamepad in the safe zone of the 108dp
# layer. 190 px wide leaves room for every launcher mask shape.
art_w = 190
crop = mask.crop(mask.getbbox())
scale = art_w / crop.width
crop = crop.resize((art_w, max(1, int(round(crop.height * scale)))), Image.LANCZOS)
fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
white = Image.new('RGBA', crop.size, (255, 255, 255, 255))
white.putalpha(crop)
fg.paste(white, ((432 - white.width) // 2, (432 - white.height) // 2), white)
fg.save(os.path.join(ROOT, 'res', 'drawable-nodpi', 'ic_launcher_fg.png'), optimize=True)

# Legacy launcher PNGs for launchers that do not use adaptive icons.
for folder, size in [
    ('mipmap-mdpi', 48),
    ('mipmap-hdpi', 72),
    ('mipmap-xhdpi', 96),
    ('mipmap-xxhdpi', 144),
    ('mipmap-xxxhdpi', 192),
]:
    small = plate512.resize((size, size), Image.LANCZOS).convert('RGB')
    out = os.path.join(ROOT, 'res', folder)
    small.save(os.path.join(out, 'ic_launcher.png'), optimize=True)
    mask_c = Image.new('L', (size, size), 0)
    ImageDraw.Draw(mask_c).ellipse((0, 0, size - 1, size - 1), fill=255)
    rnd = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    rnd.paste(small, (0, 0), mask_c)
    rnd.save(os.path.join(out, 'ic_launcher_round.png'), optimize=True)

# Multi-size .ico for the Windows Testaron bench, from its own artwork.
ico_sizes = [16, 24, 32, 48, 64, 128, 256]
ico_dir = os.path.join(ROOT, 'Testaron')
if os.path.isdir(ico_dir):
    test_src = os.path.join(ico_dir, 'Testaron_icon.png')
    t = Image.open(test_src).convert('RGB')
    t.resize((256, 256), Image.LANCZOS).save(
        os.path.join(ico_dir, 'icon.ico'), sizes=[(s, s) for s in ico_sizes]
    )
print('icons ok')
