from sculpt import *


def make():
    """Baiacu-Balao: small and smug, until something scares it. Then it is a spiked balloon that floats off with whoever is on top."""
    b = Beast('baiacu', density=7, atlas=1024, reach=7)
    b.bone('root', None, (0, 0, 0))
    b.bone('ball', 'root', (0, 0, 0))
    b.bone('face', 'root', (0, 0, 6.5))
    b.bone('lip', 'face', (0, -.9, 8.6))
    b.bone('tail', 'root', (0, 0, -7))
    b.bone('fan', 'tail', (0, 0, -10.5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 'root', (6.2 * q, -.3, 1))
        b.bone('eye_' + s, 'face', (3.4 * q, 1.8, 7.2))
    b.bone('dors', 'root', (0, 5.4, -4))

    back = ['#5a3208', '#9a5a10', '#d8921c', '#f7c23c', '#ffe78a']
    white = ['#c8c0a8', '#e8e2cc', '#fbf8ea']

    def skin(k):
        n = fbm(k.p, .3, 4, 5)
        fine = fbm(k.p, 1.2, 7, 3)
        c = ramp(.52 + .6 * (n - .5) + .25 * (fine - .5) + .16 * k.n[..., 1] + .07 * (k.r - .5), back, 9)
        d, e, who = cells(k.l * .42, k.arc * .42, 15)
        spot = (d < .20 + .14 * who)
        c = mix(c, ramp(.35 + .4 * (fine - .5), ['#26160a', '#4a2a10', '#6a4016'], 4), spot)
        c = mix(c, rgb('#ffd860'), (d > .24 + .14 * who) & (d < .30 + .14 * who))
        belly = smooth(-.05, -.40, k.n[..., 1] + .5 * (n - .5))
        c = mix(c, ramp(.7 + .5 * (fine - .5) + .1 * (k.r - .5), white, 5), belly)
        blush = np.exp(-(((np.abs(k.p[..., 0]) - 4.2) / 1.2) ** 2 + ((k.p[..., 1] + .2) / 1.0) ** 2 + ((k.p[..., 2] - 6.2) / 1.6) ** 2))
        c = mix(c, rgb('#ff8a5c'), blush * .8)
        return c
    cuts = [b.cut() for _ in range(4)]
    keys = [(7.4, 0, 4.3, 3.7, 3.5, 2.1), (5.5, 0, 5.6, 4.8, 4.8, 2.1), (2.5, 0, 6.6, 5.7, 5.9, 2.1), (-1, 0, 6.6, 5.6, 5.8, 2.1), (-4.5, 0, 5.0, 4.3, 4.2, 2.1), (-7.5, 0, 2.7, 2.6, 2.3, 2)]
    b.tube('ball', along(keys, [7.4, 5.6, 3.4, 1, -1.6, -4.2, -6, -7.5], [('ball', 60)], n=18), skin, cut=[cuts[1]] * 3 + [cuts[2]] * 4, ribs=dict(thick=.3, reach=.8))
    b.tube('face', along([(6.6, 0, 4.4, 3.8, 3.6, 2.1), (8.6, -.1, 3.1, 2.5, 2.4, 2.2), (9.9, -.2, 1.7, 1.2, 1.2, 2.3), (10.4, -.2, 1.0, .7, .7, 2.4)], [6.6, 8.0, 9.2, 10.4], [('face', 60)], n=16), skin, cut=cuts[0])
    lipc = lambda k: ramp(.55 + .3 * k.n[..., 1] + .2 * (k.r - .5), ['#a83a3a', '#e8706a', '#ffb0a0'], 4)
    b.tube('lip', [Ring((1.35 * math.cos(a), -.2 + .85 * math.sin(a), 10.35), ellipse(.42, .42, n=6), 'face' if math.sin(a) > -.3 else 'lip', up=(math.cos(a), math.sin(a), 0), t=(-math.sin(a), math.cos(a), 0)) for a in np.linspace(0, 2 * math.pi, 11)], lipc, cut=cuts[0], ends=(False, False))
    b.tube('teeth', [Ring((0, .05, 9.7), ellipse(.85, .42, n=6, power=4), 'face'), Ring((0, .0, 10.7), ellipse(.75, .3, n=6, power=4), 'face')], lambda k: mix(ramp(.8 + .2 * (k.r - .5), white, 3), rgb('#8a8068'), np.abs(k.p[..., 0]) < .08), cut=cuts[0], hard=True)
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye_' + s, (3.35 * q, 1.75, 7.35), 1.45, 'eye_' + s, eye('#3ad0e8', glow=.35), to=(q * .75, .15, .65), n=12, m=7, cut=cuts[0], share='eye', density=9, flags=WEAK)
        b.tube('fin', blade([(6.1 * q, -.3, .8), (8.2 * q, .1, -.2), (10.2 * q, .4, -1.7), (11.2 * q, .5, -3)], [1.3, 2.0, 1.8, .2], [.4, .28, .18, .05], 'fin_' + s, n=8), lambda k: mix(ramp(.4 + .6 * k.s + .15 * (k.r - .5), back, 6), rgb('#6a3a08'), np.abs(np.sin(k.a * 2 * math.pi * 4)) < .2), cut=cuts[1], share='fin')
    spine = lambda k: ramp(.2 + .8 * k.s + .15 * (k.r - .5), ['#9a5a10', '#f0d8a0', '#ffffff'], 5)
    ga = math.pi * (3 - math.sqrt(5))
    for i in range(46):
        z = 1 - 2 * (i + .5) / 46
        r = math.sqrt(1 - z * z)
        a = ga * i
        d = np.array([r * math.cos(a), r * math.sin(a), z])
        if d[2] > .72 or d[2] < -.78:
            continue
        base = np.array([d[0] * 6.35, d[1] * 5.5, d[2] * 7.2 - .6])
        n = np.array([d[0] / 6.35, d[1] / 5.5, d[2] / 7.2]); n /= np.linalg.norm(n)
        b.spike('spine', base, base + n * 2.0, .42, 'ball', spine, n=5, cut=cuts[2], share='spine', steps=2, up=(0, 0, 1) if abs(n[1]) > .8 else (0, 1, 0), flags=ARMOR)
    b.tube('tail', along([(-6.6, 0, 2.9, 2.7, 2.4, 2), (-9, 0, 1.5, 1.7, 1.5, 2), (-11, 0, .8, 1.1, 1.0, 2)], [-6.6, -8.6, -11], [('tail', 60)], n=10), skin, cut=cuts[3])
    b.tube('fan', blade([(0, 0, -10.6), (0, .1, -12.8), (0, .2, -15.0), (0, .2, -16.4)], [1.2, 2.5, 3.0, .4], [.4, .3, .2, .06], 'fan', up=(1, 0, 0), n=8), lambda k: mix(ramp(.35 + .6 * k.s, back, 6), rgb('#6a3a08'), np.abs(np.sin(k.a * 2 * math.pi * 4)) < .2), cut=cuts[3])
    b.tube('dors', blade([(0, 4.6, -4), (0, 7.0, -5.4), (0, 8.8, -7.2)], [1.5, 1.6, .2], [.36, .24, .05], 'dors', up=(1, 0, 0), n=8), lambda k: mix(ramp(.35 + .6 * k.s, back, 6), rgb('#6a3a08'), np.abs(np.sin(k.a * 2 * math.pi * 4)) < .2), cut=cuts[2])
    return b.build()


if __name__ == '__main__':
    make()
