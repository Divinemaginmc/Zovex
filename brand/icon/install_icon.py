#!/usr/bin/env python3
"""Copy the derived layers from brand/icon/layers into app/src/main/res.

Adaptive layers live on a 108dp canvas, so they ship at 108/162/216/324/432 px.
Legacy bitmaps are the composed square at 48/72/96/144/192 px, plus a rounded
variant now that the manifest declares android:roundIcon.
"""
import os
import sys
from PIL import Image, ImageDraw

MASTER_DIR = 'brand/icon/layers'
RES = 'app/src/main/res'
ADAPTIVE = {'mipmap-mdpi': 108, 'mipmap-hdpi': 162, 'mipmap-xhdpi': 216,
            'mipmap-xxhdpi': 324, 'mipmap-xxxhdpi': 432}
LEGACY = {'mipmap-mdpi': 48, 'mipmap-hdpi': 72, 'mipmap-xhdpi': 96,
          'mipmap-xxhdpi': 144, 'mipmap-xxxhdpi': 192}
LAYERS = ('background', 'foreground', 'monochrome')


def main():
    for d, s in ADAPTIVE.items():
        os.makedirs(f'{RES}/{d}', exist_ok=True)
        for layer in LAYERS:
            src = f'{MASTER_DIR}/ic_launcher_{layer}.png'
            if not os.path.exists(src):
                sys.exit(f'{src} missing -- run build_icon.py first')
            Image.open(src).resize((s, s), Image.LANCZOS).save(
                f'{RES}/{d}/ic_launcher_{layer}.png')
        print(f'  {d}: adaptive layers @ {s}px')

    for d, s in LEGACY.items():
        comp = Image.open(f'{MASTER_DIR}/ic_launcher_{d.split("-")[-1]}.png')
        comp.convert('RGB').save(f'{RES}/{d}/ic_launcher.png')
        rnd = comp.copy()
        mask = Image.new('L', (s, s), 0)
        ImageDraw.Draw(mask).rounded_rectangle(
            [0, 0, s - 1, s - 1], radius=int(s * 0.22), fill=255)
        rnd.putalpha(mask)
        rnd.save(f'{RES}/{d}/ic_launcher_round.png')
        print(f'  {d}: legacy + round @ {s}px')


if __name__ == '__main__':
    main()
