from sculpt import *
from sculpt import _hash


def _r(i, s=9): return _hash(np.asarray(i), np.asarray(i) * 0, np.asarray(i) * 0, s)
def bx(x0, x1, y0, y1): return np.array([(x0, y1), (x1, y1), (x1, y0), (x0, y0)], float)


def make():
    """The ship that comes back. Everything in it is wood that rotted long ago, so it is full of holes and still sails."""
    b = Beast('fantasma', density=7, atlas=2048, reach=8)
    b.bone('root', None, (0, 0, 0)); b.bone('ship', 'root', (0, 0, 0))
    for n, z, y in (('main', -3, 6), ('fore', 13, 7), ('miz', -19, 12)):
        b.bone(n, 'ship', (0, y, z)); b.bone(n + '_s', n, (0, y + 22, z)); b.bone(n + '_t', n + '_s', (0, y + 14, z))
    b.bone('lamp0', 'ship', (0, 18.4, -28.4)); b.bone('lamp1', 'ship', (2.6, 12.6, -3.0)); b.bone('lamp2', 'ship', (0, 15.2, 19.5)); b.bone('wheel', 'ship', (0, 14.2, -15.4))
    for i in range(4):
        b.bone(f'chain{i}', 'ship', ((-1) ** i * (6.2 + .4 * (i // 2)), 6.4, 14 - 12 * i)); b.bone(f'chain{i}b', f'chain{i}', ((-1) ** i * (6.8 + .4 * (i // 2)), 1.6, 14 - 12 * i))

    def plank(k, holes=.0, trim=True):
        p = k.p
        g = fbm(p * np.array([1.2, 1.2, .22]), .9, 6, 4)
        row = p[..., 1] / 1.05
        seam = np.abs((row % 1) - .5) > .43
        joint = np.abs(((p[..., 2] / 6 + _r(np.floor(row))) % 1) - .5) > .487
        c = ramp(.50 + .55 * (g - .5) + .30 * (_r(np.floor(row)) - .5) + .12 * (k.r - .5), ['#1c2624', '#3c4c48', '#64766f', '#94a69c', '#c8d6cc'], 9)
        c = mix(c, c * .3, seam | joint)
        weed = fbm(p * np.array([1, .5, 1]), .45, 12, 4)
        c = mix(c, ramp(.3 + .8 * (k.r - .3), ['#1a3a34', '#2e6a5a', '#5aa88c'], 4), (weed > .63) & (p[..., 1] < 6))
        if trim:
            band = (np.abs(p[..., 1] - 5.0) < .34) | (np.abs(p[..., 1] - 6.9) < .22)
            c = mix(c, ramp(.6 + .4 * (g - .5), ['#5a4a20', '#b09a50', '#efe0a0'], 4), band)
        al = np.ones(k.ao.shape)
        if holes:
            # whole planks gone, never the seams next to the keel
            sec = np.floor(p[..., 2] / 2.6 + 2.7 * _r(np.floor(row), 3))
            gone = _hash(np.floor(row).astype(int), sec.astype(int), np.zeros(sec.shape, int), 21) < holes * smooth(.35, .6, fbm(p, .09, 40, 2)) * 1.6
            ragged = fbm(p, 1.7, 8, 2) < .62
            al = np.where(gone & ragged & (p[..., 1] > -3.6) & (p[..., 1] < 6.4), 0., 1.)
        return c, np.zeros(k.p.shape), al
    st = [(27, .7, 4.5, 11.8), (22, 3.3, -2.2, 10.6), (15, 5.7, -4.6, 9.0), (6, 6.8, -5.2, 8.0), (-4, 7.0, -5.2, 7.7), (-14, 6.7, -4.8, 8.0), (-21, 6.0, -3.2, 8.8), (-26, 5.0, -.6, 9.8)]
    for q in (1, -1):
        rs = []
        for z, w, keel, rail in st:
            h = rail - keel
            P = [(w * .98, h), (w * 1.05, h * .70), (w * 1.02, h * .42), (w * .74, h * .16), (w * .16, 0), (0, h * .02), (w * .52, h * .19), (w * .86, h * .44), (w * .90, h * .70), (w * .84, h)]
            P = np.array([[x * q, y] for x, y in P])
            rs.append(Ring((0, keel, z), P if q > 0 else P[::-1], 'ship', t=(0, 0, 1)))
        b.tube('hull', rs, lambda k: plank(k, .5), flags=ARMOR, share='hull')
    deck = lambda k: plank(k, 0, False)
    D = 6.1
    b.tube('deck', [Ring((0, D, z), np.array([(0, .3), (w * .93, .3), (w * .93, -.3), (0, -.3), (-w * .93, -.3), (-w * .93, .3)]), 'ship', t=(0, 0, 1)) for z, w, keel, rail in st[1:]], deck, flags=ARMOR)
    b.tube('deck', [Ring((0, 9.1, z), np.array([(0, .3), (w * .93, .3), (w * .93, -.3), (0, -.3), (-w * .93, -.3), (-w * .93, .3)]), 'ship', t=(0, 0, 1)) for z, w in ((26, 1.4), (22, 3.4), (15, 5.5))], deck, flags=ARMOR)
    b.tube('cabin', [Ring((0, 0, 15.1), bx(-5.2, 5.2, 6, 9.0), 'ship', t=(0, 0, 1)), Ring((0, 0, 14.5), bx(-5.2, 5.2, 6, 9.0), 'ship', t=(0, 0, 1))], deck, flags=ARMOR, hard=True)

    # the captain's cabin, with a light in the windows that nobody lit
    def castle(k):
        c, e, al = plank(k, 0, False)
        u, v, z = k.p[..., 0], k.p[..., 1], k.p[..., 2]
        back = k.n[..., 2] < -.7
        side = np.abs(k.n[..., 0]) > .7
        a = np.where(back, u, z)
        win = (back | side) & (np.abs(((a / 2.6) % 1) - .5) < .30) & (v > 8.4) & (v < 11.2)
        top = v > 10.6
        arch = win & ~(top & (np.abs(((a / 2.6) % 1) - .5) > .30 - .22 * np.clip((v - 10.6) / .6, 0, 1)))
        mull = arch & ((np.abs(((a / 2.6) % 1) - .5) < .035) | (np.abs(((v - 8.4) / 1.4) % 1 - .5) < .05))
        glass = ramp(.4 + .6 * fbm(k.p, .8, 3, 3), ['#1fae9a', '#7ff0d8', '#e8fff6'], 5)
        c = np.where((arch & ~mull)[..., None], glass, c)
        e = np.where((arch & ~mull)[..., None], glass * .85, 0)
        gold = (np.abs(v - 7.7) < .2) | (np.abs(v - 11.8) < .22)
        c = mix(c, rgb('#d8c070'), gold)
        return c, e, al
    b.tube('cabin', [Ring((0, 0, -12.8), bx(-6.2, 6.2, 6.0, 12.2), 'ship', t=(0, 0, 1)), Ring((0, 0, -20), bx(-6.4, 6.4, 6.0, 12.6), 'ship', t=(0, 0, 1)), Ring((0, 0, -27.6), bx(-5.6, 5.6, 5.4, 13.4), 'ship', t=(0, 0, 1))], castle, flags=ARMOR, hard=True)
    b.tube('cabin', [Ring((0, 6.6, -27.66), np.array([(0, .16), (5.35, .16), (5.35, -.16), (0, -.16), (-5.35, -.16), (-5.35, .16)]), 'ship', up=(0, 0, 1), t=(0, 1, 0)), Ring((0, 13.2, -27.72), np.array([(0, .16), (5.5, .16), (5.5, -.16), (0, -.16), (-5.5, -.16), (-5.5, .16)]), 'ship', up=(0, 0, 1), t=(0, 1, 0))], castle, hard=True, density=8)
    b.tube('cabin', [Ring((-3.2, 0, -12.75), bx(-1.1, 1.1, 6.2, 10.4), 'ship', t=(0, 0, 1)), Ring((-3.2, 0, -12.45), bx(-1.1, 1.1, 6.2, 10.4), 'ship', t=(0, 0, 1))], lambda k: ramp(.4 + .5 * k.r, ['#2a3c3a', '#4e6c66', '#8ab0a4'], 5), hard=True)
    # stairs: ramps with treads painted on
    step = lambda k: (mix(plank(k, 0, False)[0], rgb('#22302c'), ((k.p[..., 1] * 2) % 1) < .22))
    b.tube('stairs', [Ring((4.4, 6.2, -4.2), bx(-1.5, 1.5, -.5, .1), 'ship', t=(0, 0, 1)), Ring((4.4, 12.1, -12.6), bx(-1.5, 1.5, -.5, .1), 'ship', t=(0, 0, 1))], step, flags=ARMOR, hard=True)
    b.tube('stairs', [Ring((-3.4, 6.2, 10.4), bx(-1.5, 1.5, -.5, .1), 'ship', t=(0, 0, 1)), Ring((-3.4, 9.3, 14.8), bx(-1.5, 1.5, -.5, .1), 'ship', t=(0, 0, 1))], step, flags=ARMOR, hard=True)
    rail = lambda k: ramp(.55 + .5 * (fbm(k.p, 1.4, 5, 3) - .5), ['#34443f', '#6c8078', '#b4c6ba'], 6)
    for q in (1, -1):
        for a, e in (((5.9 * q, 13.5, -13.2), (6.1 * q, 13.9, -20)), ((6.1 * q, 13.9, -20), (5.4 * q, 14.7, -27.2))):
            b.tube('rail', [Ring(a, ellipse(.2, .2, n=5), 'ship'), Ring(e, ellipse(.2, .2, n=5), 'ship')], rail, share='rail')
        for z in (-13.4, -16.8, -20.2, -23.6, -27):
            y0 = 12.2 + (-12.8 - z) * .08
            b.tube('rail', [Ring((5.9 * q, y0, z), ellipse(.16, .16, n=4), 'ship', up=(0, 0, 1)), Ring((5.9 * q, y0 + 1.5, z), ellipse(.13, .13, n=4), 'ship', up=(0, 0, 1))], rail, share='post')

    spar = lambda k: ramp(.5 + .7 * (fbm(k.p * np.array([1, .3, 1]), .8, 4, 4) - .5), ['#24302c', '#4a5c55', '#82968c', '#b8cabe'], 7)
    b.tube('mast', [Ring((0, 9, 24), ellipse(.7, .7, n=8), 'ship'), Ring((0, 16, 39), ellipse(.32, .32, n=8), 'ship')], spar)

    def rag(seed, emblem=False):
        def paint(k):
            p = k.p
            n = fbm(p, .35, seed, 4)
            c = ramp(.55 + .6 * (n - .5) + .12 * np.sin(p[..., 0] * 1.4) + .1 * (k.r - .5), ['#38484a', '#76898a', '#b4c6c2', '#ecf6ee'], 8)
            x, y = p[..., 0], p[..., 1]
            edge = 1 - k.s
            tear = fbm(p * np.array([1.6, .35, 1]), .55, seed + 3, 3)
            hole = fbm(p, .42, seed + 9, 3)
            al = np.where((tear < .30 + .34 * smooth(.42, 0, edge)) | (hole > .66), 0., 1.)
            if emblem:
                cx, cy = x, y - emblem
                d = np.hypot(cx, cy * 1.1)
                skull = (d < 2.6) | ((np.abs(cx) < 1.5) & (cy < -1.6) & (cy > -3.9))
                hol = (np.hypot(np.abs(cx) - 1.05, cy + .1) < .72) | ((np.abs(cx) < .32) & (np.abs(cy + 1.5) < .5)) | ((cy < -2.6) & (np.abs((cx * 1.6) % 1 - .5) < .12))
                c = mix(c, rgb('#0c1614'), skull & ~hol)
                al = np.where(skull & ~hol, 1., al)
            return c, np.zeros(p.shape), al
        return paint
    for name, z, y0, top, sails in (('main', -3, 5.5, 41, ((35, 7.5, 9), (24, 10, 11))), ('fore', 13, 5.5, 35, ((30, 6.6, 8), (20.5, 8.6, 9))), ('miz', -19, 11.5, 34, ((29, 6.2, 9.5),))):
        b.tube('mast', [Ring((0, y0, z), ellipse(.95, .95, n=8), name, up=(0, 0, 1)), Ring((0, (y0 + top) * .5, z - .4), ellipse(.75, .75, n=8), name, up=(0, 0, 1)), Ring((.2, top, z - 1.0), ellipse(.35, .35, n=8), name, up=(0, 0, 1))], spar)
        for i, (y, w, h) in enumerate(sails):
            b.tube('mast', [Ring((-w - .8, y - .3, z + .9), ellipse(.24, .24, n=6), name, t=(1, 0, 0)), Ring((0, y, z + 1.0), ellipse(.42, .42, n=6), name, t=(1, 0, 0)), Ring((w + .8, y + .3, z + .9), ellipse(.24, .24, n=6), name, t=(1, 0, 0))], spar, share='yard')
            belly = [(-.2, 1.0, 1.2), (h * .33, 1.03, 2.9), (h * .68, 1.05, 3.0), (h, .98, 1.6)]
            rs = [Ring((0, y - dy, z + dz), ellipse(w * k, .10, n=12, power=3.4), name, up=(0, 0, 1), t=(0, -1, 0), bone2=name + ('_t' if i or name == 'miz' else '_s'), w=1 - j / 3 * .85) for j, (dy, k, dz) in enumerate(belly)]
            b.tube('sail', rs, rag(11 + i * 5 + int(z) % 7, (y - h * .45) if name == 'main' and i else False), density=6)
    b.tube('flag', blade([(.1, 40.6, -4.4), (.2, 40.0, -7.4), (-.1, 39.6, -10.4), (.2, 39.0, -13)], [1.5, 1.4, 1.2, .3], [.07, .07, .06, .03], 'main_s', up=(1, 0, 0), n=6), rag(77))
    b.tube('sail', [Ring((0, 15.4, 38), ellipse(.12, .2, n=6), 'fore', t=(0, 1, -1.3)), Ring((0, 20, 27), ellipse(.10, 4.2, n=6), 'fore', t=(0, 1, -1.3)), Ring((0, 30, 14.6), ellipse(.10, .4, n=6), 'fore', t=(0, 1, -1.3))], rag(51), density=6)

    # ------------------------------------------------ lamps: what keeps it here
    def flame(k):
        c = ramp(.35 + .65 * k.s, ['#0fb39a', '#5dffe0', '#ffffff'], 5)
        return c, c * .95
    cage = lambda k: ramp(.45 + .4 * k.n[..., 1] + .2 * (k.r - .5), ['#121a1a', '#3a4a48', '#8a9c96'], 5)
    for i, (x, y, z, s) in enumerate(((0, 16.6, -28.4, 1.35), (2.6, 11.2, -3.0, 1.0), (0, 13.8, 19.5, 1.0))):
        cut = b.cut()
        L = f'lamp{i}'
        b.ball(L, (x, y, z), .92 * s, L, flame, n=8, m=6, cut=cut, share='flame', flags=WEAK, up=(0, 0, 1), to=(0, 1, 0))
        for a in range(4):
            u, v = math.cos(a * math.pi / 2 + .785) * 1.05 * s, math.sin(a * math.pi / 2 + .785) * 1.05 * s
            b.tube(L, [Ring((x + u, y - 1.1 * s, z + v), ellipse(.13, .13, n=4), L, up=(0, 0, 1)), Ring((x + u, y + 1.1 * s, z + v), ellipse(.13, .13, n=4), L, up=(0, 0, 1))], cage, cut=cut, share='bar', flags=WEAK)
        b.tube(L, [Ring((x, y - 1.5 * s, z), ellipse(.7 * s, .7 * s, n=8), L, up=(0, 0, 1)), Ring((x, y - 1.05 * s, z), ellipse(1.35 * s, 1.35 * s, n=8), L, up=(0, 0, 1))], cage, cut=cut, share='base', flags=WEAK)
        b.tube(L, [Ring((x, y + 1.05 * s, z), ellipse(1.4 * s, 1.4 * s, n=8), L, up=(0, 0, 1)), Ring((x, y + 1.7 * s, z), ellipse(.5 * s, .5 * s, n=8), L, up=(0, 0, 1)), Ring((x, y + 2.0 * s, z), ellipse(.14, .14, n=8), L, up=(0, 0, 1))], cage, cut=cut, share='roof', flags=WEAK)
    b.tube('post', [Ring((0, 13, -27.3), ellipse(.3, .3, n=6), 'ship', up=(0, 0, 1)), Ring((0, 18.9, -27.6), ellipse(.22, .22, n=6), 'ship', up=(0, 0, 1)), Ring((0, 19.3, -28.5), ellipse(.18, .18, n=6), 'ship', up=(0, 0, 1))], cage, share='cage')
    b.tube('post', [Ring((0, 13.2, -2.6), ellipse(.2, .2, n=6), 'main'), Ring((2.8, 13.4, -3.0), ellipse(.16, .16, n=6), 'main')], cage, share='cage')
    b.tube('post', [Ring((-1.7, 9.2, 19.5), ellipse(.22, .22, n=6), 'ship', up=(0, 0, 1)), Ring((-1.5, 15.6, 19.5), ellipse(.2, .2, n=6), 'ship', up=(0, 0, 1))], cage, share='cage')
    b.tube('post', [Ring((1.7, 9.2, 19.5), ellipse(.22, .22, n=6), 'ship', up=(0, 0, 1)), Ring((1.5, 15.6, 19.5), ellipse(.2, .2, n=6), 'ship', up=(0, 0, 1))], cage, share='cage')
    b.tube('post', [Ring((-1.8, 15.7, 19.5), ellipse(.2, .2, n=6), 'ship'), Ring((1.8, 15.7, 19.5), ellipse(.2, .2, n=6), 'ship')], cage, share='cage')

    # the wheel turns by itself
    W = np.array([0, 14.2, -15.4])
    ring = [W + (1.25 * math.cos(a), 1.25 * math.sin(a), 0) for a in np.linspace(0, 2 * math.pi, 9)]
    for i in range(8):
        b.tube('wheel', [Ring(ring[i], ellipse(.14, .14, n=4), 'wheel', up=(0, 0, 1)), Ring(ring[i + 1], ellipse(.14, .14, n=4), 'wheel', up=(0, 0, 1))], rail, share='rim')
    for i in range(4):
        d = np.array([math.cos(i * math.pi / 4), math.sin(i * math.pi / 4), 0]) * 1.65
        b.tube('wheel', [Ring(W - d, ellipse(.09, .09, n=4), 'wheel', up=(0, 0, 1)), Ring(W + d, ellipse(.09, .09, n=4), 'wheel', up=(0, 0, 1))], rail, share='spoke')
    b.tube('post', [Ring((0, 12.3, -15.9), ellipse(.5, .35, n=6), 'ship', up=(0, 0, 1)), Ring((0, 14.4, -15.8), ellipse(.4, .3, n=6), 'ship', up=(0, 0, 1))], rail)

    # the figurehead: what is left of her
    bone = lambda k: ramp(.62 + .5 * (fbm(k.p, 1.3, 3) - .5), ['#5c706a', '#a8bcb2', '#e8f6ec'], 6)
    b.ball('figure', (0, 9.9, 29.6), 1.15, 'ship', lambda k: mix(bone(k), rgb('#06100e'), (np.hypot(np.abs(k.p[..., 0]) - .45, k.p[..., 1] - 10.05) < .3) & (k.p[..., 2] > 29.8)), n=10, m=8)
    b.tube('figure', [Ring((0, 9.2, 29.2), ellipse(.35, .35, n=6), 'ship', up=(0, 0, 1)), Ring((0, 6.6, 27.6), ellipse(.9, .7, n=6), 'ship', up=(0, 0, 1)), Ring((0, 3.2, 25.4), ellipse(.4, .4, n=6), 'ship', up=(0, 0, 1))], bone)
    for q in (1, -1):
        b.tube('figure', [Ring((.8 * q, 8.2, 28.4), ellipse(.24, .24, n=5), 'ship'), Ring((2.6 * q, 8.8, 30.4), ellipse(.2, .2, n=5), 'ship'), Ring((1.2 * q, 10.8, 32.8), ellipse(.12, .12, n=5), 'ship')], bone, share='arm')
        b.tube('figure', blade([(.8 * q, 8.0, 27.6), (4.4 * q, 11.4, 25.4), (6.2 * q, 10.0, 21.8), (6.6 * q, 7.6, 18.2)], [1.0, 1.9, 1.5, .3], [.16, .14, .1, .05], 'ship', up=(0, 1, 0), n=6), lambda k: (mix(bone(k), rgb('#3c504a'), np.abs((k.p[..., 2] * .9 + k.p[..., 1] * .5) % 1 - .5) < .1)), share='wing')
        iron = lambda k: ramp(.35 + .5 * (fbm(k.p, 1.2, 3, 3) - .5) + .35 * k.n[..., 1], ['#101616', '#2c3838', '#5a6a68', '#92a4a0'], 6)
        for z in (9, 2.5, -4, -10.5):
            w = float(np.interp(-z, [-15, -6, 4, 14], [5.8, 6.9, 7.1, 6.8]))
            b.tube('gun', [Ring(((w - .8) * q, 3.4, z), ellipse(.75, .75, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 1.4) * q, 3.5, z), ellipse(.62, .62, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 2.2) * q, 3.5, z), ellipse(.8, .8, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 2.5) * q, 3.5, z), ellipse(.4, .4, n=8), 'ship', t=(q, .03, 0))], iron, share='gun', flags=ARMOR)
    for i in range(4):
        q = (-1) ** i
        x, z = 6.6 + .4 * (i // 2), 14 - 12 * i
        b.tube('chain', [Ring((x * q, 6.6, z), ellipse(.2, .2, n=4), f'chain{i}', up=(0, 0, 1)), Ring(((x + .5) * q, 1.6, z), ellipse(.2, .2, n=4), f'chain{i}', up=(0, 0, 1), bone2=f'chain{i}b', w=.5), Ring(((x + .4) * q, -3, z), ellipse(.2, .2, n=4), f'chain{i}b', up=(0, 0, 1))], lambda k: (iron(k), np.zeros(k.p.shape), np.where(np.abs((k.l * 1.6) % 1 - .5) < .33, 1., 0.)), share='chain', density=9)

    def chest(k):
        c = plank(k, 0, False)[0]
        c = mix(c, rgb('#d8c070'), (np.minimum(k.s, 1 - k.s) < .1) | (np.abs(k.p[..., 1] - 14.05) < .1))
        return c, np.where(((np.abs(k.p[..., 1] - 14.05) < .05))[..., None], rgb('#7fffe0'), 0)
    b.tube('chest', [Ring((-1.3, 13.75, -24.6), bx(-.8, .8, -.8, .8), 'ship', t=(1, 0, 0)), Ring((1.3, 13.75, -24.6), bx(-.8, .8, -.8, .8), 'ship', t=(1, 0, 0))], chest, cut=b.cut(), hard=True, density=10)
    return b.build()


if __name__ == '__main__':
    make()
