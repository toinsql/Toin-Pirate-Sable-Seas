from sculpt import *


def make():
    """Cipactra: the first crocodile, from before the land. It has a mouth at every joint and all of them are hungry."""
    b = Beast('cipactra', density=6, atlas=2048, reach=9)
    b.bone('root', None, (0, 0, 0)); b.bone('chest', 'root', (0, 0, 9)); b.bone('neck', 'chest', (0, .4, 19)); b.bone('head', 'neck', (0, .8, 26)); b.bone('jaw', 'head', (0, -1.6, 27))
    prev = 'root'
    tl = [-9 - i * 6.2 for i in range(9)]
    for i, z in enumerate(tl):
        b.bone(f't{i}', prev, (0, 0, z)); prev = f't{i}'
    legs = (('f', 14, 8.6), ('h', -7, 8.0))
    for s, q in (('l', 1), ('r', -1)):
        for n, z, w in legs:
            b.bone(f'{n}leg_{s}', 'chest' if n == 'f' else 'root', (w * q, -2, z)); b.bone(f'{n}knee_{s}', f'{n}leg_{s}', (15.4 * q, -4.6, z - 1.6)); b.bone(f'{n}foot_{s}', f'{n}knee_{s}', (18.4 * q, -11.4, z + 1.4))
        b.bone('lid_' + s, 'head', (3.4 * q, 5.4, 31))
    # A lip to turn on each hungry joint: shoulders, hips, knees of the back legs, two on the tail and one on the back
    spots = []
    for s, q in (('l', 1), ('r', -1)):
        spots += [(f'a_{s}', 'chest', (9.4 * q, 4.6, 13), (q * .8, .75, .1), 3.4), (f'b_{s}', 'root', (9.0 * q, 4.2, -6.6), (q * .8, .75, -.1), 3.2)]
    spots += [('c', 'root', (0, 9.4, 3), (0, 1, .15), 4.0), ('d', 't2', (0, 7.6, tl[2] - 1.4), (0, 1, -.1), 3.2), ('e', 't5', (0, 5.0, tl[5] - 1.0), (0, 1, -.1), 2.4)]
    for n, bone, p, d, r in spots:
        p, d = np.array(p, float), np.array(d, float) / np.linalg.norm(d)
        side = np.cross(d, (0, 0, 1)); side /= np.linalg.norm(side)
        b.bone(f'mu_{n}', bone, p + np.array([0, 0, .0]) + side * 0); b.bone(f'md_{n}', bone, p)
    moss = ['#0a100a', '#1a2814', '#2e4420', '#4c6830', '#7a9450', '#b8c488']

    def hide(k):
        d, e, w = cells(k.l * .55, k.arc * .55, 5)
        n = fbm(k.p, .22, 4, 5)
        up = k.n[..., 1]
        t = .34 + .55 * (n - .5) + .20 * (w - .5) + .16 * up - .22 * (e < .1) + .1 * (k.r - .5)
        c = ramp(t, moss, 11)
        belly = smooth(-.2, -.6, up)
        c = mix(c, ramp(.6 + .6 * (n - .5) - .25 * (np.abs(((k.l / 1.7) % 1) - .5) > .42), ['#5a4a2a', '#a08a56', '#dccb92', '#fff2c8'], 7), belly)
        # Painted like an old codex: red bands with a white edge
        band = np.abs(((k.l / 17) % 1) - .5)
        c = mix(c, rgb('#b8301e'), (band < .045) & (up > -.35))
        c = mix(c, rgb('#f0e2b8'), (np.abs(band - .055) < .012) & (up > -.35))
        dot = (d < .15) & (w > .8) & (up > -.2)
        c = mix(c, rgb('#58e8d0'), dot)
        return c, np.where(dot[..., None], rgb('#2ad8c0') * .6, 0)
    cuts = [b.cut() for _ in range(13)]
    keys = [(23, .6, 6.4, 5.0, 4.6, 2.3), (15, .4, 9.2, 6.8, 6.0, 2.4), (5, 0, 10.4, 8.0, 6.6, 2.4), (-6, 0, 9.6, 7.4, 6.2, 2.4), (-18, 0, 6.8, 6.6, 5.2, 2.3), (-34, 0, 4.4, 5.2, 4.0, 2.2), (-50, 0, 2.6, 3.6, 2.6, 2.2), (-64, 0, .8, 1.4, 1.0, 2)]
    zs = [23, 19, 15, 10, 5, 0, -5, -9] + [z - 3.1 * h for z in tl for h in (1, 2)]
    b.tube('body', along(keys, zs, [('neck', 19), ('chest', 9), ('root', 0)] + [(f't{i}', z) for i, z in enumerate(tl)], n=16), hide, cut=[cuts[1]] * 2 + [cuts[2]] * 2 + [cuts[3]] * 3 + [cuts[min(8, 4 + i // 4)] for i in range(len(zs) - 8)], ribs=dict(thick=.45, reach=.95))
    scute = lambda k: ramp(.2 + .8 * k.s + .2 * (k.r - .5), moss[1:] + ['#e8e8c0'], 7)
    for i, z in enumerate(np.arange(20, -60, -3.6)):
        top = float(np.interp(-z, [-k[0] for k in keys], [k[3] for k in keys])); w = float(np.interp(-z, [-k[0] for k in keys], [k[2] for k in keys]))
        bn = 'neck' if z > 19 else 'chest' if z > 9 else 'root' if z > -9 else f't{min(8, int((-9 - z) // 6.2))}'
        ct = cuts[1] if z > 15 else cuts[2] if z > 5 else cuts[3] if z > -9 else cuts[min(8, 4 + int((-9 - z) // 6.2) // 2)]
        for x in ((-.42, .42) if z > -34 else (0,)):
            if any(abs(z - p[2]) < r + .8 and abs(x * w - p[0]) < r + 1 for _, _, p, _, r in spots):
                continue
            h = 2.3 if x else 3.4
            b.spike('scute', (x * w, top * (.93 if x else 1) - .5, z), (x * w * 1.12, top * (.93 if x else 1) + h, z - 1.8), 1.0, bn, scute, n=5, cut=ct, share='scute', steps=2, up=(0, 0, 1), flags=ARMOR)
    hc = cuts[0]
    pink = ['#2a0612', '#6a1a2a', '#b03a44', '#e87a70', '#ffc0a8']

    def gum(k):
        n = fbm(k.p, .8, 7, 4)
        return ramp(.45 + .7 * (n - .5) + .1 * (k.r - .5), pink, 8)

    def face(k):
        c, g = hide(k)
        under = k.n[..., 1] < -.5
        return np.where(under[..., None], gum(k), c), g * (~under)[..., None]

    def chin(k):
        c, g = hide(k)
        over = k.n[..., 1] > .5
        return np.where(over[..., None], gum(k), c), g * (~over)[..., None]
    b.tube('head', along([(22, .6, 6.2, 4.6, 2.4, 2.4), (27, .8, 6.8, 4.8, 2.0, 2.4), (32, .8, 5.8, 4.2, 1.8, 2.5), (37, .4, 4.2, 2.6, 1.6, 2.6), (43, 0, 3.6, 2.0, 1.4, 2.6), (48, -.1, 3.9, 2.2, 1.4, 2.5), (51.4, -.3, 2.4, 1.3, 1.0, 2.3)], [22, 25, 28, 31, 34, 37.4, 41, 45, 48.6, 51.4], [('head', 26), ('neck', 0)], n=16), face, cut=hc)
    b.tube('jaw', along([(24, -2.4, 5.8, .9, 2.4, 2.4), (30, -2.6, 5.4, .8, 2.3, 2.5), (37, -2.4, 3.8, .7, 1.8, 2.5), (44, -2.2, 3.2, .7, 1.5, 2.5), (50.4, -2.0, 2.0, .5, .9, 2.3)], [24, 27, 30, 33.6, 37, 41, 45, 48.4, 50.4], [('jaw', 60)], n=14), chin, cut=hc)
    ivory = lambda k: ramp(.2 + .8 * k.s + .15 * (k.r - .5), ['#6a5a34', '#c0aa70', '#f4e8c0', '#ffffff'], 6)
    for q in (1, -1):
        for j, z in enumerate(np.linspace(30, 50, 11)):
            x = float(np.interp(z, [30, 37, 43, 48, 51], [5.8, 4.2, 3.5, 3.8, 2.4]))
            h = (2.2, 3.4)[j % 2]
            b.spike('tooth', (x * q, -.7, z), (x * 1.08 * q, -.7 - h, z + .3), .5, 'head', ivory, n=5, cut=hc, share='tooth', up=(0, 0, 1), steps=2)
            if j < 10:
                x2 = float(np.interp(z, [30, 37, 44, 50], [5.0, 3.6, 3.0, 1.9]))
                b.spike('tooth', (x2 * q, -1.9, z + 1), (x2 * 1.12 * q, .5 + h * .4, z + 1.2), .44, 'jaw', ivory, n=5, cut=hc, share='tooth', up=(0, 0, 1), steps=2)
    for s, q in (('l', 1), ('r', -1)):
        b.tube('head', [Ring((3.4 * q, 4.6, 27.6), ellipse(1.6, 1.4, n=8), 'head'), Ring((3.7 * q, 5.6, 30.6), ellipse(2.0, 1.9, n=8), 'head'), Ring((3.7 * q, 5.2, 33), ellipse(1.5, 1.2, n=8), 'head')], hide, cut=hc, share='brow')
        b.ball('eye', (4.5 * q, 5.7, 31.6), 1.45, 'head', eye('#ffd23a', slit=True, glow=.9), to=(.8 * q, .15, .55), n=12, m=7, cut=hc, share='eye', density=9, flags=WEAK)
        b.spike('head', (1.4 * q, 1.4, 49.4), (1.9 * q, 3.6, 49.0), .8, 'head', hide, n=6, cut=hc, share='nostril', up=(0, 0, 1), steps=2)
        for n, z, w in legs:
            c = cuts[9 if n == 'f' else 10]
            H, K, F = np.array([w * q, -2, z]), np.array([15.4 * q, -4.6, z - 1.6]), np.array([18.4 * q, -11.4, z + 1.4])
            b.tube('leg', [Ring(H + (-2 * q, .6, 0), ellipse(4.2, 3.8, n=10), 'chest' if n == 'f' else 'root', t=K - H), Ring((H + K) / 2, ellipse(3.4, 3.4, n=10), f'{n}leg_{s}', t=K - H), Ring(K, ellipse(2.7, 2.7, n=10), f'{n}leg_{s}', t=F - H, bone2=f'{n}knee_{s}', w=.5), Ring((K + F) / 2, ellipse(2.3, 2.3, n=10), f'{n}knee_{s}', t=F - K), Ring(F, ellipse(1.9, 1.9, n=10), f'{n}knee_{s}', t=F - K, bone2=f'{n}foot_{s}', w=.5)], hide, cut=c, share='leg', ribs=dict(thick=.4, ribs=False))
            for f in range(4):
                a = (f - 1.5) * .42
                d = np.array([math.sin(a) + .35 * q, -.18, math.cos(a)])
                b.spike('claw', F + d * .4, F + d * 7.6 + np.array([0, -1.2, 0]), 1.15, f'{n}foot_{s}', lambda k: np.where((k.s > .62)[..., None], ivory(k), hide(k)[0]), n=6, cut=c, share='claw')
    # The other mouths
    for i, (n, bone, p, d, r) in enumerate(spots):
        p, d = np.array(p, float), np.array(d, float) / np.linalg.norm(d)
        f = np.array([0, 0, 1.]) - d * d[2]; f /= np.linalg.norm(f)
        x = np.cross(d, f)
        c = {'a': cuts[2], 'b': cuts[3], 'c': cuts[2], 'd': cuts[5], 'e': cuts[6]}[n[0]]
        for bn, sg in ((f'mu_{n}', 1), (f'md_{n}', -1)):
            base = p + f * sg * r * .12 - d * .8
            lipr = [Ring(base + f * sg * r * u - x * 0 + d * h, ellipse(r * w1, r * .30, r * .30, n=10), bn, up=d, t=f * sg) for u, h, w1 in ((0, .2, 1.12), (.42, .75, 1.05), (.80, .85, .72), (1.04, .4, .2))]
            b.tube('mouth_' + n, lipr, lambda k, d=d: np.where((np.abs(k.n @ d) < .55)[..., None], hide(k)[0], gum(k)) if False else mix(gum(k), hide(k)[0], smooth(.25, .6, k.n @ d)), cut=c, share='lip%d' % (r > 3), flags=WEAK)
            for j in range(-2, 3):
                o = base + x * j * r * .36 + d * .9 + f * sg * r * .02
                b.spike('mouth_' + n, o, o + d * r * .62 - f * sg * r * .24, r * .13, bn, ivory, n=5, cut=c, share='fang%d' % (r > 3), steps=2, up=f)
    b.tube('fluke', blade([(0, .6, tl[8] - 2), (0, 4.6, tl[8] - 8), (0, 7.6, tl[8] - 15)], [1.6, 4.6, .4], [.7, .4, .06], 't8', up=(1, 0, 0), n=8), hide, cut=cuts[8])
    return b.build()


if __name__ == '__main__':
    make()
