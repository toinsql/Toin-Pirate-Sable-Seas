from sculpt import *


def box(w, h): return np.array([(0, h), (w, h), (w, 0), (w, -h), (0, -h), (-w, -h), (-w, 0), (-w, h)], float)


def make():
    """Bernardo, o Eremita: a hermit crab whose shell is a galleon that sank with all its guns loaded."""
    b = Beast('bernardo', density=6, atlas=2048, reach=9)
    b.bone('root', None, (0, 0, 0)); b.bone('ship', 'root', (0, 6, -8)); b.bone('head', 'root', (0, 1, 11)); b.bone('abd', 'root', (0, 2, -4)); b.bone('abd2', 'abd', (0, 4, -13))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('stalk_' + s, 'head', (2.2 * q, 3.4, 13.5)); b.bone('ant_' + s, 'head', (3.6 * q, 1.8, 14)); b.bone('ant2_' + s, 'ant_' + s, (7 * q, 6, 24))
        b.bone('arm_' + s, 'head', (6.4 * q, -.6, 11)); b.bone('elbow_' + s, 'arm_' + s, (13 * q, 2.4, 15)); b.bone('claw_' + s, 'elbow_' + s, (12.6 * q, 0, 23)); b.bone('nip_' + s, 'claw_' + s, (10.4 * q if q > 0 else 11 * q, 1.2, 27))
        for i in range(3):
            z = 7.4 - i * 4.6
            b.bone(f'leg{i}_{s}', 'root', (6.6 * q, -1, z)); b.bone(f'shin{i}_{s}', f'leg{i}_{s}', (16.5 * q, 5.6 - i * .6, z + 2.4 - i * 2.4)); b.bone(f'foot{i}_{s}', f'shin{i}_{s}', (22 * q, -6, z + 3.2 - i * 3.6))
    b.bone('mast', 'ship', (0, 17, -6)); b.bone('mast2', 'ship', (0, 17, -20)); b.bone('flag', 'mast', (0, 42, -6))
    red = ['#2a0a0c', '#5a1614', '#9a2c1e', '#d4562c', '#f49a4e', '#ffd89a']

    def crab(k):
        n = fbm(k.p, .5, 4, 5)
        d, e, w = cells(k.l * .8, k.arc * .8, 9)
        t = .46 + .7 * (n - .5) + .2 * k.n[..., 1] + .1 * (k.r - .5) + .12 * (d < .2)
        c = ramp(t, red, 10)
        c = mix(c, rgb('#ffe6b8'), (d < .16) & (w > .45))
        c = mix(c, ramp(.3, red, 0)[..., :] if False else rgb('#5a1614'), (k.s < .06) | (k.s > .95))
        return c
    cuts = [b.cut() for _ in range(12)]
    b.tube('thorax', along([(13, .6, 5.6, 3.6, 3.0, 2.3), (9, .8, 7.2, 4.8, 3.8, 2.3), (3, 1, 7.4, 5.2, 4.2, 2.3), (-3, 1.2, 6.4, 4.8, 4.0, 2.2)], [13, 10, 6.6, 3, -3], [('root', 60)], n=14), crab, cut=cuts[0], flags=ARMOR, ribs=dict(thick=.3, reach=.9))
    b.tube('head', along([(11, .8, 5.4, 3.4, 2.8, 2.3), (14, .8, 4.8, 2.8, 2.6, 2.3), (16.4, .4, 3.2, 1.6, 2.0, 2.2)], [11, 13, 15, 16.4], [('head', 60)], n=12), crab, cut=cuts[0])
    for q in (1, -1):
        for j in range(3):
            b.spike('mouth', ((1 + j * .9) * q, -.6, 16.0 - j * .5), ((.6 + j * .8) * q, -4.2 + j * .4, 17.4 - j * .4), .55, 'head', lambda k: ramp(.4 + .5 * k.s, red, 5), n=5, cut=cuts[0], share='mouth', up=(0, 0, 1), steps=2)

    def soft(k):
        n = fbm(k.p, .4, 6, 4)
        seg = np.abs(((k.l / 3.4) % 1) - .5) < .08
        c = ramp(.5 + .7 * (n - .5) + .1 * (k.r - .5), ['#7a3a4a', '#c07a7a', '#f0b8a0', '#ffe4cc'], 8)
        return mix(c, rgb('#a85a62'), seg)
    b.tube('belly', [Ring((0, 1, -2), ellipse(5.6, 4.4, 3.8, n=12), 'root', bone2='abd', w=.5), Ring((0, 2, -7), ellipse(6.2, 5.0, n=12), 'abd'), Ring((0, 3.6, -13), ellipse(5.4, 4.4, n=12), 'abd', bone2='abd2', w=.5), Ring((0, 6, -18.6), ellipse(4.0, 3.4, n=12), 'abd2'), Ring((0, 8.8, -22.4), ellipse(2.2, 1.9, n=12), 'abd2'), Ring((0, 10.4, -24), ellipse(.4, .4, n=12), 'abd2')], soft, cut=cuts[1], flags=WEAK, ribs=dict(thick=.3, ribs=False))
    for s, q in (('l', 1), ('r', -1)):
        b.tube('stalk', [Ring((2.2 * q, 3.0, 13.4), ellipse(.8, .8, n=8), 'stalk_' + s, up=(0, 0, 1)), Ring((3.0 * q, 7.6, 14.6), ellipse(.55, .55, n=8), 'stalk_' + s, up=(0, 0, 1))], crab, cut=cuts[0], share='stalk')
        b.ball('eye', (3.1 * q, 8.8, 14.9), 1.35, 'stalk_' + s, eye('#3affc8', glow=.8), to=(.35 * q, .1, 1), n=12, m=7, cut=cuts[0], share='eye', density=9, flags=WEAK)
        b.tube('antenna', [Ring((3.6 * q, 1.8, 14), ellipse(.4, .4, n=6), 'ant_' + s), Ring((7 * q, 6, 24), ellipse(.26, .26, n=6), 'ant_' + s, bone2='ant2_' + s, w=.5), Ring((11.6 * q, 14, 35), ellipse(.06, .06, n=6), 'ant2_' + s)], lambda k: mix(ramp(.6, red, 0) if False else rgb('#d4562c') * np.ones(k.p.shape), rgb('#ffe6b8'), np.sin(k.l * 2) > .3), cut=cuts[0], share='ant')
        c = cuts[2 if q > 0 else 3]
        big = 1.35 if q > 0 else .95
        A, E, W = np.array([6.4 * q, -.6, 11]), np.array([13 * q, 2.4, 15]), np.array([12.6 * q, 0, 23])
        b.tube('arm', [Ring(A, ellipse(2.2, 2.2, n=10), 'arm_' + s, t=E - A), Ring((A + E) / 2 + (0, .8, 0), ellipse(2.8, 2.8, n=10), 'arm_' + s, t=E - A), Ring(E, ellipse(2.3, 2.3, n=10), 'arm_' + s, t=W - A, bone2='elbow_' + s, w=.5), Ring((E + W) / 2 + (.6 * q, .4, 0), ellipse(2.9 * big, 2.9 * big, n=10), 'elbow_' + s, t=W - E), Ring(W, ellipse(2.0, 2.0, n=10), 'elbow_' + s, t=W - E, bone2='claw_' + s, w=.5)], crab, cut=c, share='arm' + s, flags=ARMOR)
        o = W
        b.tube('claw', [Ring(o + (0, 0, -.4), ellipse(2.0 * big, 1.8 * big, n=12), 'claw_' + s), Ring(o + (0, .4, 3.4 * big), ellipse(4.4 * big, 3.2 * big, n=12), 'claw_' + s), Ring(o + (.5 * q, .2, 7.4 * big), ellipse(4.4 * big, 3.0 * big, n=12), 'claw_' + s), Ring(o + (1.7 * q * big, -.2, 12.0 * big), ellipse(2.3 * big, 1.9 * big, n=12), 'claw_' + s), Ring(o + (1.0 * q * big, -.4, 17 * big), ellipse(.8 * big, .7 * big, n=12), 'claw_' + s), Ring(o + (-.2 * q * big, -.4, 18.6 * big), ellipse(.1, .1, n=12), 'claw_' + s)], crab, cut=c, share='claw' + s, flags=ARMOR)
        p = np.array([10.4 if q > 0 else -11, 1.2, 27.])
        b.tube('claw', [Ring(p + (0, 0, -.6), ellipse(1.9 * big, 1.7 * big, n=8), 'nip_' + s), Ring(p + (-1.1 * q * big, .2, 4 * big), ellipse(1.9 * big, 1.6 * big, n=8), 'nip_' + s), Ring(p + (-.6 * q * big, 0, 9 * big), ellipse(1.1 * big, 1.0 * big, n=8), 'nip_' + s), Ring(p + (.9 * q * big, -.2, 12.6 * big), ellipse(.1, .1, n=8), 'nip_' + s)], crab, cut=c, share='nip' + s, flags=ARMOR)
        for i in range(3):
            z = 7.4 - i * 4.6
            H, K, F, T = np.array([6.6 * q, -1, z]), np.array([16.5 * q, 5.6 - i * .6, z + 2.4 - i * 2.4]), np.array([22 * q, -6, z + 3.2 - i * 3.6]), np.array([23.5 * q, -17, z + 3 - i * 4.2])
            cc = cuts[4 + i // 2]
            b.tube('leg', [Ring(H, ellipse(1.8, 1.8, n=8), f'leg{i}_{s}', t=K - H), Ring((H + K) / 2 + (0, .8, 0), ellipse(2.1, 2.1, n=8), f'leg{i}_{s}', t=K - H), Ring(K, ellipse(1.6, 1.6, n=8), f'leg{i}_{s}', t=F - H, bone2=f'shin{i}_{s}', w=.5), Ring(F, ellipse(1.3, 1.3, n=8), f'shin{i}_{s}', t=T - K, bone2=f'foot{i}_{s}', w=.5), Ring(T, ellipse(.12, .12, n=8), f'foot{i}_{s}', t=T - F)], crab, cut=cc, share='leg', flags=ARMOR)

    # ------------------------------------------------ the galleon, keel up on its back, bow to the rear
    sc = [cuts[6], cuts[7], cuts[8], cuts[9]]

    def plank(k, trim=True):
        grain = fbm(k.p * np.array([1.2, 1.2, .25]), .9, 6, 4)
        row = (k.p[..., 1] / 1.25)
        seam = np.abs((row % 1) - .5) > .44
        joint = np.abs(((k.p[..., 2] / 6 + _r(np.floor(row))) % 1) - .5) > .487
        c = ramp(.36 + .55 * (grain - .5) + .26 * (_r(np.floor(row)) - .5) + .12 * (k.r - .5), ['#150e0a', '#2e2016', '#4e3826', '#76583a', '#a08058'], 9)
        c = mix(c, c * .35, seam | joint)
        weed = fbm(k.p * np.array([1, .5, 1]), .45, 12, 4)
        c = mix(c, ramp(.3 + .8 * (k.r - .3), ['#122a1c', '#22502e', '#4a8a48'], 4), (weed > .60) & (k.p[..., 1] < 15))
        on, sh, pit = barnacles(k, .3, .9, 5)
        c = mix(c, ramp(sh, ['#6f6b5c', '#b4ab92', '#e2dac0'], 4), on & (k.p[..., 1] < 11))
        band = np.abs(k.p[..., 1] - 15.2) < .7
        if trim:
            c = mix(c, ramp(.6 + .4 * (grain - .5), ['#5a3208', '#b0701a', '#f0b83a'], 4), band)
        return c

    def _r(i): return _hash(np.asarray(i), np.asarray(i) * 0, np.asarray(i) * 0, 9)
    from sculpt import _hash
    # Hull made of a port half, a starboard half and a deck, so that the crab fits inside
    st = [(6, 7.6, 2.4, 20.5), (1, 9.4, .4, 18.4), (-6, 10.4, -.6, 17.0), (-14, 10.4, -.4, 16.8), (-22, 9.0, .8, 17.6), (-29, 5.8, 3.6, 19.4), (-34, 1.4, 8.4, 21.6)]
    for q in (1, -1):
        rs = []
        for z, w, keel, rail in st:
            h = rail - keel
            P = [(w * .98, h), (w * 1.04, h * .62), (w * .92, h * .30), (w * .48, h * .04), (w * .10, 0), (w * .10 * .4, h * .05), (w * .40, h * .14), (w * .78, h * .36), (w * .88, h * .64), (w * .84, h)]
            P = np.array([[x * q, y] for x, y in P])
            if q < 0:
                P = P[::-1]
            rs.append(Ring((0, keel, z), P, 'ship', t=(0, 0, 1)))
        b.tube('hull', rs, plank, cut=[sc[0], sc[0], sc[1], sc[1], sc[2], sc[2]], flags=ARMOR, share='hull')
    deck = lambda k: plank(k, False)
    b.tube('deck', [Ring((0, rail - 2.6, z), np.array([(0, .5), (w * .9, .5), (w * .9, -.5), (0, -.5), (-w * .9, -.5), (-w * .9, .5)]), 'ship', t=(0, 0, 1)) for z, w, keel, rail in st], deck, cut=[sc[0], sc[0], sc[1], sc[1], sc[2], sc[2]], flags=ARMOR)
    # Stern castle over the crab's head, with the captain's windows
    def castle(k, glass=False):
        c = plank(k)
        z = np.ones(k.p.shape[:2], bool) if glass else np.zeros(k.p.shape[:2], bool)
        u, v = k.p[..., 0], k.p[..., 1]
        win = z & (np.abs(((u / 3.2) % 1) - .5) < .34) & (np.abs(((v - 21) / 3.6 % 1) - .5) < .32)
        mull = win & ((np.abs(((u / 3.2) % 1) - .5) < .05) | (np.abs(((v - 21) / 3.6 % 1) - .5) < .05))
        c = mix(c, ramp(.5 + .5 * (k.r - .3), ['#ff9a2a', '#ffd060', '#fff2b0'], 4), win & ~mull)
        c = mix(c, rgb('#d89a2c'), mull)
        return c, np.where((win & ~mull)[..., None], rgb('#ffb040') * .85, 0)
    bx = lambda x0, x1, y0, y1: np.array([(x0, y1), (x1, y1), (x1, y0), (x0, y0)], float)
    b.tube('cabin', [Ring((0, 0, 8.6), bx(-7.4, 7.4, 19.8, 28.4), 'ship', t=(0, 0, 1)), Ring((0, 0, 1.0), bx(-8.4, 8.4, 17.4, 25.0), 'ship', t=(0, 0, 1)), Ring((0, 0, -3.0), bx(-8.6, 8.6, 15.6, 23.4), 'ship', t=(0, 0, 1))], castle, cut=sc[3], flags=ARMOR, hard=True)
    b.tube('cabin', [Ring((0, 20.4, 8.9), box(6.6, .35), 'ship', up=(0, 0, 1), t=(0, 1, 0)), Ring((0, 28.2, 8.9), box(7.0, .35), 'ship', up=(0, 0, 1), t=(0, 1, 0))], lambda k: castle(k, True), cut=sc[3], hard=True, density=8)
    b.tube('cabin', [Ring((0, 0, -3.05), bx(-1.7, 1.7, 15.4, 20.8), 'ship', t=(0, 0, 1)), Ring((0, 0, -3.5), bx(-1.7, 1.7, 15.4, 20.8), 'ship', t=(0, 0, 1))], lambda k: mix(ramp(.4 + .5 * k.r, ['#5a1a12', '#9a3020', '#d0583a'], 4), rgb('#f0b83a'), np.hypot(k.p[..., 0] - 1.0, k.p[..., 1] - 18) < .35), cut=sc[3], share='door', hard=True, density=8)
    for q in (1, -1):
        b.tube('cabin', [Ring((5.6 * q, 28.4, 7.4), ellipse(.35, .35, n=6), 'ship', up=(0, 0, 1)), Ring((5.6 * q, 30.6, 7.4), ellipse(.3, .3, n=6), 'ship', up=(0, 0, 1))], plank, cut=sc[3], share='post')
        b.ball('lantern', (5.6 * q, 31.6, 7.4), 1.05, 'ship', lambda k: (ramp(.5 + .5 * k.s, ['#e88a1a', '#ffd060', '#ffffff'], 4), rgb('#ffc050') * np.ones(k.p.shape)), n=8, m=5, cut=sc[3], share='lantern')

        def iron(k): return ramp(.35 + .5 * (fbm(k.p, 1.2, 3, 3) - .5) + .35 * k.n[..., 1], ['#08080a', '#1c1e22', '#3a3e44', '#6a7078'], 6)
        for i, z in enumerate((-2.6, -8.2, -13.8, -19.4)):
            w = float(np.interp(-z, [6, 14, 22], [10.4, 10.4, 9.4]))
            b.tube('gun', [Ring(((w - 1.4) * q, 10.6, z), ellipse(1.25, 1.25, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 2.2) * q, 10.7, z), ellipse(1.05, 1.05, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 4.2) * q, 10.8, z), ellipse(1.3, 1.3, n=8), 'ship', t=(q, .03, 0)), Ring(((w + 4.8) * q, 10.8, z), ellipse(.6, .6, n=8), 'ship', t=(q, .03, 0))], iron, cut=sc[min(2, 1 + i // 2)], share='gun', flags=ARMOR)
    spar = lambda k: ramp(.45 + .7 * (fbm(k.p * np.array([1, .3, 1]), .8, 4, 4) - .5), ['#1c130c', '#3e2c1c', '#6a4e32', '#94744c'], 7)
    b.tube('mast', [Ring((0, 13, -6), ellipse(1.15, 1.15, n=8), 'mast', up=(0, 0, 1)), Ring((.6, 30, -7), ellipse(.9, .9, n=8), 'mast', up=(0, 0, 1)), Ring((1.8, 43, -8.4), ellipse(.5, .5, n=8), 'mast', up=(0, 0, 1))], spar, cut=cuts[10])
    b.tube('mast', [Ring((0, 14, -20), ellipse(1.0, 1.0, n=8), 'mast2', up=(0, 0, 1)), Ring((-.8, 27, -21), ellipse(.8, .8, n=8), 'mast2', up=(0, 0, 1)), Ring((-1.2, 31, -21.4), ellipse(.55, .4, n=8), 'mast2', up=(0, 0, 1))], spar, cut=cuts[10])
    b.tube('mast', [Ring((0, 18.6, -31), ellipse(.8, .8, n=8), 'ship'), Ring((0, 24, -43), ellipse(.4, .4, n=8), 'ship')], spar, cut=sc[2])
    for y, w, m, off in ((35, 11, 'mast', (1.1, -7.6)), (25, 9, 'mast2', (-.6, -20.8))):
        b.tube('mast', [Ring((off[0] - w, y - 1.2, off[1] + 1), ellipse(.35, .35, n=6), m, t=(1, .1, 0)), Ring((off[0], y, off[1] + 1.2), ellipse(.55, .55, n=6), m, t=(1, .1, 0)), Ring((off[0] + w, y + 1.2, off[1] + 1), ellipse(.35, .35, n=6), m, t=(1, .1, 0))], spar, cut=cuts[10], share='yard')

        def rag(k, y=y):
            n = fbm(k.p, .35, 9, 4)
            c = ramp(.45 + .6 * (n - .5) + .12 * np.sin(k.p[..., 0] * 1.4) + .1 * (k.r - .5), ['#2a2824', '#5a5648', '#948c74', '#cfc6a4'], 8)
            d = np.hypot(k.p[..., 0] - off[0], (k.p[..., 1] - y + 5.4) * 1.1)
            skull = (d < 2.2) & ~((np.hypot(np.abs(k.p[..., 0] - off[0]) - .85, k.p[..., 1] - y + 5.2) < .55) | ((np.abs(k.p[..., 0] - off[0]) < .3) & (np.abs(k.p[..., 1] - y + 6.3) < .4)))
            return mix(c, rgb('#141218'), skull)
        b.tube('sail', [Ring((off[0], y - .6, off[1] + 1.4), ellipse(w * .92, .16, n=10, power=3), m, up=(0, 0, 1), t=(.1, -1, 0)), Ring((off[0], y - 5, off[1] + 3.2), ellipse(w * .98, .16, n=10, power=3), m, up=(0, 0, 1), t=(.1, -1, .2)), Ring((off[0] - 1, y - 10, off[1] + 2.6), ellipse(w * .7, .12, n=10, power=3), m, up=(0, 0, 1), t=(0, -1, -.2)), Ring((off[0] - 3, y - 12.5, off[1] + 1.8), ellipse(w * .3, .06, n=10, power=3), m, up=(0, 0, 1), t=(0, -1, -.2))], rag, cut=cuts[11], density=5)
    b.tube('flag', blade([(1.8, 42.4, -8.6), (1.9, 41.8, -12), (1.6, 41.2, -15.6), (1.9, 40.6, -18.4)], [1.9, 1.8, 1.6, .5], [.1, .1, .08, .04], 'flag', up=(1, 0, 0), n=6), lambda k: mix(rgb('#16141a') * np.ones(k.p.shape), rgb('#e8e0c8'), np.hypot(k.p[..., 2] + 12.4, k.p[..., 1] - 41.6) < 1.0), cut=cuts[11], density=8)
    return b.build()


if __name__ == '__main__':
    make()
