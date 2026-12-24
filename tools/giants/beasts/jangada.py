from sculpt import *


def make():
    """What was left of somebody's ship."""
    b = Beast('jangada', density=9, atlas=1024, reach=5)
    b.bone('root', None, (0, 0, 0)); b.bone('rag', 'root', (0, 7.6, -.8)); b.bone('rag2', 'rag', (0, 5.2, -.6))

    def log(k):
        g = fbm(k.p * np.array([1, 1, .2]), 1.1, 6, 4)
        c = ramp(.5 + .6 * (g - .5) + .14 * (k.r - .5) + .1 * k.n[..., 1], ['#1c130c', '#4a3622', '#7c5e3c', '#a98a5c', '#d0b484'], 8)
        weed = (fbm(k.p, .6, 12, 3) > .60) & (k.p[..., 1] < .1)
        c = mix(c, ramp(.3 + .6 * k.r, ['#1a3a1e', '#3c7a3a', '#74b45a'], 4), weed)
        end = (np.minimum(k.s, 1 - k.s) < .004)
        return mix(c, rgb('#d8bc88'), end)
    rnd = np.random.RandomState(5)
    for i in range(8):
        x = -4.55 + i * 1.3
        a, e = -4.6 + rnd.uniform(-.9, .6), 4.6 + rnd.uniform(-.6, .9)
        r = .66 + rnd.uniform(-.05, .07)
        b.tube('raft', [Ring((x, .05, a), ellipse(r, r, n=8), 'root'), Ring((x + rnd.uniform(-.1, .1), .1, 0), ellipse(r, r, n=8), 'root'), Ring((x, .05, e), ellipse(r * .95, r * .95, n=8), 'root')], log)
    rope = lambda k: ramp(.5 + .4 * np.sin(k.l * 9 + k.a * 6), ['#5a4420', '#a8874a', '#dcc080'], 5)
    for z in (-3, 3):
        b.tube('raft', [Ring((-5.3, .75, z), ellipse(.22, .2, n=6), 'root'), Ring((0, .84, z), ellipse(.22, .2, n=6), 'root'), Ring((5.3, .75, z), ellipse(.22, .2, n=6), 'root')], rope, share='rope')
    b.tube('mast', [Ring((0, .4, -1), ellipse(.26, .26, n=7), 'root', up=(0, 0, 1)), Ring((.2, 8.6, -.9), ellipse(.18, .18, n=7), 'root', up=(0, 0, 1))], log)
    b.tube('mast', [Ring((-2.5, 7.4, -.7), ellipse(.13, .13, n=5), 'root'), Ring((2.6, 7.9, -.7), ellipse(.13, .13, n=5), 'root')], log)

    def shirt(k):
        n = fbm(k.p, .8, 9, 4)
        stripe = np.abs((k.p[..., 1] * .9) % 1 - .5) < .24
        c = mix(ramp(.6 + .5 * (n - .5), ['#8a8068', '#d0c6a4', '#f6efd4'], 5), ramp(.5 + .5 * (n - .5), ['#5a1a1a', '#a03030', '#d85a48'], 5), stripe)
        tear = fbm(k.p * np.array([2, .5, 1]), .8, 13, 3)
        return c, np.zeros(k.p.shape), np.where(tear < .24 + .36 * smooth(.6, 1, k.s), 0., 1.)
    b.tube('rag', [Ring((0, 7.6, -.6), ellipse(2.3, .06, n=8, power=3), 'rag', up=(0, 0, 1), t=(0, -1, 0)), Ring((0, 5.6, -.3), ellipse(2.3, .06, n=8, power=3), 'rag', up=(0, 0, 1), t=(0, -1, 0), bone2='rag2', w=.4), Ring((-.3, 3.6, -.5), ellipse(1.9, .05, n=8, power=3), 'rag2', up=(0, 0, 1), t=(0, -1, 0))], shirt, density=12)
    sq = lambda w: np.array([(-w, w), (0, w), (w, w), (w, 0), (w, -w), (0, -w), (-w, -w), (-w, 0)], float)
    crate = lambda k: mix(log(k), ramp(.5 + .4 * k.r, ['#5a3208', '#c08a2a', '#f4cf5a'], 4), np.minimum(k.s, 1 - k.s) < .09)
    for i, (x, z, w, a) in enumerate(((-3.6, -2.4, .7, .3), (3.7, 2.6, .8, -.4))):
        o, t = np.array([x, .75 + w, z]), np.array([math.sin(a), 0, math.cos(a)])
        b.tube(f'crate{i}', [Ring(o - t * w, sq(w), 'root', t=t), Ring(o + t * w, sq(w), 'root', t=t)], crate, cut=b.cut(), share='crate', hard=True, density=12)
    hoop = lambda k: mix(log(k), rgb('#3a3e44'), (np.abs(k.s - .2) < .04) | (np.abs(k.s - .8) < .04))
    b.tube('crate2', [Ring((3.4, .7, -2.6), ellipse(.55, .55, n=9), 'root', up=(0, 0, 1)), Ring((3.4, 1.5, -2.6), ellipse(.74, .74, n=9), 'root', up=(0, 0, 1)), Ring((3.4, 2.3, -2.6), ellipse(.55, .55, n=9), 'root', up=(0, 0, 1))], hoop, cut=b.cut(), density=12)
    return b.build()


if __name__ == '__main__':
    make()
