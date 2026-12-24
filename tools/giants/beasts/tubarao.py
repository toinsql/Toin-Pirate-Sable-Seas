from sculpt import *


def make():
    """Tubarao-Constelacao: a whale shark that carries the night sky on its back."""
    b = Beast('tubarao', density=6, atlas=1024, reach=10)
    b.bone('root', None, (0, 0, 0))
    b.bone('head', 'root', (0, 0, 14))
    b.bone('jaw', 'head', (0, -1.6, 17))
    prev = 'root'
    for i, z in enumerate((-3, -10, -17, -23)):
        b.bone(f't{i}', prev, (0, 0, z))
        prev = f't{i}'
    b.bone('fluke', 't3', (0, .2, -27.5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 'root', (5.8 * q, -3, 7))
        b.bone('fin2_' + s, 'fin_' + s, (11.5 * q, -5, 2.5))
        b.bone('hip_' + s, 't1', (3 * q, -2.4, -13.5))
    b.bone('dorsal', 'root', (0, 5.8, -3))
    spine = [('head', 14), ('root', 12), ('t0', -3), ('t1', -10), ('t2', -17), ('t3', -23), ('fluke', -27.5)]

    night = ['#070a1e', '#0d1436', '#152250', '#223a72', '#3c5f98']
    pale = ['#8a9ab8', '#bccadc', '#e4ecf2', '#fbfdfd']
    rnd = np.random.default_rng(11)
    # Star map: bright stars joined by thin lines, drawn over the back
    stars = np.array([(rnd.uniform(-1, 1), z + rnd.uniform(-1.1, 1.1)) for z in np.arange(-24, 19, 1.9)])
    size = rnd.uniform(.22, .55, len(stars))

    def sky(k, whole=True):
        n = fbm(k.p, .15, 6, 5)
        fine = fbm(k.p, .8, 2, 3)
        t = .30 + .75 * (n - .5) + .22 * (fine - .5) + .16 * k.n[..., 1] + .08 * (k.r - .5)
        c = ramp(t, night, 9)
        neb = smooth(.52, .70, fbm(k.p, .11, 31, 4))
        c = mix(c, ramp(.4 + .8 * (fine - .5) + .2 * (k.r - .5), ['#3a1a5e', '#6a2f8c', '#a14aa0', '#e07ab0'], 6), neb * .55)
        g = neb[..., None] * rgb('#4a1f6a') * .35
        # The checkerboard of the living animal, in rows of dots
        u, v = (k.p[..., 2] / 1.45), (k.arc / 1.45)
        d = np.hypot((u % 1) - .5, (v % 1) - .5)
        dot = (d < .17) & (k.n[..., 1] > -.25)
        c = mix(c, ramp(.7 + .4 * (k.r - .5), pale, 4), dot)
        g[dot] = rgb('#a8c8ff') * .30
        if whole:
            x = k.p[..., 0] / 6.6
            z = k.p[..., 2]
            top = k.n[..., 1] > -.1
            for i in range(len(stars)):
                sx, sz = stars[i]
                r = np.hypot((x - sx * .85) * 6.6, z - sz)
                on = (r < size[i]) & top
                ray = ((np.abs((x - sx * .85) * 6.6) < .11) | (np.abs(z - sz) < .11)) & (r < size[i] * 2.4) & top
                c = mix(c, rgb('#fff6d8'), on | ray)
                g[on | ray] = rgb('#ffe9a8') * .95
                if i and i % 5:
                    ax, az = stars[i - 1][0] * .85 * 6.6, stars[i - 1][1]
                    bx, bz = sx * .85 * 6.6, sz
                    px, pz = x * 6.6 - ax, z - az
                    L = (bx - ax) ** 2 + (bz - az) ** 2
                    h = np.clip((px * (bx - ax) + pz * (bz - az)) / L, 0, 1)
                    line = (np.hypot(px - h * (bx - ax), pz - h * (bz - az)) < .10) & top
                    c = mix(c, rgb('#9fc4ff'), line)
                    g[line] = rgb('#5f9cff') * .7
        belly = smooth(-.35, -.62, k.n[..., 1])
        c = mix(c, ramp(.6 + .5 * (fine - .5), pale, 6), belly)
        return c, g * (1 - belly)[..., None]
    cuts = [b.cut() for _ in range(6)]
    keys = [(21.5, .4, 5.4, 1.4, 1.2, 3.0), (20, .4, 6.3, 2.4, 2.0, 2.8), (16, .5, 6.9, 3.8, 3.2, 2.5), (10, .5, 6.9, 5.0, 4.1, 2.3), (4, .5, 6.6, 5.8, 4.3, 2.2), (-3, .4, 5.8, 5.6, 3.9, 2.2), (-10, .3, 4.3, 4.3, 3.0, 2.1), (-17, .2, 2.7, 2.8, 2.1, 2.1), (-23, .2, 1.5, 1.6, 1.4, 2), (-27, .2, 1.0, 1.0, 1.0, 2), (-28.5, .2, .4, .5, .5, 2)]
    b.tube('body', along(keys, [21.5, 19.5, 16.5, 13, 9, 4.5, 0, -4.5, -9, -13.5, -18, -22.5, -26, -28.5], spine, n=18), sky, cut=[cuts[0]] * 3 + [cuts[1]] * 2 + [cuts[2]] * 2 + [cuts[3]] * 2 + [cuts[4]] * 2 + [cuts[5]] * 2, ribs=dict(thick=.35, reach=.75))
    b.tube('jaw', along([(21.2, -1.3, 5.2, .5, .7, 3), (18.5, -1.7, 5.9, .6, 1.5, 2.8), (15, -2.2, 5.4, .8, 1.8, 2.5), (12.5, -2.6, 3.6, .6, 1.2, 2.2)], [21.2, 18.5, 15, 12.5], [('jaw', 60)], n=12), lambda k: sky(k, False), cut=cuts[0])
    b.tube('gullet', [Ring((0, -.4, 21.0), ellipse(4.6, .75, n=10, power=3), 'head'), Ring((0, -.4, 21.9), ellipse(4.2, .5, n=10, power=3), 'head')], lambda k: ramp(.3 + .4 * (k.r - .5) + .3 * np.sin(k.arc * 5), ['#10060f', '#3a1226', '#7a2a3a'], 4), cut=cuts[0])
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye', (6.5 * q, .5, 18.8), .52, 'head', eye('#b8d4ff', glow=.35), to=(q, 0, .3), n=8, m=5, cut=cuts[0], share='eye', density=10, flags=WEAK)
        b.tube('fin', blade([(5 * q, -2.7, 7.5), (8.6 * q, -3.9, 6.2), (12.5 * q, -5.3, 2.8), (16 * q, -6.7, -2.2), (17.8 * q, -7.5, -6)], [2.9, 2.9, 2.3, 1.3, .1], [.85, .62, .42, .25, .05], lambda j: [('root', 'fin_' + s, .4), ('fin_' + s, None, 1), ('fin_' + s, 'fin2_' + s, .5), ('fin2_' + s, None, 1), ('fin2_' + s, None, 1)][j], n=8), lambda k: sky(k, False), cut=cuts[1], share='fin')
        b.tube('hip', blade([(2.6 * q, -1.9, -13), (4.6 * q, -3.0, -14.6), (6.2 * q, -4.0, -17)], [1.5, 1.2, .1], [.4, .28, .05], 'hip_' + s, n=6), lambda k: sky(k, False), cut=cuts[3], share='hip')
        for i in range(5):
            b.tube('ridge', [Ring((q * (2.2 + .9 * i * .2), 4.9 - i * .95, 8), ellipse(.05, .05, n=5), 'root'), Ring((q * (3.0 + i * .85), 4.9 - i * 1.0, 2), ellipse(.28, .30, n=5), 'root'), Ring((q * (2.4 + i * .7), 4.2 - i * .9, -8), ellipse(.05, .05, n=5), 't1')][0:0] or
                   [Ring((q * 6.95, .9, 10), ellipse(.05, .05, n=5), 'root'), Ring((q * 6.5, .8, 0), ellipse(.34, .34, n=5), 'root'), Ring((q * 4.0, .6, -11.5), ellipse(.05, .05, n=5), 't1')], lambda k: sky(k, False), cut=cuts[2], share='ridge') if i == 0 else None
    b.tube('dorsal', blade([(0, 5.2, -2.6), (0, 8.4, -4.2), (0, 11.4, -6.6), (0, 13.2, -9)], [2.9, 2.2, 1.3, .1], [.62, .42, .26, .05], 'dorsal', up=(1, 0, 0), n=8), lambda k: sky(k, False), cut=cuts[2])
    b.tube('dorsal', blade([(0, 2.4, -17), (0, 4.4, -18.6), (0, 5.6, -20.4)], [1.3, .9, .1], [.3, .2, .05], 't2', up=(1, 0, 0), n=6), lambda k: sky(k, False), cut=cuts[4])
    b.tube('fluke', blade([(0, .4, -27), (0, 4.6, -29.6), (0, 9.4, -33.2), (0, 13.6, -37.6)], [1.9, 2.2, 1.5, .1], [.62, .42, .26, .05], 'fluke', up=(1, 0, 0), n=8), lambda k: sky(k, False), cut=cuts[5])
    b.tube('fluke', blade([(0, 0, -27), (0, -2.8, -28.8), (0, -5.8, -31.2), (0, -8.2, -33.8)], [1.6, 1.7, 1.1, .1], [.55, .36, .22, .05], 'fluke', up=(1, 0, 0), n=8), lambda k: sky(k, False), cut=cuts[5])
    return b.build()


if __name__ == '__main__':
    make()
