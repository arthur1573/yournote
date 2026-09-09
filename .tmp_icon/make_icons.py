# -*- coding: utf-8 -*-
"""Regenerate icon resources: crop white border, sample true background color."""
import io
import os
from PIL import Image

ROOT = r'<project-dir>'
SRC = os.path.join(ROOT, '.tmp_icon', 'icon.png')
RES = os.path.join(ROOT, 'src', 'main', 'res')

im = Image.open(SRC).convert('RGBA')
W, H = im.size
px = im.load()

# 1) Find content bounds: skip near-white border pixels
def is_whiteish(rgb, tol=28):
    return rgb[0] > 255 - tol and rgb[1] > 255 - tol and rgb[2] > 255 - tol

min_x, min_y, max_x, max_y = W, H, 0, 0
for y in range(0, H, 4):
    for x in range(0, W, 4):
        r, g, b, a = px[x, y]
        if a > 200 and not is_whiteish((r, g, b)):
            min_x = min(min_x, x); max_x = max(max_x, x)
            min_y = min(min_y, y); max_y = max(max_y, y)
print('content bbox:', min_x, min_y, max_x, max_y)

crop = im.crop((min_x, min_y, max_x + 1, max_y + 1))
cw, ch = crop.size
side = max(cw, ch)
square = Image.new('RGBA', (side, side), (0, 0, 0, 0))
square.paste(crop, ((side - cw) // 2, (side - ch) // 2), crop)

# 2) True background color: average of mid-edge pixels of the cropped content
edges = []
for (ex, ey) in [(side // 2, 2), (side // 2, side - 3), (2, side // 2), (side - 3, side // 2)]:
    r, g, b, a = square.getpixel((ex, ey))
    if a > 200 and not is_whiteish((r, g, b)):
        edges.append((r, g, b))
avg = tuple(sum(c[i] for c in edges) // len(edges) for i in range(3)) if edges else (26, 35, 126)
print('background color:', avg)
bg_hex = '#{:02X}{:02X}{:02X}'.format(*avg)

# 3) Legacy launcher PNGs per density
legacy = {
    'mipmap-mdpi': 48, 'mipmap-hdpi': 72, 'mipmap-xhdpi': 96,
    'mipmap-xxhdpi': 144, 'mipmap-xxxhdpi': 192,
}
for folder, size in legacy.items():
    d = os.path.join(RES, folder)
    os.makedirs(d, exist_ok=True)
    square.resize((size, size), Image.LANCZOS).save(
        os.path.join(d, 'ic_launcher.png'), 'PNG')
    print('wrote', folder, size)

# 4) Adaptive foreground: content scaled to ~66% of 432 canvas, centered
canvas = Image.new('RGBA', (432, 432), (0, 0, 0, 0))
target = int(432 * 0.66)
small = square.resize((target, target), Image.LANCZOS)
canvas.paste(small, ((432 - target) // 2, (432 - target) // 2), small)
fg_dir = os.path.join(RES, 'drawable-nodpi')
os.makedirs(fg_dir, exist_ok=True)
canvas.save(os.path.join(fg_dir, 'ic_launcher_foreground.png'), 'PNG')
print('wrote adaptive foreground 432')

# 5) In-app icon
square.resize((256, 256), Image.LANCZOS).save(
    os.path.join(fg_dir, 'app_icon.png'), 'PNG')
print('wrote app_icon 256')

# 6) Adaptive background vector
bg_xml = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="%s"
        android:pathData="M0,0 L108,0 L108,108 L0,108 Z" />
</vector>
''' % bg_hex
with io.open(os.path.join(RES, 'drawable', 'ic_launcher_background.xml'), 'w', encoding='utf-8', newline='\n') as f:
    f.write(bg_xml)
print('wrote background xml', bg_hex)

# 7) Remove old vector foreground
fg_xml = os.path.join(RES, 'drawable', 'ic_launcher_foreground.xml')
if os.path.exists(fg_xml):
    os.remove(fg_xml)
    print('removed old foreground xml')
print('done')
