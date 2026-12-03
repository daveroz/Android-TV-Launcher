"""Deco Launcher's icon and TV banner, in Nova: Worldly's crystal icon made a TV.

A ball of clear crystal on deep space, as Worldly's globe, LotoLab's ball and SAB Monitor's radar: its bevel lit icy
towards the top left and warm towards the bottom right, an icy glint with an anamorphic streak at its top left and a
warm one with halation at its bottom right. Inside, Deco in Nova's materials: a TV screen cut in clear glass, on it a
wall of lamps in the ice light (Deco's light show, its tallest lamps white-hot), standing on a foot of polished silver.
Haze, a few out-of-focus specks and film grain, as Worldly's.

Writes, run from the launcher folder (needs numpy and Pillow):
  app/src/main/res/mipmap-*dpi/ic_launcher_{background,foreground}.webp   the adaptive icon's layers
  app/src/main/res/drawable/ic_launcher_monochrome.xml                    the themed-icon silhouette
  app/src/main/res/drawable-{xhdpi,xxxhdpi}/banner.webp                   the TV banner (320 x 180, 640 x 360)
  docs/icon.png                                                           the icon for the README

    python3 assets/make_icon.py                 writes the icon and the banner
    python3 assets/make_icon.py preview.png     also writes a preview under three launcher masks and small sizes
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))   # the launcher folder
RES = os.path.join(ROOT, 'app/src/main/res')
FONT = os.path.join(RES, 'font/futura_bold.otf')

S = 1024                       # the adaptive icon's 108 dp canvas
cx = cy = S / 2
R = 0.255 * S                  # the ball (inside the 66 dp safe zone)
yy, xx = np.mgrid[0:S, 0:S].astype(np.float32) + 0.5
dx, dy = xx - cx, yy - cy
d = np.hypot(dx, dy)
th = np.arctan2(dy, dx)
rng = np.random.default_rng(20261203)

ICE = np.array([0.80, 0.90, 1.00]); WHITE = np.ones(3); WARM = np.array([1.0, 0.63, 0.31])
HAL = np.array([1.0, 0.35, 0.18]); STREAK = np.array([0.55, 0.78, 1.0])
KEY = np.array([0x8F, 0xCB, 0xFF]) / 255.0       # Nova's light at rest
KEY_DEEP = np.array([0x2F, 0x7F, 0xE8]) / 255.0
KEY_HOT = np.array([0xE9, 0xF6, 0xFF]) / 255.0
CHROME = [(0.0, np.array([1.0, 1.0, 1.0])), (0.42, np.array([0xE6, 0xEA, 0xF0]) / 255.0),
          (1.0, np.array([0xA3, 0xAC, 0xB8]) / 255.0)]

# the mark's proportions, in radii of the ball
SCREEN_W = 1.12                 # the screen's width (its height is 9/16 of it)
SCREEN_Y = -0.10                # its middle, from the ball's
SCREEN_R = 0.08                 # its corners
LAMPS = (2, 3, 4, 3, 4, 2)      # how many lamps are lit in each column, from the bottom (of ROWS)
ROWS = 4
LAMP_GAP = 0.32                 # the gap between lamps, in lamps
NECK = (0.12, 0.09)             # the stand's neck: width and height
FOOT = (0.46, 0.055)            # its foot: width and height


def g(v, s):
    return np.exp(-(v / s) ** 2)


def blur(a, s):
    """About a gaussian of sigma s: three box blurs, along both axes."""
    r = max(1, int(s * 0.9))
    out = a.copy()
    for _ in range(3):
        for ax in (0, 1):
            c = np.cumsum(np.pad(out, [(r + 1, r) if i == ax else (0, 0) for i in range(out.ndim)], mode='edge'), axis=ax)
            hi = np.take(c, np.arange(2 * r + 1, 2 * r + 1 + out.shape[ax]), axis=ax)
            lo = np.take(c, np.arange(0, out.shape[ax]), axis=ax)
            out = (hi - lo) / (2 * r + 1)
    return out


def col(mask, colour):
    return mask[..., None] * colour[None, None, :]


def chrome(t):
    """Nova's polished silver at t (0 at the top of a figure, 1 at its foot)."""
    t = np.clip(t, 0, 1)[..., None]
    a0, c0 = CHROME[0]; a1, c1 = CHROME[1]; a2, c2 = CHROME[2]
    lo = c0 + (c1 - c0) * (t / a1)
    hi = c1 + (c2 - c1) * ((t - a1) / (a2 - a1))
    return np.where(t < a1, lo, hi)


def box_sdf(x0, y0, x1, y1, r):
    """Signed distance (pixels) to a rounded rectangle: negative inside."""
    hx, hy = (x1 - x0) / 2, (y1 - y0) / 2
    qx = np.abs(xx - (x0 + x1) / 2) - hx + r
    qy = np.abs(yy - (y0 + y1) / 2) - hy + r
    return np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - r


def fill(sdf):
    return np.clip(0.5 - sdf, 0, 1)


# ---------------------------------------------------------------- the background: deep space, haze, specks, grain
def space(w, h, seed):
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32) + 0.5
    ex, ey = x - w / 2, y - h / 2
    m = min(w, h)
    out = np.zeros((h, w, 3), np.float32) + np.array([0.016, 0.021, 0.034])
    out += np.exp(-((ex / (0.62 * max(w, h))) ** 2 + ((ey + 0.06 * h) / (0.55 * h)) ** 2))[..., None] * np.array([0.05, 0.065, 0.095])
    out += np.exp(-(((ex - 0.22 * m) / (0.3 * m)) ** 2 + ((ey - 0.24 * m) / (0.3 * m)) ** 2))[..., None] * np.array([0.045, 0.026, 0.014])
    for i in range(int(22 * w / h)):
        px, py = r.uniform(0.04, 0.96) * w, r.uniform(0.06, 0.94) * h
        rad = r.uniform(2.5, 10) * m / S
        c = ICE if r.random() < 0.6 else WARM
        out += np.exp(-(np.hypot(x - px, y - py) / rad) ** 2)[..., None] * c * r.uniform(0.04, 0.14)
    return out


bg = space(S, S, 7)

# ---------------------------------------------------------------- the crystal ball
inside = np.clip(R - d + 0.5, 0, 1)
diag = (dx + dy) / (2 * R)                               # -1 at the top left, +1 at the bottom right
glass = np.array([0.12, 0.15, 0.21])[None, None, :] * (1 - (diag[..., None] + 1) / 2) \
        + np.array([0.026, 0.03, 0.045])[None, None, :] * ((diag[..., None] + 1) / 2)
body_a = 0.9 * inside
light = np.zeros((S, S, 3), np.float32)
lit = np.clip(0.3 + 0.7 * (-(dx + dy) / (1.4 * R) + 0.35), 0.15, 1)   # how much a cut faces the light (top left)
perp = (dx - dy) / (2 * R)
light += col(g(diag + 0.48, 0.13) * np.clip(1 - np.abs(perp) * 1.4, 0, 1) * inside * 0.06, ICE)
light += col(g(np.hypot(dx - 0.42 * R, dy - 0.42 * R), 0.5 * R) * inside * 0.09, WARM)
w_ice = np.clip(np.cos(th + 0.75 * np.pi), 0, 1) ** 3
w_warm = np.clip(np.cos(th - 0.25 * np.pi), 0, 1) ** 4
bev = 0.11 * R
edge = g(d - R + 1.6, 2.8)
inner = g(d - (R - bev), 2.0) * 0.55
thick = np.clip((d - (R - bev)) / bev, 0, 1) * inside
rimcol = col(0.34 + 1.3 * w_ice, ICE) + col(1.05 * w_warm, WARM)
light += rimcol * (edge + inner)[..., None]
light += rimcol * (thick ** 2 * 0.22)[..., None]

post = []   # (mask, colour) laid over the toned picture: the light and the silver, solid

# ---------------------------------------------------------------- the screen, cut in clear glass
sw = SCREEN_W * R
sh = sw * 9 / 16
sx0, sx1 = cx - sw / 2, cx + sw / 2
sy0 = cy + SCREEN_Y * R - sh / 2
sy1 = sy0 + sh
sr = SCREEN_R * R
screen_sdf = box_sdf(sx0, sy0, sx1, sy1, sr)
screen = fill(screen_sdf)
# its face: deeper glass, a faint wash of the light from the lamps
glass = glass * (1 - 0.5 * screen[..., None])
light += col(screen * np.clip(1 - (yy - sy0) / sh, 0, 1) * 0.03, ICE)
# the cut's lit edge, brightest where it faces the light (top left), and its shadow just outside
light += col(g(screen_sdf, 1.5) * (0.25 + 0.6 * lit), ICE)
light += col(g(screen_sdf + 4.5, 1.6) * 0.18 * lit, ICE)     # the bevel's other face, inside
glass = glass * (1 - 0.35 * g(screen_sdf - 3.0, 2.0)[..., None])

# ---------------------------------------------------------------- the lamps: Deco's light show, in the ice light
cols = len(LAMPS)
pad = 0.075 * sh
lamp = min((sw - 2 * pad) / (cols + (cols - 1) * LAMP_GAP), (sh - 2 * pad) / (ROWS + (ROWS - 1) * LAMP_GAP))
gap = lamp * LAMP_GAP
grid_w = cols * lamp + (cols - 1) * gap
grid_h = ROWS * lamp + (ROWS - 1) * gap
gx0 = cx - grid_w / 2
gy1 = sy0 + (sh + grid_h) / 2                       # the grid's foot
m_on = np.zeros((S, S), np.float32)
m_hot = np.zeros((S, S), np.float32)
m_off = np.zeros((S, S), np.float32)
for c, n in enumerate(LAMPS):
    for r in range(ROWS):
        x0 = gx0 + c * (lamp + gap)
        y1 = gy1 - r * (lamp + gap)
        cell = fill(box_sdf(x0, y1 - lamp, x0 + lamp, y1, lamp * 0.22))
        if r < n:
            m_on = np.maximum(m_on, cell)
            if r == n - 1:
                m_hot = np.maximum(m_hot, cell * (1.0 if n == max(LAMPS) else 0.55))
        else:
            m_off = np.maximum(m_off, cell)
light += col(m_off * 0.05, KEY)                      # the dark lamps: just there
tt = np.clip((yy - (gy1 - grid_h)) / grid_h, 0, 1)
lamp_col = KEY[None, None, :] * (1 - 0.25 * tt[..., None]) + KEY_DEEP[None, None, :] * (0.25 * tt[..., None])
lamp_col = lamp_col * (1 - m_hot[..., None]) + KEY_HOT[None, None, :] * m_hot[..., None]
post.append((m_on, lamp_col))
light += blur(col(m_on, KEY), 10) * 0.45 + blur(col(m_on, KEY_DEEP), 26) * 0.35 + blur(col(m_hot, KEY_HOT), 8) * 0.5

# ---------------------------------------------------------------- the stand, in polished silver, a shadow under it
nw, nh = NECK[0] * R, NECK[1] * R
fw, fh = FOOT[0] * R, FOOT[1] * R
neck = fill(box_sdf(cx - nw / 2, sy1 - 2, cx + nw / 2, sy1 + nh + 2, 2))
foot = fill(box_sdf(cx - fw / 2, sy1 + nh, cx + fw / 2, sy1 + nh + fh, fh / 2))
stand = np.maximum(neck * (1 - screen), foot)
shadow = blur(np.roll(np.maximum(stand, screen * 0.6), 6, axis=0), 5) * 0.6
glass = glass * (1 - shadow[..., None] * inside[..., None] * (1 - screen[..., None]))
hl = g(np.hypot(xx - (cx - 0.25 * fw), yy - (sy1 + nh + fh * 0.3)), 0.18 * fw) * foot
post.append((stand, np.clip(chrome((yy - (sy1 + nh * 0.2)) / (nh + fh)) + hl[..., None] * 0.25, 0, 1)))


# ---------------------------------------------------------------- the glints, as Worldly's
def star(x0, y0, core, halo, spikes_h, spikes_v, tint, halo_col, strength):
    out = np.zeros((S, S, 3), np.float32)
    rr = np.hypot(xx - x0, yy - y0)
    out += col(g(rr, core) * 2.2 * strength, WHITE)
    out += col(g(rr, halo) * 0.55 * strength, halo_col)
    out += col(g(rr, halo * 3.4) * 0.12 * strength, halo_col)
    ax, ay = np.abs(xx - x0), np.abs(yy - y0)
    out += col(g(yy - y0, 1.6) * np.exp(-ax / spikes_h) * 0.9 * strength, tint)
    out += col(g(xx - x0, 1.4) * np.exp(-ay / spikes_v) * 0.6 * strength, halo_col)
    return out


k = 0.7071
ix, iy = cx - R * k, cy - R * k
wx, wy = cx + R * k, cy + R * k
light += star(ix, iy, 6, 28, 270, 55, STREAK, ICE, 1.0)
light += col(g(yy - iy, 2.2) * np.exp(-np.abs(xx - ix) / 640) * 0.22, STREAK)   # the anamorphic streak
light += star(wx, wy, 6, 26, 180, 42, WARM, WARM, 0.85)
light += col(g(np.hypot(xx - wx, yy - wy) - 58, 13) * 0.07, HAL)                 # halation round the warm one
light += col(g(np.hypot(xx - wx, yy - wy), 95) * 0.08, WARM)

# bloom: the brightest light spreads a little into the haze
lum = light.max(axis=2)
light += blur(light * np.clip(lum - 0.6, 0, None)[..., None], 18) * 0.6


# ---------------------------------------------------------------- the two layers
def tone(x):
    return 1 - np.exp(-1.3 * x)


grain = rng.normal(0, 1, (S, S)).astype(np.float32)
bg_t = tone(bg) + grain[..., None] * 0.011
fg_p = glass * body_a[..., None] + light                     # premultiplied light over the glass
fg_p = tone(fg_p) + grain[..., None] * 0.008 * inside[..., None]
fg_a = np.clip(body_a + (1 - body_a) * np.clip(tone(light).max(axis=2), 0, 1), 0, 1)
for m, c in post:                                            # the solid light and silver, over the ball
    fg_p = fg_p * (1 - m[..., None]) + c * m[..., None]
    fg_a = fg_a * (1 - m) + m


def chroma(img, amt=0.0022):
    """A touch of colour fringe: red a hair outward, blue a hair inward, from the centre."""
    out = img.copy()
    for ch, s in ((0, 1 + amt), (2, 1 - amt)):
        sx = np.clip(cx + (xx - cx) / s - 0.5, 0, S - 1.001)
        sy = np.clip(cy + (yy - cy) / s - 0.5, 0, S - 1.001)
        x0, y0 = sx.astype(int), sy.astype(int)
        fx, fy = sx - x0, sy - y0
        a = img[..., ch]
        out[..., ch] = (a[y0, x0] * (1 - fx) * (1 - fy) + a[y0, x0 + 1] * fx * (1 - fy)
                        + a[y0 + 1, x0] * (1 - fx) * fy + a[y0 + 1, x0 + 1] * fx * fy)
    return out


fg_p = chroma(fg_p)
comp = bg_t * (1 - fg_a[..., None]) + fg_p


def img(a):
    return Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8))


fg_c = np.where(fg_a[..., None] > 1e-4, fg_p / np.maximum(fg_a[..., None], 1e-4), 0)
fg_img = Image.fromarray((np.clip(np.dstack([np.clip(fg_c, 0, 1), fg_a]), 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA')
bg_img, comp_img = img(bg_t), img(comp)

# ---------------------------------------------------------------- Android: the adaptive icon's layers
for name, f in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
    n = int(round(108 * f))
    folder = os.path.join(RES, 'mipmap-' + name)
    os.makedirs(folder, exist_ok=True)
    for old in os.listdir(folder):
        if old.startswith('ic_launcher'):
            os.remove(os.path.join(folder, old))
    bg_img.resize((n, n), Image.LANCZOS).save(os.path.join(folder, 'ic_launcher_background.webp'), lossless=True, method=6)  # keeps the grain
    fg_img.resize((n, n), Image.LANCZOS).save(os.path.join(folder, 'ic_launcher_foreground.webp'), quality=94, method=6)

with open(os.path.join(RES, 'mipmap-anydpi/ic_launcher.xml'), 'w') as f:
    f.write('''<?xml version="1.0" encoding="utf-8"?>
<!-- Deco's icon (Nova; drawn by assets/make_icon.py): the crystal ball on deep space with a TV in it, and its
     silhouette for themed icons. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
''')


# ---------------------------------------------------------------- the themed icon: the ball, the screen, its lamps, the stand
def monochrome():
    u = 108 / S                                   # dp per pixel
    fmt = lambda v: ('%.2f' % v).rstrip('0').rstrip('.')

    def circle(x, y, r):
        return 'M%s,%sa%s,%s 0,1 1,%s,0a%s,%s 0,1 1,%s,0z' % (fmt(x - r), fmt(y), fmt(r), fmt(r), fmt(2 * r), fmt(r), fmt(r), fmt(-2 * r))

    def rrect(x0, y0, x1, y1, r):
        x0, y0, x1, y1, r = (v * u for v in (x0, y0, x1, y1, r))
        return ('M%s,%sH%sA%s,%s 0 0 1 %s,%sV%sA%s,%s 0 0 1 %s,%sH%sA%s,%s 0 0 1 %s,%sV%sA%s,%s 0 0 1 %s,%sz' % (
            fmt(x0 + r), fmt(y0), fmt(x1 - r), fmt(r), fmt(r), fmt(x1), fmt(y0 + r), fmt(y1 - r), fmt(r), fmt(r),
            fmt(x1 - r), fmt(y1), fmt(x0 + r), fmt(r), fmt(r), fmt(x0), fmt(y1 - r), fmt(y0 + r), fmt(r), fmt(r),
            fmt(x0 + r), fmt(y0)))

    lamps = ''
    for c, n in enumerate(LAMPS):
        for r in range(n):
            x0 = gx0 + c * (lamp + gap)
            y1 = gy1 - r * (lamp + gap)
            lamps += rrect(x0, y1 - lamp, x0 + lamp, y1, lamp * 0.22)
    stand = rrect(cx - nw / 2, sy1, cx + nw / 2, sy1 + nh + 1, 0.5) + rrect(cx - fw / 2, sy1 + nh, cx + fw / 2, sy1 + nh + fh, fh / 2)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- The themed-icon silhouette (generated by assets/make_icon.py): the ball, the screen's outline with its lit lamps,
     and the stand -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#00000000" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.6"
        android:pathData="{circle(54, 54, R * u - 1.0)}" />
    <path android:fillColor="#00000000" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.3"
        android:pathData="{rrect(sx0, sy0, sx1, sy1, sr)}" />
    <path android:fillColor="#FFFFFFFF" android:pathData="{lamps}{stand}" />
</vector>
'''


with open(os.path.join(RES, 'drawable/ic_launcher_monochrome.xml'), 'w') as f:
    f.write(monochrome())


# ---------------------------------------------------------------- the TV banner: the ball and the name in silver
def banner(w, h):
    back = tone(space(w, h, 11)) + np.random.default_rng(3).normal(0, 1, (h, w, 1)).astype(np.float32) * 0.011
    out = img(back).convert('RGBA')
    # the ball: the icon's foreground, cropped to the ball and its glints, on the left
    ball = int(round(h * 0.80 * S / (2 * R)))                  # the layer's size that makes the ball 80% of the height
    layer = fg_img.resize((ball, ball), Image.LANCZOS)
    over = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    over.paste(layer, (int(round(h * 0.52 - ball / 2)), int(round(h / 2 - ball / 2))))
    out.alpha_composite(over)
    # the name, in Futura Bold spaced capitals, polished silver, as wide as there's room for right of the ball; under
    # it what it is, in ice, spaced out to the same width
    x0, x1 = h * 1.04, w - h * 0.1
    size = h * 0.3
    while width('DECO', FONT, size, 0.2) > x1 - x0:
        size *= 0.97
    name_w = width('DECO', FONT, size, 0.2)
    draw_text(out, 'DECO', FONT, size, x0, h * 0.56, 0.2, silver=True)
    small = size * 0.3
    gap = (name_w - width('LAUNCHER', FONT, small, 0)) / (len('LAUNCHER') - 1) / small
    draw_text(out, 'LAUNCHER', FONT, small, x0 + size * 0.02, h * 0.56 + size * 0.5, gap, colour=(0x8F, 0xCB, 0xFF))
    return out.convert('RGB')


def width(text, font_path, size, spacing):
    """How wide spaced capitals are, from the first letter's left to the last one's right."""
    font = ImageFont.truetype(font_path, int(round(size)))
    return sum(font.getlength(ch) for ch in text) + spacing * size * (len(text) - 1)


def draw_text(canvas, text, font_path, size, x, baseline, spacing, silver=False, colour=(255, 255, 255)):
    """Spaced capitals with their baseline at `baseline`; in Nova's silver (white to a cool grey down the letters)."""
    font = ImageFont.truetype(font_path, int(round(size)))
    w, h = canvas.size
    mask = Image.new('L', (w, h), 0)
    dr = ImageDraw.Draw(mask)
    ascent = font.getmetrics()[0]
    pen = x
    for ch in text:
        dr.text((pen, baseline - ascent), ch, font=font, fill=255)
        pen += font.getlength(ch) + spacing * size
    cap = font.getbbox('H')
    top = baseline - ascent + cap[1]
    if silver:
        t = np.clip((np.arange(h, dtype=np.float32) - top) / max(1, baseline - top), 0, 1)
        rows = chrome(t[:, None])[:, 0, :]
        fill_img = Image.fromarray((np.repeat(rows[:, None, :], w, axis=1) * 255 + 0.5).astype(np.uint8), 'RGB')
    else:
        fill_img = Image.new('RGB', (w, h), colour)
    canvas.paste(fill_img, (0, 0), mask)


for folder, (w, h) in {'drawable-xhdpi': (320, 180), 'drawable-xxxhdpi': (640, 360)}.items():
    os.makedirs(os.path.join(RES, folder), exist_ok=True)
    big = banner(w * 2, h * 2).resize((w, h), Image.LANCZOS)
    big.save(os.path.join(RES, folder, 'banner.webp'), quality=94, method=6)

# ---------------------------------------------------------------- the README's icon
inset = int(round(S * 18 / 108))
os.makedirs(os.path.join(ROOT, 'docs'), exist_ok=True)
m = Image.new('L', (S * 2, S * 2), 0)
ImageDraw.Draw(m).rounded_rectangle((inset * 2, inset * 2, (S - inset) * 2, (S - inset) * 2), radius=int((S - 2 * inset) * 2 * 0.22), fill=255)
docs = Image.new('RGBA', (S, S), (0, 0, 0, 0))
docs.paste(comp_img, (0, 0), m.resize((S, S), Image.LANCZOS))
docs.crop((inset, inset, S - inset, S - inset)).resize((512, 512), Image.LANCZOS).save(os.path.join(ROOT, 'docs/icon.png'), optimize=True)

# ---------------------------------------------------------------- a preview, if asked
if len(sys.argv) > 1:
    P = 512
    c = comp_img.resize((P, P), Image.LANCZOS)
    tiles = []
    for shape in ('circle', 'squircle', 'rounded'):
        m = Image.new('L', (P * 4, P * 4), 0)
        dr = ImageDraw.Draw(m)
        inset4 = int(P * 4 * 18 / 108)
        box = (inset4, inset4, P * 4 - inset4, P * 4 - inset4)
        if shape == 'circle':
            dr.ellipse(box, fill=255)
        elif shape == 'squircle':
            dr.rounded_rectangle(box, radius=int((box[2] - box[0]) * 0.36), fill=255)
        else:
            dr.rounded_rectangle(box, radius=int((box[2] - box[0]) * 0.18), fill=255)
        m = m.resize((P, P), Image.LANCZOS)
        t = Image.new('RGB', (P, P), (236, 236, 238))
        t.paste(c, (0, 0), m)
        tiles.append(t)
    small = [comp_img.crop((inset,) * 2 + (S - inset,) * 2).resize((s, s), Image.LANCZOS) for s in (48, 72, 96, 144)]
    ban = banner(640, 360)
    sheet = Image.new('RGB', (P * 3 + 40, P + 200 + 380), (236, 236, 238))
    for i, t in enumerate(tiles):
        sheet.paste(t, (i * (P + 20), 0))
    x = 20
    for s in small:
        sheet.paste(s, (x, P + 20))
        x += s.width + 30
    sheet.paste(ban, (20, P + 200))
    sheet.paste(ban.resize((320, 180), Image.LANCZOS), (700, P + 200))
    sheet.save(sys.argv[1])
print('ok')
