from sculpt import *
from sculpt import _hash

Z = [-36, -32, -24, -19, -14, -9, -4, 1, 6, 11, 16, 21, 27, 33, 39]
W = [.8, 8, 12.2, 14, 15, 15, 14.6, 14, 13, 11.4, 9.2, 7, 5.4, 4.8, .6]
F = [9.6, 3.4, .9, .2, 0, 0, 0, .1, .5, 1.4, 2.6, 4.2, 6.2, 7.6, 10.6]
C = [10.4, 15, 18.4, 20, 21, 21, 20.6, 19.8, 18.8, 17.4, 16, 14.8, 14.2, 14, 11.6]
ARCH = [-24, -14, -4, 6, 16]


def inner(th, z, grow=0.0):
    w, f, c = (float(np.interp(z, Z, q)) for q in (W, F, C))
    m = f + (c - f) * .36
    s, k = math.sin(th), math.cos(th)
    if k >= 0:
        # Pointed, like the nave of a church
        x, y = w * math.copysign(abs(s) ** 1.12, s), m + (c - m) * k ** .82
    else:
        x, y = w * math.copysign(abs(s) ** .66, s), m - (m - f) * (-k) ** .5
    q = np.array([x, y - m])
    l = max(1e-6, np.linalg.norm(q))
    return np.array([0, m]) + q * (1 + grow / l)


def make():
    """The nave of the Cathedral: the stomach of the whale, with everything she swallowed before you."""
    b = Beast('barriga', density=7, atlas=2048, reach=7)
    b.bone('root', None, (0, 0, 0))
    for i, z in enumerate(Z):
        b.bone(f'z{i}', 'root', (0, 8, z))

    def pal(t, st=9): return ramp(t, ['#1a0509', '#430d18', '#7a1f2c', '#b04448', '#d9756c', '#f3ab98'], st)

    def wall(k):
        p = k.p
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        n, big = fbm(p, .55, 3, 4), fbm(p, .16, 9, 3)
        band = np.sin(z * 1.9 + 3 * big + 1.2 * np.sin(y * .5))
        t = .44 + .6 * (n - .5) + .5 * (big - .5) + .07 * band + .10 * (k.r - .5) - .16 * smooth(4, 0, y)
        c = pal(t)
        # veins that shine a little
        v = np.abs(fbm(p, .32, 21, 3) - .5)
        vein = smooth(.030, .006, v)
        c = mix(c, rgb('#d4527a'), vein * .35)
        g = (vein * (.05 + .10 * smooth(9, 1, y)))[..., None] * rgb('#ff3f86')
        wet = (fbm(p * np.array([1, .25, 1]), .9, 31, 3) > .66)
        c = mix(c, c * 1.3 + .05, wet * .6)
        # windows: one on each side of every bay, high up
        bay = (z + 24) / 10
        i = np.floor(bay)
        u = (bay - i - .5) * 2
        ok = (i >= 0) & (i < 4)
        h = (y - 7.2) / 9.2
        half = np.where(h < .5, .60, .60 * np.sqrt(np.clip(1 - (np.clip(h - .5, 0, 1) / .5) ** 1.8, 0, 1)))
        inside = ok & (h > 0) & (h < 1) & (np.abs(u) < half) & (np.abs(x) > 1.5)
        frame = ok & (h > -.05) & (h < 1.05) & (np.abs(u) < half + .11) & (np.abs(x) > 1.0) & ~inside
        s = np.where(x > 0, 0, 40)
        d, e, w = cells(u * 3.2 + s + i * 7, h * 6.5, 5, .9)
        mull = (e < .075) | (np.abs(u) < .035) | (np.abs(h - .5) < .012)
        glass = np.array([rgb(q) for q in ('#17b7c9', '#ffb52e', '#7a4dff', '#ff4f86', '#2ee6a0', '#f7e27a', '#1f6bff')])[(np.clip(w, 0, .999) * 7).astype(int)]
        shade_ = (.62 + .5 * fbm(p, 1.6, 13, 2))[..., None]
        c = np.where((inside & ~mull)[..., None], glass * shade_, c)
        g = np.where((inside & ~mull)[..., None], glass * shade_ * .82, g)
        c = np.where((inside & mull)[..., None], rgb('#1c0d12'), c)
        c = np.where(frame[..., None], ramp(.5 + .7 * (n - .5) + .2 * (k.r - .5), ['#6a5a48', '#b8a68a', '#efe2c4'], 5), c)
        # rose window at the far end
        r, a = np.hypot(x, (y - 9.6)), np.arctan2(y - 9.6, x)
        back = (z < -29) & (r < 6.4)
        petal = np.abs(((a / (2 * np.pi) * 12) % 1) - .5) * 2
        ring = np.floor(r / 1.55)
        lead = (np.abs((r / 1.55) % 1 - .5) > .43) | ((ring > 0) & (np.abs(((a / (2 * np.pi) * 12 + .5 * (ring % 2)) % 1) - .5) > .465))
        hue = np.array([rgb(q) for q in ('#fff3b8', '#ff5a8c', '#22c3d6', '#ffb52e', '#8b5cff')])[np.clip(ring, 0, 4).astype(int)]
        hue = hue * (.72 + .4 * petal[..., None])
        c = np.where((back & ~lead)[..., None], hue, c)
        g = np.where((back & ~lead)[..., None], hue * .9, g)
        c = np.where((back & lead)[..., None], rgb('#1c0d12'), c)
        # daylight behind the baleen
        far = smooth(31, 38, z)[..., None]
        c = c * (1 - far) + rgb('#bff4ff') * far
        g = g + far * rgb('#8fe6ff') * .8
        return c, g

    N = 14
    th = [(j + .5) / N * 2 * math.pi for j in range(N + 1)]
    lump = {}

    def corner(i, j, grow):
        j %= N
        if (i, j) not in lump:
            r = float(_hash(np.array(i), np.array(j), np.array(3), 5)) - .5
            low = math.cos(th[j]) < -.55
            lump[i, j] = 0 if i in (0, len(Z) - 1) else r * (.5 if low else 1.3)
        q = inner(th[j], Z[i], grow - (lump[i, j] if grow == 0 else 0))
        return q
    for j in range(N):
        rs = []
        for i, z in enumerate(Z):
            a, e = corner(i, j, 0), corner(i, j + 1, 0)
            A, E = corner(i, j, 2.2), corner(i, j + 1, 2.2)
            rs.append(Ring((0, 0, z), np.array([a, e, E, A]), f'z{i}', t=(0, 0, 1)))
        b.tube('wall', rs, wall, flags=ARMOR)

    def rib(k):
        n = fbm(k.p, .9, 5, 4)
        c = ramp(.52 + .7 * (n - .5) + .12 * (k.r - .5) + .10 * np.sin(k.l * 2.2), ['#54382c', '#9a7a5c', '#d8c39c', '#fff2d6'], 8)
        red = smooth(.56, .72, fbm(k.p, .4, 17, 3))
        return mix(c, pal(.5 + .5 * (n - .5)), red * .85)
    for q, z in enumerate(ARCH):
        zi = f'z{Z.index(z)}'
        ts = np.linspace(-2.35, 2.35, 19)
        rs = []
        P = [np.append(inner(t, z, -.35), z) for t in ts]
        for i, t in enumerate(ts):
            fat = 1.0 + .25 * abs(t) / 2.35
            tt = P[min(i + 1, 18)] - P[max(i - 1, 0)]
            rs.append(Ring(P[i], ellipse(.95 * fat, .8 * fat, n=6), zi, up=(0, 0, 1), t=tt))
        b.tube('arch', rs, rib, flags=ARMOR, share='arch')
        top = np.append(inner(0, z, -.5), z)
        b.ball('boss', top - (0, .6, 0), 1.25, zi, lambda k: (ramp(.5 + .5 * k.n[..., 1] * -1, ['#c98a1c', '#ffd766', '#fff6c8'], 5), rgb('#ffce5a') * .55 * np.ones(k.p.shape)), n=8, m=5, share='boss', to=(0, -1, 0), up=(0, 0, 1))

    def fold(k):
        n = fbm(k.p, .6, 6, 4)
        c = pal(.55 + .6 * (n - .5) + .2 * k.n[..., 1] + .08 * np.sin(k.l * 2.4))
        return mix(c, rgb('#ffd9c8'), (fbm(k.p, 1.4, 8, 2) > .74) * .5)
    for q in (1, -1):
        for a, e, x in ((-28, -17, 9.6), (-12, -1, 10.6), (3, 13, 9.4)):
            zs = np.linspace(a, e, 6)
            rs = []
            for i, z in enumerate(zs):
                s = math.sin(math.pi * (i + .15) / 5.3)
                zi = int(np.argmin([abs(z - v) for v in Z]))
                rs.append(Ring((q * x * (1 - .05 * math.sin(i)), 1.0 + .35 * math.sin(i * 1.7), z), ellipse(2.9 * (.35 + .65 * s), 2.5 * (.3 + .7 * s), 2.2, n=10, power=2.4), f'z{zi}', t=(0, 0, 1)))
            b.tube('fold', rs, fold, share='fold')
    # little hairs and polyps
    rnd = np.random.RandomState(4)
    for i in range(26):
        z = rnd.uniform(-30, 20)
        t = rnd.choice([-1, 1]) * rnd.uniform(.3, 2.2)
        a = np.append(inner(t, z, .3), z)
        o = np.append(inner(t, z, -rnd.uniform(1.2, 3.2)), z + rnd.uniform(-1, 1))
        o[1] -= rnd.uniform(0, 1.6)
        zi = int(np.argmin([abs(z - v) for v in Z]))
        b.spike('villus', a, o, rnd.uniform(.3, .6), f'z{zi}', lambda k: (mix(pal(.45 + .4 * k.s), rgb('#ffe9a8'), k.s > .8), np.where((k.s > .8)[..., None], rgb('#ffb84a') * .7, 0)), n=5, share='villus', steps=3, tip=.12)

    # ------------------------------------------------ nerves: they want to be poked
    spots = [(-27, 1.75), (-20, -1.80), (-12, 1.78), (-6, -1.72), (1, 1.75), (6.5, -1.78), (12, 1.70), (17.5, -1.6), (-17, .62), (-3, -.55), (9, .6), (-28.5, -1.1)]

    def bulb(k):
        g = smooth(.15, .9, k.s)
        c = mix(ramp(.4 + .6 * k.s, ['#6a1530', '#ff5a8c', '#ffe27a', '#ffffff'], 7), rgb('#fff'), .15 * k.r)
        spot = fbm(k.p, 2.2, 5, 2) > .56
        return mix(c, rgb('#ff7a3a'), spot * .8), np.where(spot[..., None], rgb('#ff8a2a') * .5, rgb('#ffd35a') * (.18 + .55 * g[..., None]))
    for i, (z, t) in enumerate(spots):
        o, q = np.append(inner(t, z, .5), z), np.append(inner(t, z, -2.2), z)
        zi = int(np.argmin([abs(z - v) for v in Z]))
        b.bone(f'n{i}', f'z{zi}', o)
        d = (q - o) / np.linalg.norm(q - o)
        b.tube(f'nerve{i:02d}', [Ring(o - d * 1.5, ellipse(.8, .8, n=8), f'n{i}', t=d, up=(0, 0, 1)), Ring(o + d * .8, ellipse(.62, .62, n=8), f'n{i}', t=d, up=(0, 0, 1)), Ring(o + d * 1.5, ellipse(.45, .45, n=8), f'n{i}', t=d, up=(0, 0, 1))], lambda k: pal(.5 + .4 * k.s), share='stalk', flags=WEAK)
        b.ball(f'nerve{i:02d}', o + d * 2.3, 1.05, f'n{i}', bulb, to=d, n=8, m=6, share='bulb', flags=WEAK, density=9, up=(0, 0, 1))
        s1 = np.cross(d, (0, 0, 1.))
        s1 /= np.linalg.norm(s1)
        s2 = np.cross(d, s1)
        for a in range(5):
            w = s1 * math.cos(a * 1.2566) + s2 * math.sin(a * 1.2566)
            b.spike(f'nerve{i:02d}', o + d * 1.4 + w * .4, o + d * 2.5 + w * 1.75, .22, f'n{i}', lambda k: (ramp(k.s, ['#8a1f44', '#ff7aa0', '#fff0b0'], 5), rgb('#ff8ab0') * k.s[..., None] * .8), n=5, share='feeler', steps=2, flags=WEAK)

    # ------------------------------------------------ the bell of the throat
    b.bone('uvula', 'z11', (0, 14.4, 21)); b.bone('uvula2', 'uvula', (0, 11.4, 21))
    b.tube('uvula', [Ring((0, 15.4, 21), ellipse(1.5, 1.5, n=10), 'uvula', up=(0, 0, 1)), Ring((0, 12.6, 21), ellipse(.8, .8, n=10), 'uvula', up=(0, 0, 1), bone2='uvula2', w=.6), Ring((0, 10.6, 21), ellipse(1.15, 1.15, n=10), 'uvula2', up=(0, 0, 1)), Ring((0, 9.0, 21), ellipse(1.5, 1.5, n=10), 'uvula2', up=(0, 0, 1)), Ring((0, 7.9, 21), ellipse(1.0, 1.0, n=10), 'uvula2', up=(0, 0, 1)), Ring((0, 7.5, 21), ellipse(.1, .1, n=10), 'uvula2', up=(0, 0, 1))], lambda k: pal(.62 + .5 * (fbm(k.p, .8, 3, 3) - .5) + .1 * k.n[..., 1], 8), flags=WEAK)
    for i in range(9):
        x = -4.4 + i * 1.1
        zz = 31.5 + .5 * (i % 2)
        b.tube('baleen', [Ring((x, 15.5, zz), ellipse(.5, .16, n=6), 'z13', up=(0, 0, 1)), Ring((x, 10.4, zz + .3), ellipse(.44, .13, n=6), 'z13', up=(0, 0, 1)), Ring((x * .97, 6.2, zz), ellipse(.30, .08, n=6), 'z13', up=(0, 0, 1))], lambda k: ramp(.4 + .6 * (fbm(k.p * np.array([3, .2, 3]), 1, 3, 3) - .3), ['#2a2018', '#6a5638', '#c9b07c', '#f6e6b8'], 6), share='baleen', density=6)

    # ------------------------------------------------ what she ate before
    b.bone('wreck', 'z4', (0, 1, -15)); b.bone('rag', 'wreck', (4.6, 12.6, -20))

    def _r(i): return _hash(np.asarray(i), np.asarray(i) * 0, np.asarray(i) * 0, 9)

    def plank(k):
        g = fbm(k.p * np.array([1.2, 1.2, .25]), .9, 6, 4)
        row = k.p[..., 1] / .8 + k.p[..., 0] * .35
        c = ramp(.42 + .55 * (g - .5) + .28 * (_r(np.floor(row)) - .5) + .12 * (k.r - .5), ['#17100b', '#33241a', '#5a4330', '#86674a', '#b4936a'], 9)
        c = mix(c, c * .35, np.abs((row % 1) - .5) > .43)
        slime = fbm(k.p, .5, 12, 3) > .62
        return mix(c, ramp(.4 + .5 * k.r, ['#5a7a1a', '#a8c93a'], 3), slime * .7)
    st = [(-27, 1.4, 3.2, 7.6), (-24, 3.4, 1.4, 6.6), (-19, 4.6, .3, 5.8), (-14, 5.0, 0, 5.4), (-10, 4.9, .1, 5.2)]
    for q in (1, -1):
        rs = []
        for z, w, keel, rail in st:
            h = rail - keel
            P = np.array([[x * q, y] for x, y in [(w, h), (w * 1.02, h * .6), (w * .86, h * .26), (w * .4, h * .03), (0, 0), (0, h * .1), (w * .36, h * .14), (w * .72, h * .34), (w * .86, h * .62), (w * .84, h)]])
            rs.append(Ring((-2.5 + .12 * (z + 15), keel, z), P if q > 0 else P[::-1], 'wreck', t=(0, 0, 1)))
        b.tube('wreck', rs, plank, share=f'wreck{q}', flags=ARMOR)
    b.tube('wreck', [Ring((-2.5 + .12 * (z + 15), r - 1.7, z), np.array([(0, .22), (w * .9, .22), (w * .9, -.22), (0, -.22), (-w * .9, -.22), (-w * .9, .22)]), 'wreck', t=(0, 0, 1)) for z, w, k_, r in st], plank, flags=ARMOR)
    b.tube('wreck', [Ring((-1.4, 3.7, -10.6), np.array([(-1.2, .16), (1.2, .16), (1.2, -.16), (-1.2, -.16)]), 'wreck', up=(0, 1, 0)), Ring((1.0, .1, -2.6), np.array([(-1.2, .16), (1.2, .16), (1.2, -.16), (-1.2, -.16)]), 'z6', up=(0, 1, 0))], plank, flags=ARMOR, hard=True)
    spar = lambda k: ramp(.45 + .7 * (fbm(k.p * np.array([1, .3, 1]), .8, 4, 4) - .5), ['#1c130c', '#3e2c1c', '#6a4e32', '#94744c'], 7)
    b.tube('wreck', [Ring((-3.0, 2, -20), ellipse(.55, .55, n=7), 'wreck', up=(0, 0, 1)), Ring((1.0, 9, -20.4), ellipse(.45, .45, n=7), 'wreck', up=(0, 0, 1)), Ring((5.2, 14.6, -20.6), ellipse(.3, .3, n=7), 'wreck', up=(0, 0, 1))], spar)
    b.tube('rag', [Ring((3.2, 12.2, -20.4), ellipse(2.4, .08, n=8, power=3), 'rag', up=(0, 0, 1), t=(0, -1, 0)), Ring((3.4, 9.2, -20.0), ellipse(2.2, .07, n=8, power=3), 'rag', up=(0, 0, 1), t=(0, -1, 0)), Ring((2.6, 6.4, -20.2), ellipse(1.2, .05, n=8, power=3), 'rag', up=(0, 0, 1), t=(0, -1, 0))], lambda k: ramp(.5 + .7 * (fbm(k.p, .5, 9, 4) - .5) + .12 * np.sin(k.p[..., 0] * 2), ['#3a3228', '#7a6c50', '#c8b88c', '#efe4bc'], 7))
    b.ball('lamp', (-.6, 7.5, -18.4), .62, 'wreck', lambda k: (ramp(.4 + .6 * k.s, ['#e88a1a', '#ffd060', '#ffffff'], 4), rgb('#ffc050') * np.ones(k.p.shape)), n=8, m=5)
    b.tube('wreck', [Ring((-.6, 8.1, -18.4), ellipse(.1, .1, n=4), 'wreck', up=(0, 0, 1)), Ring((-.2, 9.2, -20), ellipse(.08, .08, n=4), 'wreck', up=(0, 0, 1))], spar)

    def crate(k):
        c = plank(k)
        return mix(c, ramp(.5 + .4 * k.r, ['#5a3208', '#c08a2a', '#f4cf5a'], 4), (np.minimum(k.s, 1 - k.s) < .09))
    sq = lambda w: np.array([(-w, w), (0, w), (w, w), (w, 0), (w, -w), (0, -w), (-w, -w), (-w, 0)], float)
    for i, (x, y, z, w) in enumerate(((-5.2, 4.6, -16.4, .85), (-1.0, 5.0, -22.4, .8), (6.8, .9, -8, 1.0), (-7.4, .9, 1.5, 1.05), (4.2, 1.0, 5.4, .95), (-3.8, 2.4, 13.5, .9))):
        zi = int(np.argmin([abs(z - v) for v in Z]))
        turn = np.array([math.sin(i * 1.3), 0, math.cos(i * 1.3)])
        o = np.array([x, y, z])
        b.tube(f'crate{i}', [Ring(o - turn * w, sq(w), 'wreck' if i < 2 else f'z{zi}', t=turn), Ring(o + turn * w, sq(w), 'wreck' if i < 2 else f'z{zi}', t=turn)], crate, cut=b.cut(), share='crate', hard=True, density=10)
    iron = lambda k: mix(ramp(.4 + .5 * (fbm(k.p, 1.2, 3, 3) - .5) + .3 * k.n[..., 1], ['#0c0c0e', '#24262a', '#4a4e54', '#80868e'], 6), rgb('#8a4a1c'), fbm(k.p, .9, 5, 3) > .62)
    A = np.array([8.2, 1.2, -13.5])
    b.tube('anchor', [Ring(A, ellipse(.38, .38, n=6), 'z4'), Ring(A + (2.6, 5.4, -1.2), ellipse(.32, .32, n=6), 'z4')], iron, share='iron')
    b.tube('anchor', [Ring(A + (2.3 - .4, 4.7, -1.1 - 1.6), ellipse(.22, .22, n=6), 'z4'), Ring(A + (2.3 + .4, 4.7, -1.1 + 1.6), ellipse(.22, .22, n=6), 'z4')], iron, share='iron')
    for q in (1, -1):
        b.tube('anchor', [Ring(A, ellipse(.4, .4, n=6), 'z4'), Ring(A + (.3, .3, 1.5 * q), ellipse(.36, .36, n=6), 'z4'), Ring(A + (1.0, 1.5, 2.6 * q), ellipse(.5, .2, n=6), 'z4'), Ring(A + (1.5, 2.3, 2.9 * q), ellipse(.05, .05, n=6), 'z4')], iron, share='fluke')

    # ------------------------------------------------ the last guest, still at his table
    o = np.array([-3.0, 4.15, -13.0])
    bon = paint_bone
    b.ball('guest', o + (0, 1.55, .1), .42, 'wreck', bon, n=8, m=6, share='skull')
    b.tube('guest', [Ring(o + (0, 0, -.25), ellipse(.16, .16, n=5), 'wreck', up=(0, 0, 1)), Ring(o + (0, .65, -.35), ellipse(.13, .13, n=5), 'wreck', up=(0, 0, 1)), Ring(o + (0, 1.2, -.1), ellipse(.11, .11, n=5), 'wreck', up=(0, 0, 1))], bon, share='sp')
    for y in (.55, .78, 1.0):
        for q in (1, -1):
            b.tube('guest', [Ring(o + (0, y, -.3), ellipse(.07, .07, n=4), 'wreck', up=(0, 1, 0)), Ring(o + (.42 * q, y - .04, -.05), ellipse(.07, .07, n=4), 'wreck', up=(0, 1, 0)), Ring(o + (.12 * q, y - .1, .28), ellipse(.05, .05, n=4), 'wreck', up=(0, 1, 0))], bon, share='rb')
    for q in (1, -1):
        b.tube('guest', [Ring(o + (.2 * q, .08, -.1), ellipse(.12, .12, n=5), 'wreck'), Ring(o + (.4 * q, .4, .8), ellipse(.1, .1, n=5), 'wreck'), Ring(o + (.45 * q, .05, 1.5), ellipse(.09, .09, n=5), 'wreck')], bon, share='lg')
        b.tube('guest', [Ring(o + (.4 * q, 1.1, -.1), ellipse(.09, .09, n=5), 'wreck'), Ring(o + (.65 * q, .55, .15), ellipse(.08, .08, n=5), 'wreck'), Ring(o + (.25 * q, .5, .75), ellipse(.07, .07, n=5), 'wreck')], bon, share='am')
    b.tube('guest', [Ring(o + (0, 1.86, .1), ellipse(.72, .62, n=8), 'wreck', up=(0, 0, 1)), Ring(o + (0, 1.96, .1), ellipse(.66, .56, n=8), 'wreck', up=(0, 0, 1)), Ring(o + (0, 2.3, .05), ellipse(.34, .3, n=8), 'wreck', up=(0, 0, 1))], lambda k: mix(rgb('#1e1a22') * np.ones(k.p.shape), rgb('#d8a83a'), np.abs(k.s - .3) < .1), density=12)
    b.tube('guest', [Ring(o + (0, .46, .72), np.array([(-.34, .06), (.34, .06), (.34, -.06), (-.34, -.06)]), 'wreck', up=(0, 1, 0), t=(0, 0, 1)), Ring(o + (0, .52, 1.16), np.array([(-.34, .06), (.34, .06), (.34, -.06), (-.34, -.06)]), 'wreck', up=(0, 1, 0), t=(0, 0, 1))], lambda k: mix(rgb('#6a2a1a') * np.ones(k.p.shape), rgb('#f2e4bc'), k.n[..., 1] > .5), density=14, hard=True)

    # ------------------------------------------------ the juice
    for i in range(6):
        b.bone(f'a{i}', 'root', (0, 0, -32 + i * 10.4))
    zs = [-32 + i * 10.4 for i in range(6)]

    def acid(k):
        d, e, w = cells(k.p[..., 0] * .35, k.p[..., 2] * .35, 6)
        foam = smooth(.12, .02, e)
        c = mix(ramp(.4 + .6 * (fbm(k.p, .3, 7, 3) - .3), ['#4a7a08', '#9ad11a', '#dcf54a'], 6), rgb('#fbffc8'), foam)
        return c, c * .55
    b.tube('acid', [Ring((0, 0, z), np.array([(-15.5, 0), (0, 0), (15.5, 0), (15.5, -.3), (0, -.3), (-15.5, -.3)]), f'a{i}', t=(0, 0, 1)) for i, z in enumerate(zs)], acid, flags=TRANSLUCENT | AIR, density=5)
    return b.build()


if __name__ == '__main__':
    make()
