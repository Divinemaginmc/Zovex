# Zovex — app icon, art direction

Sleek 3D. A single letterform, lit like a product shot, not decorated like a
sticker.

## The mark

The **Z** is the whole identity. It is built from two horizontal bars and one
corner-to-corner diagonal, mitered — no curves, no serifs, no ornament. That
construction is deliberate: a Z is the only letter whose silhouette stays
readable when it is rotated, inverted, or reduced to a 48px glyph, because all
three of its strokes carry equal weight.

| attribute | value |
|---|---|
| letter bbox (canonical, 1080px space) | 478 × 518 |
| bar thickness | 121 px (23.4% of height) |
| diagonal thickness | 106 px measured horizontally |
| tip easing | 9dp radius, applied to the monochrome only |
| optical centre | (540, 536) — 4px above geometric centre; a Z sits high |

**Materials.** Brushed gunmetal body, one chamfer per edge, polished chrome
apex on the bevels. A single emissive channel runs the inner contour and shifts
**cyan `#31D8F0` (upper left) → violet `#A855F7` (lower right)**. The channel is
the brand's temperature signature — it also appears in the in-app loading glyph,
so the icon and the streaming state read as one system.

**Field.** Deep obsidian `#080B10`, lifted ~14% in a soft centre falloff, with a
faint cyan bias top-left and violet bias bottom-right picked up from the channel.
Never flat black: a flat field dies against an AMOLED wallpaper and loses the
sense that the object is occupying space.

## Why the master render could not ship

`zovex-icon.png` (root) is good art but non-compliant production. Measured:

- the mark fills **64.8% × 68.9%** of the canvas;
- the old workflow's `-crop 68%x68%` clipped **8px off the top and 2px off the
  bottom** of the rim glow;
- Android's adaptive mask exposes only the central **66 of 108dp**, which clipped
  **43px top, 37px bottom, 19px each side** — the Z's own corners were lopped off
  in every launcher shape.

The rebuild places the mark at **43% of canvas height**, verified against both
constraints: **zero clipping under the workflow crop and zero under the launcher
mask.**

## Layer rules (the part that was actually broken)

The rabbit survived on the home screen for three stacked reasons, none of them
artistic:

1. One UI and Pixel compose the **adaptive** layers from
   `mipmap-anydpi-v26/ic_launcher.xml`. The legacy `ic_launcher.png` that the old
   workflow wrote is ignored on API 26+.
2. `ic_launcher_background.png` was **solid white**, so every shape mask produced
   a white disc.
3. `ic_launcher_monochrome.png` was **byte-identical to the foreground**
   (`b84f55ee…`) — the Android 13 themed-icon layer was never authored, just
   copied.

So the pipeline now emits, for all five densities:

| file | canvas | content |
|---|---|---|
| `ic_launcher_background` | 108dp | obsidian gradient, no letter |
| `ic_launcher_foreground` | 108dp | 3D Z, body opaque, bloom capped at 0.6 |
| `ic_launcher_monochrome` | 108dp | flat geometric Z silhouette |
| `ic_launcher` | 48dp base | composed square, legacy fallback |
| `ic_launcher_round` | 48dp base | 22% corner radius, now wired to `android:roundIcon` |

**The monochrome is drawn, not keyed.** Keying the render can never work: the
chrome rims sit above the luminance threshold while the matte gunmetal faces sit
below it, so a keyed mask comes out as a hollow outline of the letter — and an
outline collapses into noise at 48px. First attempt here produced exactly that
blob. The themed layer is therefore constructed analytically from the rim
measurements and overlaid back onto the render to confirm it lands on the real
letterform.

## Reproduce

```sh
python3 brand/icon/build_icon.py brand/icon/zovex-3d-icon-A.png
python3 brand/icon/install_icon.py
```

To ship a new master, drop it in `brand/icon/` and run the `Update Zovex App
Icon` workflow. It calls both scripts and fails if any of the 15 adaptive layers
is missing, or if foreground and monochrome come out byte-identical again.
Derived artefacts land in `brand/icon/layers/`.

## Open items

- **Wordmark.** The in-app "Zovex" script is a casual brush face. Against a
  hard-edged chrome Z it reads as two different companies — the launcher label
  font in the screenshots reinforces it. Recommendation: set the wordmark in a
  squarish geometric grotesque with the emissive channel as its only flourish, or
  retire the wordmark and let the Z stand alone in the drawer header.
- **`rabbit.xml` + `RabbitLoading.kt`.** The loading indicator is still upstream
  rikkaHub branding. The natural successor is this Z with the emissive channel
  animating along its contour.
- **`Theme.Rikkahub`** is still the manifest theme name.
