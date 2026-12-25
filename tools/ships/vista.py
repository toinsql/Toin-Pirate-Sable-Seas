"""Rascunho isométrico com sombra, meia altura de laje e pano das velas. Serve só para conferir a forma antes do jogo."""
from PIL import Image, ImageDraw

WOOD = {'dark_oak': (66, 43, 21), 'spruce': (115, 85, 49), 'oak': (162, 131, 79), 'birch': (196, 179, 123), 'jungle': (160, 115, 81), 'acacia': (168, 90, 50),
        'mangrove': (118, 54, 49), 'cherry': (226, 178, 172), 'bamboo': (194, 173, 80), 'crimson': (101, 49, 71), 'warped': (43, 105, 99)}
DYE = {'light_blue': (58, 175, 217), 'light_gray': (142, 142, 135), 'white': (234, 236, 237), 'orange': (241, 118, 20), 'magenta': (190, 69, 180), 'yellow': (249, 198, 40),
       'lime': (112, 185, 26), 'pink': (238, 141, 172), 'gray': (63, 68, 72), 'cyan': (21, 138, 145), 'purple': (122, 42, 173), 'blue': (53, 57, 157),
       'brown': (114, 72, 41), 'green': (85, 110, 27), 'red': (161, 39, 35), 'black': (22, 22, 27)}
OTHER = {'cannon': (62, 64, 70), 'yard': (120, 78, 44), 'mast': (134, 92, 54), 'ratlines': (170, 130, 80), 'deck_wheel': (200, 150, 60), 'rudder': (150, 100, 60),
         'glass': (180, 215, 230), 'soul': (90, 220, 220), 'lantern': (250, 200, 90), 'chest': (180, 130, 50), 'barrel': (130, 95, 55), 'cleat': (90, 60, 40),
         'pulley': (90, 60, 40), 'winch': (110, 80, 50), 'keel': (90, 60, 40), 'shaft': (150, 150, 140), 'bearing': (150, 130, 110), 'stone': (125, 125, 125),
         'bone': (225, 220, 195), 'campfire': (230, 120, 40), 'bell': (240, 200, 70), 'leaves': (55, 90, 45), 'glowstone': (250, 220, 130), 'iron': (215, 215, 215),
         'hay': (200, 170, 30), 'chain': (60, 66, 80), 'cobweb': (225, 228, 230), 'blackstone': (45, 40, 48), 'coal': (20, 20, 20), 'gold': (250, 210, 60),
         'sweep': (180, 130, 80), 'bowsprit': (134, 92, 54), 'stay': (134, 92, 54), 'beakhead': (150, 105, 60), 'cutwater': (110, 70, 40), 'ram': (90, 95, 105), 'figurehead': (220, 170, 60),
         'bilge_pump': (120, 125, 130), 'bollard': (80, 85, 90), 'binnacle': (200, 150, 60), 'davit': (120, 80, 45), 'crows_nest': (130, 90, 50), 'fender': (170, 140, 90), 'scupper': (110, 80, 50),
         'hawsehole': (90, 90, 95), 'ship_bell': (240, 200, 70), 'ship_lantern': (250, 200, 90),
         'andesite': (135, 136, 137), 'andesite_encased': (140, 130, 120), 'note_block': (100, 67, 50), 'jukebox': (110, 75, 55), 'snow': (248, 252, 252)}


def color(name):
    short = name.split(':')[1]
    for table in (OTHER, DYE, WOOD):
        for key, c in table.items():
            if short.startswith(key) or ('stripped_' + key) in short or table is OTHER and key in short:
                return tuple(min(255, int(v * 1.25)) for v in c) if 'stripped' in short else c
    return 200, 60, 200


def shapes(name, props):
    p = dict(props)
    s = name.split(':')[1]
    if 'slab' in s:
        return [(0, .5, 0, 1, 1, 1)] if p.get('type') == 'top' else [(0, 0, 0, 1, .5, 1)]
    if 'stairs' in s:
        low = (0, .5, 0, 1, 1, 1) if p.get('half') == 'top' else (0, 0, 0, 1, .5, 1)
        a, b = (0, .5) if p.get('half') == 'top' else (.5, 1)
        back = {'north': (0, a, 0, 1, b, .5), 'south': (0, a, .5, 1, b, 1), 'west': (0, a, 0, .5, b, 1), 'east': (.5, a, 0, 1, b, 1)}[p.get('facing', 'north')]
        return [low, back]
    if 'trapdoor' in s:
        if p.get('open') == 'true':
            return [{'north': (0, 0, .8, 1, 1, 1), 'south': (0, 0, 0, 1, 1, .2), 'west': (.8, 0, 0, 1, 1, 1), 'east': (0, 0, 0, .2, 1, 1)}[p.get('facing', 'north')]]
        return [(0, .8, 0, 1, 1, 1)] if p.get('half') == 'top' else [(0, 0, 0, 1, .2, 1)]
    if 'carpet' in s:
        return [(0, 0, 0, 1, .07, 1)]
    if any(k in s for k in ('fence', 'pane', 'bars', 'ratlines')):
        return [(.35, 0, .35, .65, 1, .65)]
    if any(k in s for k in ('mast', 'yard')):
        return [(.3, 0, .3, .7, 1, .7)] if 'mast' in s else [(0, .35, .35, 1, .65, .65)]
    if 'sweep' in s:
        return [(.25, 0, .25, .75, .6, .75), (1, -.8, .4, 3.6, -.6, .6) if p.get('facing') == 'east' else (-2.6, -.8, .4, 0, -.6, .6)]
    if 'cutwater' in s or 'ram' in s:
        return [(.3, .1, 0, .7, .9, 1)]
    if any(k in s for k in ('bowsprit', 'stay')):
        return [(.3, .3, 0, .7, .7, 1)]
    if 'beakhead' in s:
        return [(0, .8, 0, 1, 1, 1)]
    if any(k in s for k in ('bollard', 'binnacle', 'pump', 'fender', 'figurehead')):
        return [(.25, 0, .25, .75, .9, .75)]
    if any(k in s for k in ('cleat', 'pulley', 'lantern', 'chain', 'shaft', 'bell', 'head', 'skull', 'pot', 'candle', 'rod', 'button', 'torch')):
        return [(.3, .1, .3, .7, .7, .7)]
    if 'banner' in s:
        return [(.1, 0, .4, .9, 1.7, .6)]
    if 'campfire' in s:
        return [(0, 0, 0, 1, .45, 1)]
    return [(0, 0, 0, 1, 1, 1)]


def view(yard, turn, level, scale=12, cloth=True):
    def rot(x, z):
        return {0: (x, z), 1: (-z, x), 2: (-x, -z), 3: (z, -x)}[turn]
    boxes = []
    for (x, y, z), (name, props) in yard.blocks.items():
        for a, b, c, d, e, f in shapes(name, props):
            boxes.append((x + a, y + b, z + c, x + d, y + e, z + f, color(name)))
        tag = yard.data.get((x, y, z)) or {}
        if cloth and tag.get('Hung') and tag['Cut'] < 5:
            v = tag['Color']
            w, h = tag['Width'], tag['Height']
            for row in range(h * 2):
                boxes.append((x + .5 - w / 2, y + .3 - (row + 1) / 2, z + .3 - .25 * (1 - ((row - h) / h) ** 2), x + .5 + w / 2, y + .3 - row / 2, z + .5, (v >> 16 & 255, v >> 8 & 255, v & 255)))
    if cloth:
        from estaleiro import cloth as pano
        for (x, y, z), kind, w, h, rake, v in yard.sails:
            for a, b, c in pano(kind, w, h, rake, 20, 14):
                boxes.append((x + .3 + a, y + .3 + b, z + .3 + c, x + .7 + a, y + .7 + b, z + .7 + c, (v >> 16 & 255, v >> 8 & 255, v & 255)))
    faces = []
    for x0, y0, z0, x1, y1, z1, c in boxes:
        (a0, b0), (a1, b1) = rot(x0, z0), rot(x1, z1)
        a0, a1, b0, b1 = min(a0, a1), max(a0, a1), min(b0, b1), max(b0, b1)
        faces.append((a1 + b1 + y1 * 1.02 + (a0 + b0 + y0) * .98, a0, y0, b0, a1, y1, b1, c))
    faces.sort(key=lambda f: f[0])

    def pt(a, y, b):
        return (a - b) * .87 * scale, (a + b) * .5 * scale - y * scale
    pts = [pt(a, y, b) for _, a0, y0, b0, a1, y1, b1, _ in faces for a in (a0, a1) for y in (y0, y1) for b in (b0, b1)]
    ox, oy = min(p[0] for p in pts) - scale, min(p[1] for p in pts) - scale
    img = Image.new('RGB', (int(max(p[0] for p in pts) - ox + scale), int(max(p[1] for p in pts) - oy + scale)), (198, 216, 228))
    d = ImageDraw.Draw(img)
    for _, a0, y0, b0, a1, y1, b1, c in faces:
        if (y0 + y1) / 2 < level:
            c = tuple(int(v * .55 + t * .45) for v, t in zip(c, (40, 90, 160)))

        def q(*p):
            return [(x - ox, y - oy) for x, y in (pt(*k) for k in p)]
        d.polygon(q((a0, y1, b1), (a1, y1, b1), (a1, y0, b1), (a0, y0, b1)), fill=tuple(int(v * .82) for v in c))
        d.polygon(q((a1, y1, b0), (a1, y1, b1), (a1, y0, b1), (a1, y0, b0)), fill=tuple(int(v * .64) for v in c))
        d.polygon(q((a0, y1, b0), (a1, y1, b0), (a1, y1, b1), (a0, y1, b1)), fill=tuple(min(255, int(v * 1.08)) for v in c), outline=tuple(int(v * .9) for v in c))
    return img


def draw(yard, path, level, scale=12):
    shots = [view(yard, 0, level, scale), view(yard, 2, level, scale), view(yard, 0, level, scale, False)]
    sheet = Image.new('RGB', (sum(s.width for s in shots), max(s.height for s in shots)), (198, 216, 228))
    x = 0
    for s in shots:
        sheet.paste(s, (x, sheet.height - s.height))
        x += s.width
    sheet.save(path)
