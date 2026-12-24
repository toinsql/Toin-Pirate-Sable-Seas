from sculpt import *

RINGS = 9


def make():
    """Medusa-Lanterna: a drifting chapel of jelly. The bell is a trampoline and its lamps answer to touch."""
    b = Beast('medusa', density=6, atlas=1024, reach=12, ao=.5)
    b.bone('root', None, (0, 0, 0))
    b.bone('bell', 'root', (0, 3, 0))
    for i in range(12):
        a = i * math.pi / 6
        b.bone(f'hem{i}', 'bell', (9.6 * math.sin(a), -.5, 9.6 * math.cos(a)))
    b.bone('heart', 'root', (0, 2.5, 0))
    for i in range(4):
        for j in range(6):
            b.bone(f'a{i}_{j}', 'root' if j == 0 else f'a{i}_{j-1}', (60 + 14 * i, 0, -4.4 * j))
    for i in range(12):
        for j in range(4):
            b.bone(f'f{i}_{j}', 'root' if j == 0 else f'f{i}_{j-1}', (60 + 8 * i, 0, -200 - 8 * j))

    def bell(k):
        a = k.a * 2 * math.pi
        t = k.s
        n = fbm(k.p, .2, 4, 4)
        rib = np.abs(np.sin(a * 6))
        c = ramp(.30 + .45 * t + .45 * (n - .5) + .08 * (k.r - .5), ['#3a1a6a', '#6a34b0', '#a45ae0', '#e08cf0', '#ffd0f4'], 9)
        g = np.zeros(c.shape)
        line = rib < .07
        c = mix(c, rgb('#ffe8ff'), line)
        g[line] = rgb('#c878ff') * .55
        d, _, who = cells(k.l * .5, k.arc * .5, 8)
        lamp = (d < .20) & (who > .5) & (t > .1)
        c = mix(c, rgb('#fff4c8'), lamp)
        g[lamp] = rgb('#ffd878') * .95
        hem = t > .93
        g[hem] = rgb('#ff9adf') * .5
        return c, g, np.clip(.52 + .22 * (t > .9) + .25 * line + .35 * lamp + .10 * (1 - rib), 0, 1)
    cut = [b.cut() for _ in range(4)]
    # Twelve lobes so that the hem can ripple; each lobe is a wedge of the dome
    n = 24
    prof = [(9.0, .05), (8.7, 2.6), (7.7, 5.3), (6.0, 7.6), (3.8, 9.2), (1.6, 10.0), (-.5, 10.1), (-1.6, 9.2)]
    rs = []
    for i, (y, r) in enumerate(prof):
        rs.append(Ring((0, y, 0), ellipse(r, r, n=n), 'bell', up=(0, 0, 1), t=(0, -1, 0)))
    b.tube('bell', rs, bell, cut=[cut[0]] * 4 + [cut[1]] * 3, flags=TRANSLUCENT)
    # Skirt: short flaps that open and close with each beat
    for i in range(12):
        a = i * math.pi / 6
        o = np.array([math.sin(a), 0, math.cos(a)])
        b.tube('hem', blade([o * 9.5 + (0, -.4, 0), o * 10.3 + (0, -2.2, 0), o * 9.9 + (0, -4.2, 0), o * 9.0 + (0, -5.6, 0)], [2.5, 2.3, 1.6, .2], [.26, .2, .14, .04], f'hem{i}', up=o, n=6),
               lambda k: (ramp(.5 + .4 * k.s + .15 * (k.r - .5), ['#6a34b0', '#c070ec', '#ffd0f4'], 6), rgb('#ff9adf') * .5 * (k.s > .7)[..., None], .62 - .15 * k.s), cut=cut[1], share='hem', flags=TRANSLUCENT)

    def heart(k):
        n = fbm(k.p, .7, 3, 4)
        c = ramp(.5 + .8 * (n - .5), ['#ff5a8a', '#ff9a6a', '#ffd878', '#fff6d0'], 7)
        return c, c * (.55 + .4 * n)[..., None]
    for i in range(4):
        a = i * math.pi / 2 + .4
        o = np.array([math.sin(a), 0, math.cos(a)])
        rs = []
        for t in np.linspace(0, 2 * math.pi, 9):
            rs.append(Ring(o * (3.0 + 1.9 * math.cos(t)) + np.array([0, 3.4 + .9 * math.sin(t), 0]), ellipse(.75, .75, n=6), 'heart', up=(0, 1, 0), t=o * -math.sin(t) + np.array([0, .5 * math.cos(t), 0])))
        b.tube('heart', rs, heart, cut=cut[2], share='heart', flags=WEAK, ends=(False, False))
    b.tube('stem', [Ring((0, 4.5, 0), ellipse(3.0, 3.0, n=10), 'heart', up=(0, 0, 1)), Ring((0, 1, 0), ellipse(2.4, 2.4, n=10), 'heart', up=(0, 0, 1)), Ring((0, -3, 0), ellipse(1.5, 1.5, n=10), 'heart', up=(0, 0, 1)), Ring((0, -5, 0), ellipse(.8, .8, n=10), 'heart', up=(0, 0, 1))],
           lambda k: (ramp(.5 + .5 * np.sin(k.l * 2 + 3 * fbm(k.p, .6, 2, 3)), ['#8a3ac0', '#e07ad8', '#ffc8d8'], 6), rgb('#e060c0') * .3 * np.ones(k.p.shape)), cut=cut[2])

    def lace(k):
        fr = np.sin(k.a * 2 * math.pi * 3 + k.l * 2.4)
        c = ramp(.45 + .35 * fr + .3 * (fbm(k.p, .8, 5, 3) - .5), ['#7a3ac8', '#d070e8', '#ffb8e8', '#fff0fa'], 7)
        g = np.where((fr > .8)[..., None], rgb('#ff9ae0') * .5, 0)
        return c, g, .82 - .3 * k.s
    for i in range(4):
        rs = [Ring((60 + 14 * i, 0, -4.4 * j), ellipse(1.7 * (1 - j / 6.4) + .1, .75 * (1 - j / 6.4) + .08, n=8), f'a{i}_{min(j, 5)}', t=(0, 0, -1)) for j in range(7)]
        rs[-1].c = np.array([60 + 14 * i, 0, -4.4 * 5 - 3.2])
        b.tube('lace', rs, lace, cut=cut[3], share='lace', flags=TRANSLUCENT)

    def thread(k):
        bead = np.abs(np.sin(k.l * 1.3)) > .9
        c = ramp(.4 + .4 * k.s, ['#b060e8', '#f0a0f0'], 4)
        return mix(c, rgb('#fff0b0'), bead), np.where(bead[..., None], rgb('#ffd878') * .9, rgb('#a040e0') * .25)
    for i in range(12):
        rs = [Ring((60 + 8 * i, 0, -200 - 8 * j), ellipse(.24 - .04 * j, .24 - .04 * j, n=5), f'f{i}_{min(j, 3)}', t=(0, 0, -1)) for j in range(5)]
        b.tube('thread', rs, thread, cut=cut[3], share='thread', density=4)
    return b.build()


if __name__ == '__main__':
    make()
