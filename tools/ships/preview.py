"""Rascunho isométrico em cores chapadas, só para conferir a forma antes do jogo."""
from PIL import Image, ImageDraw

COLORS = [('stripped_dark_oak', (82, 58, 38)), ('dark_oak', (62, 41, 22)), ('stripped_spruce', (116, 90, 54)), ('spruce', (112, 82, 48)),
          ('cannon', (72, 74, 80)), ('yard', (120, 78, 44)), ('mast', (134, 92, 54)), ('ratlines', (170, 130, 80)), ('deck_wheel', (190, 140, 60)),
          ('rudder', (150, 100, 60)), ('glass', (180, 215, 230)), ('lantern', (250, 200, 90)), ('banner', (20, 20, 24)), ('bed', (170, 30, 30)),
          ('chest', (170, 120, 50)), ('barrel', (130, 95, 55)), ('cleat', (90, 60, 40)), ('pulley', (90, 60, 40)), ('powder', (200, 60, 50)),
          ('shot', (90, 90, 96)), ('keel', (90, 60, 40)), ('shaft', (150, 150, 140)), ('bearing', (150, 130, 110))]


def color(name):
    for key, c in COLORS:
        if key in name:
            return c
    return 200, 60, 200


def view(blocks, turn, level, scale=11):
    def rot(x, z):
        return {0: (x, z), 1: (-z, x), 2: (-x, -z), 3: (z, -x)}[turn]
    pts = []
    for (x, y, z), (name, _) in blocks.items():
        a, b = rot(x, z)
        pts.append((a + b + y, a, y, b, name))
    pts.sort()
    pos = [((a - b) * .87 * scale, (a + b) * .5 * scale - y * scale) for _, a, y, b, _ in pts]
    x0, y0 = min(p[0] for p in pos) - 2 * scale, min(p[1] for p in pos) - 2 * scale
    img = Image.new('RGB', (int(max(p[0] for p in pos) - x0 + 2 * scale), int(max(p[1] for p in pos) - y0 + 3 * scale)), (196, 214, 226))
    d = ImageDraw.Draw(img)
    for (_, a, y, b, name), (px, py) in zip(pts, pos):
        px, py, w, h = px - x0, py - y0, .87 * scale, .5 * scale
        thin = any(k in name for k in ('fence', 'mast', 'yard', 'cleat', 'pulley', 'lantern', 'ratlines', 'shaft', 'pane'))
        if thin:
            w, h = w * .5, h * .5
        c = color(name)
        if y + .5 < level:
            c = tuple(int(v * .6 + t * .4) for v, t in zip(c, (40, 90, 160)))
        dark = tuple(int(v * .62) for v in c)
        mid = tuple(int(v * .8) for v in c)
        d.polygon([(px, py - h), (px + w, py), (px, py + h), (px - w, py)], fill=tuple(min(255, int(v * 1.15)) for v in c))
        d.polygon([(px - w, py), (px, py + h), (px, py + h + scale), (px - w, py + scale)], fill=mid)
        d.polygon([(px + w, py), (px, py + h), (px, py + h + scale), (px + w, py + scale)], fill=dark)
    return img


def draw(blocks, path, level):
    shots = [view(blocks, t, level) for t in (0, 2)]
    sheet = Image.new('RGB', (sum(s.width for s in shots), max(s.height for s in shots)), (196, 214, 226))
    x = 0
    for s in shots:
        sheet.paste(s, (x, 0))
        x += s.width
    sheet.save(path)
