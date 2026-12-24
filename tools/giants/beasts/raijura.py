from sculpt import *

N, SEG = 34, 2.6


def make():
    """Raijura: an oarfish that eats storms. Mirror flanks, a mane of red lightning, and a crown that hums."""
    b = Beast('raijura', density=7, atlas=1024, reach=6)
    b.bone('root', None, (0, 0, 0)); b.bone('head', 'root', (0, 0, 0)); b.bone('jaw', 'head', (0, -1.6, 1.8))
    prev, joints = 'root', [('head', 1.6)]
    for i in range(N):
        b.bone(f's{i}', prev, (0, 0, -i * SEG)); joints.append((f's{i}', -i * SEG)); prev = f's{i}'
    for i in range(5):
        b.bone(f'plume{i}', 'head', (0, 2.8, 1.2 - i * .5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('oar_' + s, 's2', (1.2 * q, -2.6, -2.2 * SEG)); b.bone('oar2_' + s, 'oar_' + s, (2.2 * q, -9.0, -2.6 * SEG))
        b.bone('oar3_' + s, 'oar2_' + s, (2.6 * q, -15.0, -3.2 * SEG))
    steel = ['#1a2430', '#34485c', '#5d7a92', '#8fb0c4', '#c2dbe4', '#f2fbff']
    red = ['#3a0418', '#8a0c2c', '#d81e3a', '#ff5a4a', '#ffb08a']

    def coat(k):
        n = fbm(k.p, .35, 4, 4)
        t = .52 + .5 * (n - .5) + .16 * (k.r - .5) + .20 * k.n[..., 1]
        # Hammered silver
        d, e, who = cells(k.l * 1.1, k.arc * 1.1, 5)
        t = t + .16 * (who - .5) - .12 * (e < .1)
        c = ramp(t, steel, 11)
        # Storm script: dark forks across each flank
        w = np.abs(((k.l / 5.2) % 1) - .5) * 2
        y = k.p[..., 1]
        zig = np.abs(y - 1.7 * np.sin(k.l * 1.9) * .5 - (w - .5) * 2.4)
        fork = zig < .22
        c = mix(c, rgb('#101a34'), zig < .5)
        c = mix(c, rgb('#c8f4ff'), fork)
        g = np.where(fork[..., None], rgb('#4ac8ff') * .95, 0)
        line = np.abs(y) < .16
        c = mix(c, rgb('#28407a'), line)
        return c, g
    L = N * SEG
    keys = [(1.8, 0, 1.3, 2.5, 2.4, 2.4), (0, 0, 1.5, 3.0, 2.9, 2.4), (-8, 0, 1.65, 3.7, 3.6, 2.4), (-24, 0, 1.65, 3.8, 3.7, 2.4), (-50, 0, 1.35, 3.2, 3.1, 2.4), (-72, 0, .85, 2.0, 1.9, 2.4), (-L, 0, .15, .3, .3, 2)]
    zs = [1.8] + [-(i * SEG) for i in range(N + 1)]
    cuts = [b.cut() for _ in range(12)]
    rings = along(keys, zs, joints, n=12)
    b.tube('body', rings, coat, cut=[cuts[min(11, i // 3)] for i in range(len(rings) - 1)], ribs=dict(thick=.4, reach=.95))

    def mane(k):
        fork = np.abs(np.sin(k.a * 2 * math.pi * 4 + k.s * 4)) < .25
        c = ramp(.25 + .6 * k.s + .2 * (k.r - .5), red, 7)
        return mix(c, rgb('#ffe0c8'), fork & (k.s > .5)), rgb('#ff3a3a') * (.25 + .45 * k.s)[..., None], .9 - .35 * k.s
    for i in range(0, N - 2):
        z = -i * SEG - .3
        top = float(np.interp(-z, [-k[0] for k in keys], [k[3] for k in keys]))
        h = float(np.interp(i, [0, 3, 14, N - 3], [2.4, 3.4, 2.6, 1.0]))
        b.tube('mane', blade([(0, top - .3, z), (0, top + h * .55, z - 1.0), (0, top + h, z - 2.3)], [1.5, 1.35, .35], [.22, .15, .04], f's{i}', up=(1, 0, 0), n=6), mane, cut=cuts[min(11, i // 3)], share='mane%d' % (i % 3), flags=TRANSLUCENT)
    hc = b.cut()

    def face(k):
        c, g = coat(k)
        n = fbm(k.p, .9, 3, 4)
        c = mix(ramp(.45 + .6 * (n - .5) + .2 * k.n[..., 1], steel, 9), ramp(.5 + .6 * (n - .5), red, 6), smooth(.3, .8, k.n[..., 1]))
        return c, g * 0
    b.tube('head', along([(-.4, 0, 1.5, 3.0, 2.6, 2.4), (2.2, .2, 1.9, 3.0, 1.9, 2.4), (4.6, 0, 1.7, 2.1, 1.4, 2.4), (6.6, -.3, 1.2, 1.2, 1.0, 2.3), (7.6, -.4, .7, .7, .6, 2)], [-.4, 1.2, 2.8, 4.4, 6, 7.6], [('head', 60)], n=14), face, cut=hc)
    b.tube('jaw', along([(1.4, -2.0, 1.3, .4, .8, 2.2), (4.4, -2.0, 1.4, .4, .9, 2.2), (6.8, -1.7, .9, .35, .6, 2.1), (7.8, -1.5, .3, .2, .2, 2)], [1.4, 3.2, 5, 6.6, 7.8], [('jaw', 60)], n=10), face, cut=hc)
    ivory = lambda k: ramp(.4 + .6 * k.s, ['#8ab0c0', '#e0f8ff', '#ffffff'], 4)
    for q in (1, -1):
        for j, z in enumerate((6.8, 5.6, 4.4, 3.2)):
            b.spike('tooth', ((.8 + .2 * j) * q, -.9, z), ((.85 + .2 * j) * q, -2.0, z + .1), .2, 'head', ivory, cut=hc, share='tooth', n=4, up=(0, 0, 1), steps=2)
        b.ball('eye', (1.75 * q, .75, 3.4), 1.05, 'head', eye('#fff06a', glow=1.0), to=(q, .05, .3), n=12, m=7, cut=hc, share='eye', density=10, flags=WEAK)
        s = 'l' if q > 0 else 'r'

        def oar(k):
            tip = k.s > .82
            c = mix(ramp(.3 + .4 * k.s + .2 * (k.r - .5), red, 6), rgb('#fff0b0'), tip)
            return c, np.where(tip[..., None], rgb('#ffe060') * .9, 0)
        b.tube('oar', [Ring((1.2 * q, -2.6, -2.2 * SEG), ellipse(.4, .4, n=6), 'oar_' + s, up=(0, 0, 1)), Ring((1.8 * q, -6, -2.4 * SEG), ellipse(.24, .24, n=6), 'oar_' + s, up=(0, 0, 1)), Ring((2.2 * q, -9, -2.6 * SEG), ellipse(.2, .2, n=6), 'oar_' + s, up=(0, 0, 1), bone2='oar2_' + s, w=.5), Ring((2.5 * q, -12.5, -2.9 * SEG), ellipse(.18, .18, n=6), 'oar2_' + s, up=(0, 0, 1)), Ring((2.6 * q, -15, -3.2 * SEG), ellipse(.35, .3, n=6), 'oar3_' + s, up=(0, 0, 1)), Ring((2.7 * q, -17.4, -3.4 * SEG), ellipse(1.3, .3, n=6), 'oar3_' + s, up=(0, 0, 1)), Ring((2.7 * q, -20, -3.6 * SEG), ellipse(.1, .05, n=6), 'oar3_' + s, up=(0, 0, 1))], oar, cut=hc, share='oar')
    # The crown: five plumes with an ember each
    for i in range(5):
        lean = i - 2
        pts = [(0, 2.6, 1.6 - i * .5), (.35 * lean, 6.4, 1.2 - i * 1.0), (.8 * lean, 10.6, -.6 - i * 1.6), (1.1 * lean, 13.6 - i * .5, -4.4 - i * 1.9)]
        b.tube('plume', [Ring(p, ellipse(r, r, n=6), f'plume{i}', up=(0, 0, 1)) for p, r in zip(pts, (.4, .26, .2, .14))], lambda k: (ramp(.4 + .6 * k.s, red, 5), rgb('#ff3a3a') * .3 * np.ones(k.p.shape)), cut=hc, share='plume')
        b.ball('ember', pts[-1], .75, f'plume{i}', lambda k: (ramp(.5 + .5 * k.s, ['#ffb03a', '#fff0a0', '#ffffff'], 4), rgb('#ffe27a') * np.ones(k.p.shape)), n=8, m=5, cut=hc, share='ember')
    return b.build()


if __name__ == '__main__':
    make()
