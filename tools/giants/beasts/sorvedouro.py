from sculpt import *

PETALS = 8


def make():
    """Sorvedouro: the sea has a drain. This is what is at the bottom of it."""
    b = Beast('sorvedouro', density=5, atlas=1024, reach=11)
    b.bone('root', None, (0, 0, 0)); b.bone('throat', 'root', (0, -6, 0)); b.bone('gut', 'throat', (0, -16, 0)); b.bone('foot', 'gut', (0, -26, 0))
    for i in range(PETALS):
        a = (i + .5) * 2 * math.pi / PETALS
        o = np.array([math.sin(a), 0, math.cos(a)])
        b.bone(f'p{i}', 'root', o * 11.5); b.bone(f'q{i}', f'p{i}', o * 19 + (0, 5, 0)); b.bone(f'r{i}', f'q{i}', o * 24.5 + (0, 11.5, 0))
    b.bone('ring1', 'throat', (0, -3, 0)); b.bone('ring2', 'throat', (0, -8, 0)); b.bone('ring3', 'gut', (0, -13, 0))
    for i in range(3):
        for j in range(7):
            b.bone(f'g{i}_{j}', 'throat' if j == 0 else f'g{i}_{j-1}', (70 + 10 * i, 0, -4.2 * j))
    rock = ['#0c1014', '#1c262a', '#344446', '#566a60', '#8a9a7c', '#c8cca0']
    meat = ['#1a0410', '#4a0c22', '#8a1c34', '#c84a4a', '#f08a6a']

    def crust(k):
        n = fbm(k.p, .22, 4, 5)
        d, e, w = cells(k.l * .34, k.arc * .34, 7)
        t = .40 + .8 * (n - .5) + .2 * (w - .5) - .22 * (e < .08) + .1 * (k.r - .5) + .12 * k.n[..., 1]
        c = ramp(t, rock, 10)
        on, sh, pit = barnacles(k, .4, 1.0, 5)
        c = mix(c, ramp(sh, ['#5a5a4a', '#a8a488', '#e8e0c0'], 4), on)
        crack = (e < .06) & (w > .72)
        c = mix(c, rgb('#ff9a4a'), crack)
        return c, np.where(crack[..., None], rgb('#ff6a2a') * .8, 0)

    def gum(k):
        n = fbm(k.p, .4, 9, 4)
        fold = np.sin(k.a * 2 * math.pi * 16 + 3 * n)
        c = ramp(.42 + .7 * (n - .5) + .14 * fold + .1 * (k.r - .5), meat, 9)
        d, _, w = cells(k.l * .5, k.arc * .5, 4)
        c = mix(c, rgb('#ffc8a0'), (d < .14) & (w > .7))
        return c, c * .12
    cuts = [b.cut() for _ in range(10)]
    ring = lambda y, r, bone, b2=None, w=1.0: Ring((0, y, 0), ellipse(r, r, n=24), bone, up=(0, 0, 1), t=(0, -1, 0), bone2=b2, w=w)
    # The trunk goes down into the dark; its wall is a ring of slabs so that the hole is a real hole
    prof = [(1.2, 11.8, 'root', None, 1), (-4, 12.8, 'root', 'throat', .5), (-10, 12.2, 'throat', None, 1), (-16, 10.8, 'throat', 'gut', .5), (-22, 9.4, 'gut', None, 1), (-29, 8.2, 'gut', 'foot', .5), (-36, 10.5, 'foot', None, 1), (-42, 14, 'foot', None, 1)]
    inner = [(1.6, 9.4), (-4, 9.0), (-10, 7.8), (-16, 6.0), (-22, 4.4), (-29, 2.4), (-36, 1.6), (-42, 1.0)]
    M = 12
    for i in range(M):
        a0, a1 = i * 2 * math.pi / M, (i + 1) * 2 * math.pi / M
        rs = []
        for (y, r, bn, b2, w), (yi, ri) in zip(prof, inner):
            f = lambda a, q: np.array([math.sin(a) * q, 0, math.cos(a) * q])
            am = (a0 + a1) / 2
            c = f(am, (r + ri) / 2) + np.array([0, y, 0])
            o, s = f(am, 1), f(am + math.pi / 2, 1)
            P = [f(a0, r), f(am, r / math.cos(math.pi / M) * .985), f(a1, r), f(a1, ri), f(a0, ri)]
            prof2 = np.array([[(p - f(am, (r + ri) / 2)) @ s, (p - f(am, (r + ri) / 2)) @ o] for p in P])
            rs.append(Ring(c, prof2, bn, up=o, t=(0, -1, 0), bone2=b2, w=w))
        def wall(k, am=(a0 + a1) / 2):
            out = k.n[..., 0] * math.sin(am) + k.n[..., 2] * math.cos(am) > .1
            c, g = crust(k); c2, g2 = gum(k)
            return np.where(out[..., None], c, c2), np.where(out[..., None], g, g2)
        b.tube('trunk', rs, wall, cut=cuts[min(8, 0 + i * 3 // M)], share='wall%d' % (i % 3), hard=False)
    tooth = lambda k: ramp(.2 + .8 * k.s + .15 * (k.r - .5), ['#5a4a2a', '#b09a62', '#efe0b0', '#fffbe8'], 6)
    for ringi, (bone, y, r, n, h) in enumerate((('ring1', -3, 9.0, 16, 5.6), ('ring2', -8, 8.0, 14, 5.0), ('ring3', -13, 6.6, 12, 4.4))):
        for i in range(n):
            a = (i + ringi * .5) * 2 * math.pi / n
            o = np.array([math.sin(a), 0, math.cos(a)])
            b.spike('tooth', o * r + (0, y, 0), o * (r - h) + (0, y + 1.6, 0), .95, bone, tooth, n=5, cut=cuts[3 + ringi], share='tooth%d' % ringi, bend=(0, -.7, 0), up=(0, 1, 0))
    # Petals: jaws of rock that open like a flower
    for i in range(PETALS):
        a = (i + .5) * 2 * math.pi / PETALS
        o = np.array([math.sin(a), 0, math.cos(a)])

        def leaf(k, o=o):
            inside = k.n @ np.array([-o[0] * .5, .85, -o[2] * .5]) > .15
            c, g = crust(k); c2, g2 = gum(k)
            return np.where(inside[..., None], c2, c), np.where(inside[..., None], g2, g)
        pts = [o * 10.6 + (0, -.6, 0), o * 15 + (0, 2, 0), o * 19 + (0, 5, 0), o * 22 + (0, 8.4, 0), o * 24.5 + (0, 11.5, 0), o * 27 + (0, 16.5, 0), o * 27.6 + (0, 20, 0)]
        b.tube('petal', blade(pts, [4.4, 5.6, 6.2, 5.6, 4.6, 2.4, .2], [2.2, 2.0, 1.7, 1.4, 1.1, .7, .1], lambda j, i=i: [(f'p{i}', 'root', .5), (f'p{i}', None, 1), (f'p{i}', f'q{i}', .5), (f'q{i}', None, 1), (f'q{i}', f'r{i}', .5), (f'r{i}', None, 1), (f'r{i}', None, 1)][j], up=-o * .5 + np.array([0, .85, 0]), n=10), leaf, cut=cuts[6 + i // 4], share='petal%d' % (i % 2), ribs=dict(thick=.4, ribs=False))
        side = np.array([o[2], 0, -o[0]])
        for t, (p, w, bn) in enumerate(((pts[2], 6.0, f'p{i}'), (pts[3], 5.4, f'q{i}'), (pts[4], 4.4, f'r{i}'))):
            for q in (1, -1):
                f = np.array(p) + side * q * w * .92
                b.spike('claw', f, f - o * 3.4 + np.array([0, 2.6, 0]) + side * q * 1.2, .8, bn, tooth, n=5, cut=cuts[6 + i // 4], share='claw', steps=2)
    # Three tongues
    for i in range(3):
        rs = [Ring((70 + 10 * i, 0, -4.2 * j), ellipse(1.5 * (1 - j / 9), 1.2 * (1 - j / 9), n=8), f'g{i}_{min(j, 6)}', t=(0, 0, -1)) for j in range(7)]
        rs.append(Ring((70 + 10 * i, 0, -4.2 * 6 - 3), ellipse(.9, .4, n=8), f'g{i}_6', t=(0, 0, -1)))
        b.tube('tongue', rs, gum, cut=cuts[9], share='tongue')
        b.spike('tongue', (70 + 10 * i, 0, -4.2 * 6 - 2.6), (70 + 10 * i, 1.6, -4.2 * 6 - 7), .6, f'g{i}_6', tooth, n=5, cut=cuts[9], share='sting', steps=2)

    def core(k):
        n = fbm(k.p, .8, 3, 4)
        c = ramp(.5 + .8 * (n - .5), ['#ff4a1a', '#ff9a3a', '#ffe08a', '#ffffff'], 6)
        return c, c * .9
    b.ball('core', (0, -23.5, 0), 3.2, 'gut', core, n=12, m=8, cut=cuts[9], flags=WEAK)
    return b.build()


if __name__ == '__main__':
    make()
