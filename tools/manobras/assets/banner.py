"""Draws the Sable Seas banner of the Aeronautics tab and the plate of the hawsehole. Original art, made here from nothing but code.

Run from the root of the repository: python3 tools/manobras/assets/banner.py
"""
import json, math, os, random
from PIL import Image

OUT = 'src/main/resources/assets/sableseas/textures/'
W, H, FRAMES = 162, 18, 12
BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]
NIGHT, DUSK, ROSE, GOLD, PALE = (20, 34, 58), (52, 62, 104), (196, 104, 92), (240, 166, 92), (255, 220, 150)
DEEP, SEA, LIGHT, FOAM = (14, 44, 66), (28, 84, 108), (74, 148, 158), (226, 240, 232)
WOOD, WOOD2, WOOD3, SAIL, SAIL2, SAIL3 = (92, 54, 34), (62, 34, 24), (138, 86, 48), (250, 238, 208), (220, 196, 158), (184, 150, 122)


def step(stops, t, x, y):
    """Dithered ramp: a few flat colours, as in the banners beside it."""
    t = min(.9999, max(0, t)) * (len(stops) - 1)
    i = int(t)
    return stops[i + 1] if t - i > (BAYER[y % 4][x % 4] + .5) / 16 else stops[i]


def sail(px, x0, y0, w, h, belly=1):
    for j in range(h):
        inset = 0 if j < h - 1 else 1
        bulge = belly if 0 < j < h - 1 else 0
        for i in range(-inset * 0, w + bulge):
            c = SAIL if i > w * .45 else SAIL2 if i > 0 else SAIL3
            if j == h - 1:
                c = SAIL2 if i > w * .5 else SAIL3
            px(x0 + i, y0 + j, c)


def frame(f):
    im = Image.new('RGBA', (W, H))
    p = im.load()

    def px(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            p[x, y] = (*c, 255)
    a = 2 * math.pi * f / FRAMES
    bob = round(.9 * math.sin(a))
    sun = 143
    for y in range(H):
        for x in range(W):
            t = (x - 46) / 92 + (y - 6) * .012
            c = step([NIGHT, NIGHT, DUSK, ROSE, GOLD, PALE], t, x, y)
            if (x - sun) ** 2 + (y - 10) ** 2 < 26:
                c = (255, 240, 190)
            px(x, y, c)
    for x, y in ((9, 3), (22, 6), (35, 2), (48, 5), (57, 3), (15, 9)):
        px(x, y, (170, 186, 214) if (x + f) % 7 else (236, 240, 250))
    # Clouds that lie on the horizon.
    for cx, cy, w in ((88, 5, 11), (160, 4, 9), (124, 2, 7)):
        for i in range(-w, w + 1):
            for j in range(0, 2):
                if abs(i) + j * 4 < w - (i * 7 % 3):
                    px(cx + i, cy + 1 - j, (222, 134, 104) if j == 0 else (250, 190, 130))
    # The ship, bow to the right.
    sx, base = 104, 12 + bob
    for i in range(24):
        top = base - (2 if i < 5 else 0) - (1 if i > 19 else 0)
        low = base + 3 - (1 if i < 1 else 0) - (1 if i > 20 else 0) - (1 if i > 22 else 0)
        for y in range(top, low + 1):
            px(sx + i, y, WOOD3 if y == top else WOOD if (y - base) != 1 else WOOD2)
    for i in range(6):
        px(sx + 24 + i, base - 1 - i // 2, WOOD2)
    for i in (3, 7, 11, 15):
        px(sx + i + 2, base + 1, (255, 206, 110) if (i + f) % 5 else (255, 232, 170))
    for mx, top in ((6, 2), (15, 0)):
        for y in range(top + bob, base):
            px(sx + mx, y, WOOD2)
    sail(px, sx + 3, 3 + bob, 6, 3)
    sail(px, sx + 2, 7 + bob, 8, 4)
    sail(px, sx + 12, 1 + bob, 6, 3)
    sail(px, sx + 11, 5 + bob, 9, 5)
    for j in range(8):
        for i in range(j + 1):
            x, y = sx + 28 - (7 - j) - 0, 3 + bob + j
            if i <= j * .75:
                px(sx + 21 + i, y, SAIL2 if i else SAIL3)
    for i in range(3):
        px(sx + 15 - i, bob + (1 if (i + f // 3) % 2 and i else 0), (196, 58, 48))
    # Three rows of swell that run past at their own pace.
    for row, (y0, amp, wave, speed, c1, c2) in enumerate(((12, 1.0, 27, 1, SEA, LIGHT), (14, 1.0, 18, 2, SEA, LIGHT), (16, .9, 13.5, 3, DEEP, SEA))):
        for x in range(W):
            s = math.sin(2 * math.pi * (x / wave) + speed * a + row * 1.7)
            y = y0 - round(amp * s)
            fade = min(1, max(0, (x - 30) / 60))
            for yy in range(y, H):
                c = c1 if yy > y else c2
                if yy == y and s > .82:
                    c = FOAM if row else (214, 228, 214)
                if fade < 1:
                    c = tuple(round(NIGHT[k] * (1 - fade) * .9 + c[k] * fade) for k in range(3)) if BAYER[yy % 4][x % 4] / 16 >= fade or yy == y else c
                if row == 0 and sx - 1 < x < sx + 24 and yy < base + 3:
                    continue
                px(x, yy, c)
    # Light of the sun on the water.
    for y in range(12, H):
        for x in range(sun - 7, sun + 8):
            if (x * 5 + y * 3 + f * 2) % 7 == 0:
                px(x, y, (255, 214, 140))
    return im


def hawsehole():
    random.seed(7)
    im = Image.new('RGBA', (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            board = y // 4
            tone = (112 + board % 2 * 7, 82 + board % 2 * 5, 47 + board % 2 * 3)
            n = random.randint(-7, 7)
            if y % 4 == 3:
                n -= 26
            p[x, y] = tuple(max(0, c + n) for c in tone) + (255,)
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 6.4:
                lit = (7.5 - x) + (7.5 - y)
                c = (214, 164, 72) if lit > 2.5 else (178, 126, 52) if lit > -3 else (132, 88, 40)
                if r > 5.6 or 2.9 < r < 3.5:
                    c = (104, 68, 34)
                p[x, y] = (*c, 255)
            if 6 <= x < 10 and 6 <= y < 10:
                p[x, y] = (18, 14, 12, 255)
    for x, y in ((7, 2), (8, 13), (2, 8), (13, 7)):
        p[x, y] = (246, 214, 138, 255)
    return im


if __name__ == '__main__':
    os.makedirs(OUT + 'gui/sprites', exist_ok=True)
    strip = Image.new('RGBA', (W, H * FRAMES))
    for f in range(FRAMES):
        strip.paste(frame(f), (0, f * H))
    strip.save(OUT + 'gui/sprites/sable_seas_banner.png', optimize=True)
    json.dump({'animation': {'frametime': 3, 'height': H}}, open(OUT + 'gui/sprites/sable_seas_banner.png.mcmeta', 'w'), indent=2)
    hawsehole().save(OUT + 'block/hawsehole.png', optimize=True)
