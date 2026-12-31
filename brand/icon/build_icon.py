#!/usr/bin/env python3
"""Zovex adaptive-icon build (v3).

Why v3: pixel-keying the render can never produce the monochrome/themed layer.
The bright chrome rims sit above the key threshold while the matte gunmetal
faces sit below it, so a keyed mask comes out as a hollow outline of the letter
-- invisible at 48px. Keying *is* still the right tool for the coloured
foreground, because there we want the bloom.

So this script splits responsibility:
  GEOMETRY  -- the Z constructed analytically from the rim measurements taken
               off the master (bbox 478x518, bar 121, diagonal 106 @1080).
               Drives the monochrome layer, the safe-zone scale and centring.
  KEYING    -- soft smoothstep key, capped to 0.6 outside the glyph, drives the
               colour foreground's glow. Inside the glyph alpha is floored to the
               geometry so the body is opaque over any background layer.
"""
from PIL import Image, ImageChops, ImageDraw, ImageFilter
import os, sys

MASTER = sys.argv[1] if len(sys.argv) > 1 else 'brand/icon/zovex-3d-icon-A.png'
OUT = 'brand/icon/layers'
C = 1080
KEY_LO, KEY_HI = 26, 46
BLOOM_CAP = 0.60

# --- master-space metrics, measured from the bright rims of the render ------
LET_X0, LET_Y0 = 301, 277        # top-left of the letter at 1080 scale
LET_W, LET_H = 478, 518
BAR = 121                        # horizontal-bar thickness
DIAG = 106                       # diagonal stroke thickness (measured horizontally)
CORNER = 9                       # dp*10 radius to ease the four sharp tips

os.makedirs(OUT, exist_ok=True)
log = lambda *a: print(*a, flush=True)
src = Image.open(MASTER).convert('RGB').resize((C, C), Image.LANCZOS)
gp = src.convert('L').load()


def z_mask(size, origin, bar, diag, scale=1.0, feather=0.0):
    """Filled geometric Z: two bars + a corner-to-corner diagonal."""
    w, h = [max(1, int(v * scale)) for v in size]
    o = [int(v * scale) for v in origin]
    b, dg = bar * scale, diag * scale
    im = Image.new('L', (C, C), 0)
    d = ImageDraw.Draw(im)
    d.rectangle([o[0], o[1], o[0] + w - 1, o[1] + b - 1], fill=255)          # top bar
    d.rectangle([o[0], o[1] + h - int(b) - 1, o[0] + w - 1, o[1] + h - 1], fill=255)  # bottom
    x, y, W, H = o[0], o[1], w, h
    d.polygon([(x + W - dg, y), (x + W, y), (x + dg, y + H), (x, y + H)], fill=255)
    if feather:
        im = im.filter(ImageFilter.GaussianBlur(feather))
    return im, (w, h)


geom, _ = z_mask((LET_W, LET_H), (LET_X0, LET_Y0), BAR, DIAG, 1.0, 1.2)

# ease the four sharp tips: opening rounds convex corners
k = max(3, (CORNER * 2) | 1)
geom_r = geom.filter(ImageFilter.MinFilter(k)).filter(ImageFilter.MaxFilter(k))
geom_r = geom_r.point(lambda v: 255 if v > 110 else 0)
gm = geom_r.load()
gx = [x for y in range(C) for x in range(C) if gm[x, y] > 127]
gy = [y for y in range(C) for x in range(C) if gm[x, y] > 127]
gx0, gx1, gy0, gy1 = min(gx), max(gx), min(gy), max(gy)
GW, GH = gx1 - gx0 + 1, gy1 - gy0 + 1
area = len(gx)
log(f'geometry Z  {GW}x{GH}  fill {100*area/(GW*GH):.1f}% of bbox  centre ({(gx0+gx1)/2:.0f},{(gy0+gy1)/2:.0f})')

# safe-zone scale from the analytic half-extents
half_w, half_h = (gx1 - gx0) / 2, (gy1 - gy0) / 2
maxr = (half_w ** 2 + half_h ** 2) ** 0.5
HOLD_R = 316
f = min(HOLD_R / maxr, 1.0)
log(f'  half-extent {half_w:.0f}x{half_h:.0f}px  corner radius {maxr:.0f}px vs 330dp-safe limit -> scale {f:.3f}')

gcx, gcy = (gx0 + gx1) / 2, (gy0 + gy1) / 2
# ---- recolour the master region around the letter, keyed ------------------
PAD = 70
box = (max(0, gx0 - PAD), max(0, gy0 - PAD), min(C, gx1 + PAD), min(C, gy1 + PAD))
bw, bh = box[2] - box[0], box[3] - box[1]
nw, nh = int(bw * f), int(bh * f)
mark = src.crop(box).resize((nw, nh), Image.LANCZOS)

soft = Image.new('L', (C, C)); sp = soft.load()
for y in range(C):
    for x in range(C):
        v = gp[x, y]
        if v <= KEY_LO:
            a = 0
        elif v >= KEY_HI:
            a = 255
        else:
            t = (v - KEY_LO) / (KEY_HI - KEY_LO)
            a = int(255 * t * t * (3 - 2 * t))
        sp[x, y] = a
soft = soft.filter(ImageFilter.GaussianBlur(1.0))

offx = int(C / 2 - (gcx - box[0]) * f)
offy = int(C / 2 - (gcy - box[1]) * f)

geom_c = geom.crop(box).resize((nw, nh), Image.LANCZOS).filter(ImageFilter.GaussianBlur(1.6))
soft_c = soft.crop(box).resize((nw, nh), Image.LANCZOS)
bloom = soft_c.point(lambda v: int(v * BLOOM_CAP))
final_a = ImageChops.lighter(bloom, geom_c.point(lambda v: 255 if v > 140 else 0))
fg = Image.new('RGBA', (C, C), (0, 0, 0, 0))
col = mark.convert('RGBA'); col.putalpha(final_a)
fg.paste(col, (offx, offy), col)

# ---- background: obsidian, cyan upper-left / violet lower-right ------------
bg = Image.new('RGB', (C, C), (8, 11, 16)); d = ImageDraw.Draw(bg)
for r in range(C, 0, -2):
    v = int(6 + 24 * (1 - r / C) ** 1.6)
    d.ellipse([C/2 - r, C/2 - r, C/2 + r, C/2 + r],
              fill=(max(3, v - 1), max(5, v), min(30, v + 8)))
tint = Image.new('RGB', (C, C), (0, 0, 0)); td = ImageDraw.Draw(tint)
td.ellipse([-260, -300, 720, 680], fill=(0, 38, 56))
td.ellipse([420, 460, 1360, 1380], fill=(36, 6, 58))
bg = Image.blend(bg, Image.composite(tint, bg, Image.new('L', (C, C), 90)), 0.5)
bg = Image.blend(Image.new('RGB', (C, C), (8, 11, 16)),
                 bg.filter(ImageFilter.GaussianBlur(30)), 0.85)
bgf = Image.new('RGBA', (C, C)); bgf.paste(bg)

# ---- monochrome: flat geometric glyph, same transform as the fg -----------
gsmall = geom_r.crop(box).resize((nw, nh), Image.LANCZOS).point(lambda v: 255 if v > 110 else 0)
mono = Image.new('RGBA', (C, C), (0, 0, 0, 0))
gl = Image.new('RGBA', (C, C), (0, 0, 0, 0))
gl.paste(Image.new('RGB', gsmall.size, (255, 255, 255)), (offx, offy), gsmall)
mono = Image.alpha_composite(mono, gl)

bgf.save(f'{OUT}/ic_launcher_background.png')
fg.save(f'{OUT}/ic_launcher_foreground.png')
mono.save(f'{OUT}/ic_launcher_monochrome.png')

comp = Image.alpha_composite(bgf, fg)
for nm, s in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
    full = comp.resize((s, s), Image.LANCZOS)
    full.convert('RGB').save(f'{OUT}/ic_launcher_{nm}.png')
    rnd = full.copy(); mk = Image.new('L', (s, s), 0)
    ImageDraw.Draw(mk).rounded_rectangle([0, 0, s - 1, s - 1], radius=int(s * .22), fill=255)
    rnd.putalpha(mk); rnd.save(f'{OUT}/ic_launcher_round_{nm}.png')

mk = Image.new('L', (C, C), 0)
ImageDraw.Draw(mk).ellipse([0, 0, C - 1, C - 1], fill=255)
ci = Image.new('RGBA', (C, C), (0, 0, 0, 0)); ci.paste(comp, (0, 0), mk)
ci.save(f'{OUT}/proof_circle.png')

# overlay: does the analytic Z actually match the rendered letter?
ov = src.convert('RGBA')
red = Image.new('RGBA', (C, C), (0, 0, 0, 0))
rp = Image.new('L', (C, C), 0)
ImageDraw.Draw(rp).rectangle([0, 0, C - 1, C - 1], fill=0)
gshow = geom.point(lambda v: int(v * 0.55))
overlay = Image.new('RGBA', (C, C), (0, 0, 0, 0))
overlay.paste(Image.new('RGB', (C, C), (255, 40, 60)), (0, 0), gshow)
Image.alpha_composite(ov, overlay).convert('RGB').save(f'{OUT}/proof_geometry_overlay.png')

b = Image.new('RGB', (1080, 560), (128, 128, 128))
for i, s in enumerate((240, 160, 96, 48)):
    b.paste(comp.convert('RGB').resize((s, s), Image.LANCZOS), (24 + i * 265, 30))
    b.paste(Image.alpha_composite(Image.new('RGBA', (s, s), (128, 128, 128, 255)),
                                  mono.resize((s, s), Image.LANCZOS)).convert('RGB'),
            (24 + i * 265, 300))
b.save(f'{OUT}/proof_sizes.png')
log('wrote %d files' % len(os.listdir(OUT)))
