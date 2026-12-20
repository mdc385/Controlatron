from PIL import Image, ImageOps, ImageFilter
import os, math

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'assets', 'app_icon.jpg')
im = Image.open(SRC).convert('RGB')
print('source', im.size)

# Legacy square icon: keep the exact art, resized cleanly with Lanczos.
legacy = im.resize((512, 512), Image.LANCZOS)
legacy.save(os.path.join(ROOT, 'res', 'drawable-nodpi', 'app_icon.png'), optimize=True)

# Adaptive foreground: lift the white gamepad out of the dark plate as a
# transparent mask, then clean it so the launcher can place it in the safe zone.
px = im.load()
w, h = im.size
mask = Image.new('L', (w, h), 0)
mp = mask.load()
for y in range(h):
    for x in range(w):
        r, g, b = px[x, y]
        lum = max(r, g, b)
        a = int(max(0, min(255, (lum - 45) * 255 / 175)))
        mp[x, y] = a
mask = mask.filter(ImageFilter.SMOOTH)

fg = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
# Controller art in the source is about 56% of the width; scale it to 64% of
# the 108dp layer and centre it, leaving room for every mask shape.
art_w = 190
mask2 = mask.crop(mask.getbbox())
scale = art_w / mask2.width
mask2 = mask2.resize((art_w, max(1, int(mask2.height * scale))), Image.LANCZOS)
white = Image.new('RGBA', mask2.size, (255, 255, 255, 255))
white.putalpha(mask2)
fg.paste(white, ((432 - white.width) // 2, (432 - white.height) // 2), white)
fg.save(os.path.join(ROOT, 'res', 'drawable-nodpi', 'ic_launcher_fg.png'), optimize=True)

# A high-resolution master for the Windows test bench icon.
master = Image.new('RGBA', (512, 512), (0, 0, 0, 0))
# Background plate matching the source: the launcher icon is the same art.
plate = im.resize((512, 512), Image.LANCZOS)
master.paste(plate, (0, 0))
master.save(os.path.join(ROOT, 'assets', 'app_icon_master.png'), optimize=True)

# Multi-size .ico for the Windows tool (BMP entries, DIB-based).
ico_sizes = [16, 24, 32, 48, 64, 128, 256]
ico_dir = os.path.join(ROOT, 'archive', 'windows', 'ControlaTest')
os.makedirs(ico_dir, exist_ok=True)
plate.save(os.path.join(ico_dir, 'icon.ico'), sizes=[(s, s) for s in ico_sizes])
print('ok', os.path.getsize(os.path.join(ico_dir, 'icon.ico')), 'ico bytes')
