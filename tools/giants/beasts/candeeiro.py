from sculpt import *


def make():
    """Candeeiro do Abismo: from far away, a lighthouse. From close by, teeth."""
    b = Beast('candeeiro', density=6, atlas=1024, reach=9)
    b.bone('root', None, (0, 0, 0)); b.bone('head', 'root', (0, 0, 1)); b.bone('jaw', 'head', (0, -5.5, 2)); b.bone('lip', 'head', (0, 5, 12))
    for i in range(3):
        b.bone(f't{i}', 'root' if i == 0 else f't{i-1}', (0, 0, -9 - 6 * i))
    b.bone('fan', 't2', (0, 0, -25))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 'root', (9 * q, -3, -4)); b.bone('eye_' + s, 'head', (6.2 * q, 7.2, 8))
    pts = [(0, 9.6, 3), (0, 14, 3.6), (0, 18.6, 5.2), (0, 23, 8.2), (0, 26.6, 12.4), (0, 28.6, 17.4), (0, 28.4, 22.4)]
    for i in range(6):
        b.bone(f'rod{i}', 'head' if i == 0 else f'rod{i-1}', pts[i])
    b.bone('lamp', 'rod5', pts[6])
    deep = ['#050409', '#110c16', '#241722', '#3e2830', '#64443e', '#94705a']

    def hide(k):
        n = fbm(k.p, .28, 4, 5)
        d, e, w = cells(k.l * .62, k.arc * .62, 6)
        t = .34 + .9 * (n - .5) + .12 * (w - .5) - .18 * (e < .09) + .12 * (k.r - .5) + .12 * k.n[..., 1]
        c = ramp(t, deep, 10)
        wart = (d < .22) & (w > .74)
        c = mix(c, ramp(.7 + .5 * (k.r - .5), deep, 4), wart)
        # Lateral line of cold lights
        dd, _, ww = cells(k.l * .32, k.arc * .32, 15)
        dot = (dd < .09) & (ww > .55)
        c = mix(c, rgb('#a0fff0'), dot)
        sc = marks(k, 4.5, 8, .12, .3)
        c = mix(c, rgb('#b89a8a'), sc * .6)
        return c, np.where(dot[..., None], rgb('#4af0d8') * .95, 0)
    cuts = [b.cut() for _ in range(6)]
    keys = [(8, 1, 9.6, 8.6, 5.2, 2.2), (3, 1, 11.4, 10.0, 9.4, 2.2), (-3, .6, 11.6, 9.8, 10.0, 2.2), (-9, .3, 9.4, 8.0, 7.8, 2.1), (-15, 0, 6.2, 5.6, 5.2, 2.1), (-21, 0, 3.6, 3.8, 3.4, 2.1), (-25.5, 0, 1.8, 2.6, 2.4, 2.1)]
    b.tube('body', along(keys, [3, 0, -3, -6, -9, -12, -15, -18, -21.5, -25.5], [('root', 40), ('t0', -9), ('t1', -15), ('t2', -21)], n=18), hide, cut=[cuts[1]] * 2 + [cuts[2]] * 3 + [cuts[3]] * 4, ribs=dict(thick=.3, reach=.9))

    def maw(k):
        c, g = hide(k)
        gum = k.n[..., 1] < -.35
        n = fbm(k.p, .7, 9, 4)
        c = np.where(gum[..., None], ramp(.4 + .7 * (n - .5), ['#1a040c', '#4a0f22', '#8a2a3a', '#c85a5a'], 6), c)
        return c, g * (~gum)[..., None]
    b.tube('head', along([(3, 1, 11.4, 10.0, 2.0, 2.2), (8, 1.4, 11.0, 8.8, 1.8, 2.3), (12, 2.0, 9.2, 6.4, 1.8, 2.4), (15, 2.6, 6.6, 3.6, 1.8, 2.4), (16.6, 2.8, 4.2, 1.8, 1.4, 2.3)], [3, 5.4, 8, 10.6, 13, 15, 16.6], [('head', 60)], n=16), maw, cut=cuts[0])

    def low(k):
        c, g = hide(k)
        gum = k.n[..., 1] > .35
        n = fbm(k.p, .7, 5, 4)
        c = np.where(gum[..., None], ramp(.4 + .7 * (n - .5), ['#1a040c', '#4a0f22', '#8a2a3a', '#c85a5a'], 6), c)
        return c, g * (~gum)[..., None]
    b.tube('jaw', along([(0, -4.6, 10.4, 1.4, 5.4, 2.2), (6, -5.4, 11.6, 1.2, 5.6, 2.3), (12, -5.4, 10.4, 1.0, 4.6, 2.4), (16.4, -4.6, 7.6, .9, 3.0, 2.4), (19, -4.0, 4.6, .7, 1.6, 2.3)], [0, 3, 6, 9.4, 12.6, 15.6, 17.6, 19], [('jaw', 60)], n=16), low, cut=cuts[0])
    glass = lambda k: (ramp(.25 + .75 * k.s + .12 * (k.r - .5), ['#6a7a5a', '#b8c89a', '#eef4d0', '#ffffff'], 6), rgb('#b8ffd8') * (.18 * k.s)[..., None])
    rs = np.random.RandomState(5)
    for q in (1, -1):
        for j, (x, z) in enumerate([(1.4, 16.4), (3.6, 15.6), (5.6, 14.2), (7.4, 12.2), (8.8, 9.6), (9.7, 6.6), (10.2, 3.6)]):
            h = (5.0, 7.6, 4.4, 6.6, 3.6, 5.0, 2.6)[j]
            b.spike('fang', (x * q, 1.4, z), (x * 1.06 * q, 1.4 - h, z + 1.6), .55 + .05 * h * .5, 'head', glass, cut=cuts[0], share='fang', n=5, up=(0, 0, 1), bend=(0, 0, .9), steps=3)
        for j, (x, z) in enumerate([(1.0, 18.6), (3.0, 18.0), (5.2, 16.6), (7.4, 14.6), (9.0, 12), (10.2, 8.8), (10.8, 5.4)]):
            h = (6.4, 4.4, 8.6, 5.0, 7.0, 4.0, 3.0)[j]
            b.spike('fang', (x * q, -4.4, z), (x * 1.08 * q, -4.4 + h, z + 1.4), .55 + .05 * h * .5, 'jaw', glass, cut=cuts[0], share='fang', n=5, up=(0, 0, 1), bend=(0, 0, 1.0), steps=3)
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye', (6.3 * q, 7.2, 8.4), 1.5, 'eye_' + s, eye('#e8f0a0', glow=.8), to=(.7 * q, .3, .7), n=12, m=7, cut=cuts[0], share='eye', density=9, flags=WEAK)

        def web(k):
            ray = np.abs(np.sin(k.a * 2 * math.pi * 5)) < .2
            c = mix(ramp(.2 + .6 * k.s + .2 * (k.r - .5), deep, 6), rgb('#c89a7a'), ray)
            return c, np.where((ray & (k.s > .8))[..., None], rgb('#4af0d8') * .8, 0), .95 - .25 * k.s
        b.tube('fin', blade([(9.4 * q, -3, -4), (12.6 * q, -3.6, -5.4), (16 * q, -3.6, -7.8), (18.4 * q, -3, -10.6)], [2.4, 4.0, 4.6, .6], [.7, .4, .24, .06], 'fin_' + s, up=(0, 1, .3), n=8), web, cut=cuts[2], share='fin', flags=TRANSLUCENT)
    b.tube('fan', blade([(0, 0, -25), (0, .4, -29), (0, .8, -33.4), (0, 1, -36.4)], [2.6, 5.4, 6.6, 1.0], [.8, .45, .26, .06], 'fan', up=(1, 0, 0), n=10), web, cut=cuts[3], flags=TRANSLUCENT)
    for i in range(5):
        z = -4 - i * 3.6
        b.spike('spine', (0, 8.6 - i * 1.1, z), (0, 15.4 - i * 1.9, z - 4.4), .55, 'root' if i < 2 else f't{i-2}', lambda k: ramp(.2 + .8 * k.s, deep[1:], 5), n=5, cut=cuts[min(3, 1 + i // 2)], share='spine', up=(0, 0, 1))
    # The rod, bound with old iron, and the lighthouse at its end
    b.tube('rod', [Ring(p, ellipse(r, r, n=7), f'rod{min(i, 5)}') for i, (p, r) in enumerate(zip(pts, (1.5, 1.1, .85, .7, .58, .5, .46)))], lambda k: mix(ramp(.35 + .4 * (fbm(k.p, .9, 3, 3) - .5) + .2 * k.s, deep[1:], 6), rgb('#8a5a30'), np.abs(((k.l / 3.2) % 1) - .5) < .1), cut=cuts[4])
    L = np.array(pts[6]) + np.array([0, -4.2, .8])
    iron = lambda k: ramp(.35 + .5 * (fbm(k.p, 1.1, 3, 3) - .5) + .25 * k.n[..., 1], ['#0e0c0c', '#2e2622', '#5a4634', '#9a7a4a'], 6)
    up = (0, 0, 1)
    b.tube('cage', [Ring(L + (0, 4.6, -.8), ellipse(.3, .3, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, 3.4, 0), ellipse(1.1, 1.1, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, 1.9, 0), ellipse(2.9, 2.9, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, 1.5, 0), ellipse(2.7, 2.7, n=8), 'lamp', up=up, t=(0, -1, 0))], iron, cut=cuts[5], flags=ARMOR)

    def glow(k):
        bar = np.abs(((k.a * 8) % 1) - .5) > .42
        hot = ramp(.6 + .4 * np.cos((k.s - .5) * 3) + .1 * (k.r - .5), ['#e89a2a', '#ffd860', '#fff8d0', '#ffffff'], 5)
        return np.where(bar[..., None], rgb('#2e2622'), hot), np.where(bar[..., None], 0, hot)
    b.tube('lamp', [Ring(L + (0, 1.6, 0), ellipse(2.3, 2.3, n=10), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, 0, 0), ellipse(2.6, 2.6, n=10), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, -2.2, 0), ellipse(2.2, 2.2, n=10), 'lamp', up=up, t=(0, -1, 0))], glow, cut=cuts[5], flags=WEAK)
    b.tube('cage', [Ring(L + (0, -2.0, 0), ellipse(2.7, 2.7, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, -2.6, 0), ellipse(2.8, 2.8, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, -3.6, 0), ellipse(1.2, 1.2, n=8), 'lamp', up=up, t=(0, -1, 0)), Ring(L + (0, -5.0, 0), ellipse(.12, .12, n=8), 'lamp', up=up, t=(0, -1, 0))], iron, cut=cuts[5], flags=ARMOR)
    return b.build()


if __name__ == '__main__':
    make()
