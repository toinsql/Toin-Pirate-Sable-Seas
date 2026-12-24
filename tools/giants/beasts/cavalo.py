from sculpt import *


def make():
    """Cavalo-Marinho-Rei: twenty six metres of armour plates, coral crown and manners."""
    b = Beast('cavalo', density=8, atlas=1024, reach=8)
    pts = [(0, 13.0, 2.2), (0, 9.6, 3.2), (0, 5.6, 2.6), (0, 1.2, .8), (0, -3.0, -1.0), (0, -6.6, -2.2), (0, -9.6, -2.6), (0, -12.2, -2.2), (0, -14.2, -.8), (0, -15.2, 1.2), (0, -14.8, 3.2), (0, -13.4, 4.4), (0, -11.9, 4.2), (0, -11.2, 3.0), (0, -11.6, 2.0)]
    b.bone('root', None, pts[3])
    names = {3: 'root'}
    for i in (2, 1):
        names[i] = b.bone(f'u{3-i}', names[i + 1], pts[i])
    for i in range(4, len(pts)):
        names[i] = b.bone(f'd{i-3}', names[i - 1], pts[i])
    b.bone('head', names[1], (0, 13.4, 2.0))
    b.bone('fin', names[3], (0, 1.8, -2.2))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('ear_' + s, 'head', (1.9 * q, 13.6, 1.4))

    pal = ['#4a0f2a', '#8a1c3c', '#c83c3c', '#f0783a', '#ffb84a', '#ffe89a']

    def plate(k, i=0):
        n = fbm(k.p, .6, 5, 4)
        fine = fbm(k.p, 1.8, 7, 2)
        front = smooth(-.1, .5, k.n[..., 2])
        t = .34 + .55 * (n - .5) + .2 * (fine - .5) + .25 * front + .08 * (k.r - .5)
        c = ramp(t, pal, 10)
        rim = (k.s < .14) | (k.s > .86)
        c = mix(c, ramp(.82 + .3 * (fine - .5), pal, 7), rim)
        c = mix(c, c * .45, np.abs(k.s - .82) < .04)
        eightfold = np.abs(((k.a * 8) % 1) - .5) > .44
        c = mix(c, ramp(.9, pal, 0)[None, None] if False else rgb('#ffd878'), eightfold & ~rim)
        g = np.zeros(c.shape)
        gem = (np.hypot(((k.a * 8) % 1 - .5) * 2.2, (k.s - .48) * 1.6) < .24)
        c = mix(c, rgb('#48f0d8'), gem)
        g[gem] = rgb('#28d8c0') * .65
        return c, g
    radii = [1.9, 2.3, 3.0, 3.7, 3.5, 2.7, 2.1, 1.75, 1.5, 1.28, 1.08, .9, .74, .58, .34]
    cuts = [b.cut() for _ in range(5)]
    P = np.array(pts, float)
    # One plate per joint, each a little wider at its lower rim, like the real armour
    for i in range(len(pts) - 1):
        a, c = P[i], P[i + 1]
        t = c - a
        bone = names.get(max(i, 1), 'root')
        r0, r1 = radii[i], radii[i + 1]
        up = (0, 0, 1)
        cut = cuts[min(4, [0, 1, 1, 2, 2, 3, 3, 3, 4, 4, 4, 4, 4, 4][i])]
        steps = 2 if np.linalg.norm(t) > 3 else 1
        for j in range(steps):
            p0, p1 = a + t * j / steps, a + t * (j + 1) / steps
            ra, rb = r0 + (r1 - r0) * j / steps, r0 + (r1 - r0) * (j + 1) / steps
            b.tube('plate', [Ring(p0, ellipse(ra * .9, ra * 1.0, n=8, power=2, turn=math.pi / 8), bone, up=up, t=t), Ring(p0 + (p1 - p0) * .55, ellipse(ra * 1.02, ra * 1.12, n=8, turn=math.pi / 8), bone, up=up, t=t), Ring(p0 + (p1 - p0) * 1.02, ellipse(rb * 1.12, rb * 1.22, n=8, turn=math.pi / 8), bone, up=up, t=t)], plate, cut=cut, flags=ARMOR, share='plate%d' % min(i, 8), hard=False, ribs=dict(thick=.34, reach=.8))
    hc = cuts[0]

    def face(k):
        c, g = plate(k)
        n = fbm(k.p, .8, 3, 4)
        c = ramp(.52 + .7 * (n - .5) + .15 * k.n[..., 1] + .1 * (k.r - .5), pal, 9)
        d, _, w = cells(k.l * 1.2, k.arc * 1.2, 9)
        c = mix(c, rgb('#ffe89a'), (d < .2) & (w > .45))
        return c, g * 0
    b.tube('head', [Ring((0, 13.2, .2), ellipse(1.7, 1.9, 1.7, n=12), 'head', t=(0, .1, 1)), Ring((0, 13.8, 2.2), ellipse(2.3, 2.4, 2.1, n=12), 'head', t=(0, 0, 1)), Ring((0, 13.5, 4.6), ellipse(2.0, 2.0, 1.8, n=12), 'head', t=(0, -.2, 1)), Ring((0, 12.8, 6.8), ellipse(1.15, 1.1, 1.0, n=12), 'head', t=(0, -.25, 1)), Ring((0, 12.1, 9.6), ellipse(.85, .8, .8, n=12), 'head', t=(0, -.25, 1)), Ring((0, 11.5, 11.8), ellipse(1.2, 1.1, 1.1, n=12), 'head', t=(0, -.2, 1)), Ring((0, 11.4, 12.4), ellipse(.8, .7, .7, n=12), 'head', t=(0, -.1, 1))], face, cut=hc)
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye', (1.75 * q, 14.2, 3.7), .92, 'head', eye('#40e0ff', glow=.55), to=(q, .1, .25), n=12, m=7, cut=hc, share='eye', density=11, flags=WEAK)

        def frill(k):
            ray = np.abs(np.sin(k.a * 2 * math.pi * 4)) < .2
            c = mix(ramp(.4 + .55 * k.s + .15 * (k.r - .5), ['#2a6ad0', '#38b8e8', '#a0f8f0'], 6), rgb('#1a3a9a'), ray)
            return c, np.where(ray[..., None], 0, rgb('#38b8e8') * .3), .85 - .25 * k.s
        b.tube('ear', blade([(1.9 * q, 13.4, 1.2), (3.6 * q, 14.0, -.4), (5.4 * q, 14.6, -2.4), (6.2 * q, 14.8, -3.8)], [1.1, 1.9, 1.7, .2], [.24, .18, .12, .04], 'ear_' + s, n=8, up=(0, .4, 1)), frill, cut=hc, share='ear', flags=TRANSLUCENT)
    # Crown of coral
    coral = lambda k: (ramp(.3 + .7 * k.s + .2 * (k.r - .5), ['#c83c6a', '#ff7a9a', '#ffd0d8', '#ffffff'], 6), (rgb('#ff6a9a') * .35)[None, None] * (k.s > .6)[..., None])
    for i in range(7):
        a = i * 2 * math.pi / 7
        x, z = math.sin(a) * 1.15, math.cos(a) * 1.15 + 1.2
        top = np.array([x * 1.9, 18.6 + (.9 if i % 2 else 0), z * 1.25 - .3])
        b.spike('crown', (x, 15.6, z), top, .42, 'head', coral, n=6, cut=hc, share='crown', bend=(x * .22, 0, 0))
        b.spike('crown', (x * 1.45, 17.2, z * 1.1), top + np.array([z * .55, -.3, x * .5]), .24, 'head', coral, n=5, cut=hc, share='twig', steps=2)

    def sail(k):
        ray = np.abs(np.sin(k.a * 2 * math.pi * 7)) < .18
        c = mix(ramp(.25 + .7 * k.s + .15 * (k.r - .5), ['#2a4ad0', '#38a8f0', '#90f0f0', '#f0ffff'], 7), rgb('#1a2a9a'), ray)
        return c, np.where((k.s > .85)[..., None], rgb('#60e8ff') * .6, 0), .80 - .25 * k.s
    b.tube('sail', blade([(0, 2.0, -2.4), (0, 2.6, -5.0), (0, 3.2, -7.6), (0, 3.6, -9.2)], [3.2, 4.4, 4.2, .4], [.34, .24, .16, .05], 'fin', up=(1, 0, 0), n=10), sail, cut=cuts[2], flags=TRANSLUCENT)
    return b.build()


if __name__ == '__main__':
    make()
