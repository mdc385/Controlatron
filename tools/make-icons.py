from PIL import Image, ImageDraw, ImageOps, ImageFilter
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'assets', 'app_icon.png')
im = Image.open(SRC).convert('RGB')
print('source', im.size)

# Legacy square icon: keep the exact art, resized cleanly with Lanczos.
legacy = im.resize((512, 512), Image.LANCZOS)
legacy.save(os.path.join(ROOT, 'res', 'drawable-nodpi', 'app_icon.png'), optimize=True)

# Legacy launcher icons for older Android versions (API < 26).
for folder, size in [
    ('mipmap-mdpi', 48),
    ('mipmap-hdpi', 72),
    ('mipmap-xhdpi', 96),
    ('mipmap-xxhdpi', 144),
    ('mipmap-xxxhdpi', 192),
]:
    icon = im.resize((size, size), Image.LANCZOS)
    out = os.path.join(ROOT, 'res', folder)
    icon.save(os.path.join(out, 'ic_launcher.png'), optimize=True)
    # Round version: circle mask.
    mask = Image.new('L', (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    rnd = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    rnd.paste(icon, (0, 0), mask)
    rnd.save(os.path.join(out, 'ic_launcher_round.png'), optimize=True)

# Adaptive foreground: the white gamepad is the part where all three colour
# channels are high; the orange plate has a low blue channel.
px = im.load()
w, h = im.size
mask = Image.new('L', (w, h), 0)
mp = mask.load()
for y in range(h):
    for x in range(w):
        r, g, b = px[x, y]
        lum = min(r, g, b)
        a = int(max(0, min(255, (lum - 110) * 255 / 110)))
        mp[x, y] = a
mask = mask.filter(ImageFilter.SMOOTH)

fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
# Controller art is about 76% of the source width; scale it to 64% of the
# 108dp layer and centre it, leaving room for every mask shape.
art_w = 276
mask2 = mask.crop(mask.getbbox())
scale = art_w / mask2.width
mask2 = mask2.resize((art_w, max(1, int(mask2.height * scale))), Image.LANCZOS)
white = Image.new('RGBA', mask2.size, (255, 255, 255, 255))
white.putalpha(mask2)
fg.paste(white, ((432 - white.width) // 2, (432 - white.height) // 2), white)
fg.save(os.path.join(ROOT, 'res', 'drawable-nodpi', 'ic_launcher_fg.png'), optimize=True)

# A high-resolution master for the Windows test bench icon.
master = im.resize((512, 512), Image.LANCZOS).convert('RGBA')
master.save(os.path.join(ROOT, 'assets', 'app_icon_master.png'), optimize=True)

# Multi-size .ico for the Testaron Windows bench, from its own artwork.
ico_sizes = [16, 24, 32, 48, 64, 128, 256]
ico_dir = os.path.join(ROOT, 'Testaron')
if os.path.isdir(ico_dir):
    test_src = os.path.join(ico_dir, 'Testaron_icon.png')
    t = Image.open(test_src).convert('RGB')
    plate = t.resize((256, 256), Image.LANCZOS)
    for old in ('icon.ico', 'ControlaTest.ico'):
        p = os.path.join(ico_dir, old)
        if os.path.exists(p):
            os.remove(p)
    plate.save(os.path.join(ico_dir, 'icon.ico'), sizes=[(s, s) for s in ico_sizes])
    print('ok', os.path.getsize(os.path.join(ico_dir, 'icon.ico')), 'ico bytes')
print('icons ok')
