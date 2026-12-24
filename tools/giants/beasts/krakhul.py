from sculpt import *

ARMS, JOINTS, SEG = 8, 13, 4.3


def make():
    b = Beast('krakhul', density=7, atlas=1024, reach=10)
    b.bone('root', None, (0, 0, 0))
    b.bone('m1', 'root', (0, 6, -1))
    b.bone('m2', 'm1', (0, 14, -3))
    b.bone('m3', 'm2', (0, 21, -6))
    b.bone('beak_u', 'root', (0, -7.5, 4))
    b.bone('beak_d', 'root', (0, -8.5, 4))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('eye_' + s, 'root', (5.6 * q, 1.2, 3.6))
        b.bone('lid_' + s, 'root', (5.6 * q, 2.6, 3.0))
        b.bone('ear_' + s, 'm2', (5.5 * q, 17, -4))
    for i in range(ARMS):
        for j in range(JOINTS):
            b.bone(f'k{i}_{j}', 'root' if j == 0 else f'k{i}_{j-1}', (120 + 24 * i, 0, -j * SEG))

    hide = ['#12060f', '#2a0b1e', '#4c1230', '#7a1c3c', '#b23a48', '#e0785a']
    pale = ['#8a5a5e', '#c49a8a', '#ecd2b4', '#fff0d6']

    def skin(k, spots=1.0):
        n = fbm(k.p, .23, 2, 5)
        fine = fbm(k.p, 1.0, 7, 3)
        t = .40 + .62 * (n - .5) + .34 * (fine - .5) + .10 * k.n[..., 1] + .09 * (k.r - .5)
        c = ramp(t, hide, 10)
        d, e, who = cells(k.l * .55, k.arc * .55, 5)
        wart = (d < .34) & (who > .45)
        c = mix(c, ramp(.62 + .3 * (k.r - .5) + .4 * (.34 - d), hide, 9), wart)
        c = mix(c, c * .5, (d > .34) & (d < .44) & (who > .45))
        # Rings that light up one by one, like a warning
        d, e, who = cells(k.l * .20, k.arc * .20, 13, .9)
        ring = (np.abs(d - .27) < .055) & (who > .38) & (spots > 0)
        core = (d < .10) & (who > .38) & (spots > 0)
        g = np.zeros(c.shape)
        c = mix(c, rgb('#38e8ff'), ring | core)
        g[ring] = rgb('#18b8ff') * .9
        g[core] = rgb('#7af4ff') * .7
        c = mix(c, rgb('#d8a08a'), marks(k, 4, 3, .08, .7) * .5 * ~ring)
        return c, g

    # Mantle: a leaning bulb with ridges and a crown of thorns
    keys = [(-8.5, 0, 5.2, 5.2), (-5, .4, 6.3, 6.2), (-1, .4, 6.6, 6.3), (3, 0, 5.8, 5.6), (7, -1, 7.6, 7.4), (12, -2.4, 9.3, 9.0), (17, -4.4, 8.9, 8.6), (22, -7.0, 6.6, 6.3), (26, -9.8, 3.6, 3.4), (29.5, -12.6, .5, .5)]
    cuts = [b.cut() for _ in range(3)]
    bones = [('root', None, 1)] * 3 + [('root', 'm1', .6), ('m1', None, 1), ('m1', 'm2', .5), ('m2', None, 1), ('m2', 'm3', .4), ('m3', None, 1), ('m3', None, 1)]
    rs = []
    for (y, z, rx, rz), (b0, b1, w) in zip(keys, bones):
        rs.append(Ring((0, y, z), ellipse(rx, rz, n=18, power=2.2), b0, up=(0, 0, 1), bone2=b1, w=w))

    def mantle(k):
        c, g = skin(k)
        rib = np.abs(np.sin(k.a * math.pi * 9))
        up = smooth(5, 11, k.p[..., 1])
        c = mix(c, c * .55, (rib < .16) * up)
        c = mix(c, np.minimum(1, c * 1.25 + .02), (rib > .93) * up)
        low = smooth(-3, -8, k.p[..., 1])
        c = mix(c, ramp(.5 + .4 * (k.r - .5) + .4 * (fbm(k.p, .8, 5) - .5), pale, 6), low * .75)
        return c, g * (1 - low)[..., None]
    b.tube('mantle', rs, mantle, cut=[cuts[0]] * 4 + [cuts[1]] * 3 + [cuts[2]] * 2, ribs=dict(thick=.3, reach=.7))
    horn = lambda k: ramp(.15 + .85 * k.s + .25 * (k.r - .5), ['#1a0a10', '#4b2a2a', '#a3774f', '#f0d9a0'], 7)
    for i in range(11):
        a = (i / 11) * 2 * math.pi
        y = 10.5 + 1.6 * math.sin(i * 2.4)
        x, z = math.sin(a) * 9.0, math.cos(a) * 8.8 - 2.2
        b.spike('horn', (x * .93, y, z), (x * 1.45, y + 5.6 + math.sin(i * 1.7), z * 1.25 - 1.6), 1.05, 'm1' if y < 11 else 'm2', horn, n=6, cut=cuts[1], share='horn', bend=(x * .05, -.9, 0))
    # Things that got stuck there: an old anchor
    iron = lambda k: ramp(.35 + .6 * (fbm(k.p, 1.6, 4, 3) - .3) + .2 * (k.r - .5), ['#1c1a1a', '#3a3230', '#6d4630', '#a3603a'], 6)
    b.tube('anchor', [Ring((3.4, 24.0, -4.0), ellipse(.4, .4, n=6), 'm2'), Ring((5.0, 17.2, 4.0), ellipse(.4, .4, n=6), 'm2')], iron, cut=cuts[1], flags=ARMOR)
    b.tube('anchor', [Ring((1.4, 18.2, 4.8), ellipse(.08, .08, n=6), 'm2'), Ring((3.4, 16.9, 4.6), ellipse(.5, .5, n=6), 'm2'), Ring((5.0, 16.8, 4.2), ellipse(.55, .55, n=6), 'm2'), Ring((7.0, 17.6, 2.6), ellipse(.5, .5, n=6), 'm2'), Ring((8.2, 19.6, 1.2), ellipse(.08, .08, n=6), 'm2')], iron, cut=cuts[1], flags=ARMOR)

    def web(k):
        c = ramp(.15 + .7 * k.s + .3 * (k.r - .5) + .35 * np.sin(k.l * 2.2) * .3, hide, 8)
        return c, np.zeros(c.shape), np.ones(k.ao.shape)
    for s, q in (('l', 1), ('r', -1)):
        # Fins of the mantle
        b.tube('ear', blade([(5.6 * q, 17.5, -4.4), (9.4 * q, 19.2, -6.2), (13.2 * q, 21.4, -8.8), (15.4 * q, 23.6, -11.6)], [2.8, 4.2, 3.0, .2], [.9, .55, .3, .06], 'ear_' + s, up=(0, .3, 1), n=8), web, cut=cuts[2], share='ear')
        # Eye: a gold plate with a pupil like a flat W
        def gold(k):
            x, y = k.p[..., 0] - 7.0, (k.p[..., 1] - 1.2)
            z = k.p[..., 2] - 4.6
            u = (z * .72 - x * .69)
            r = np.hypot(u, y)
            a = np.arctan2(y, u)
            t = .55 + .35 * np.cos(a * 11 + 2 * np.sin(a * 5)) * .6 + .2 * (k.r - .5) - r * .1
            c = ramp(t, ['#5a2a08', '#b06a10', '#f2b02a', '#ffe88a'], 7)
            pup = (np.abs(y + .32 * np.cos(u * 2.6)) < .42) & (np.abs(u) < 1.9)
            out = r > 2.45
            c = mix(c, rgb('#0a0508'), pup | out)
            e = np.where((~pup & ~out)[..., None], c * .55, 0)
            return c, e
        rs = []
        d = np.array([.69 * q, 0, .72])
        for t in np.linspace(-1, 1, 8):
            r = math.sqrt(max(0, 1 - t * t))
            rs.append(Ring(np.array([5.4 * q, 1.2, 3.2]) + d * t * 2.3, ellipse(2.8 * r, 2.8 * r, n=14), 'eye_' + s, t=d))
        b.tube('eye_' + s, rs, gold, cut=cuts[0], flags=WEAK, share='eye', density=9)
        b.tube('lid', [Ring(np.array([5.0 * q, 3.4, 2.8]) + d * t, ellipse(r, u, .3, n=10), 'lid_' + s, t=d) for t, r, u in ((-1.8, 1.4, .5), (-.4, 3.2, 1.5), (1.3, 3.1, 1.3), (2.5, 1.9, .5))], lambda k: skin(k, 0), cut=cuts[0], share='lid')

    bone = lambda k: ramp(.1 + .8 * k.s + .3 * (k.r - .5) + .15 * np.sin(k.l * 7), ['#0c0808', '#2c1d18', '#6b4a30', '#c9a46a'], 7)
    b.tube('beak', [Ring((0, -6.4, 2.6), ellipse(2.4, 1.8, n=10), 'beak_u', t=(0, -.35, 1)), Ring((0, -6.9, 5.4), ellipse(1.8, 1.4, n=10), 'beak_u', t=(0, -.5, 1)), Ring((0, -8.6, 7.6), ellipse(1.0, .8, n=10), 'beak_u', t=(0, -.9, .6)), Ring((0, -10.4, 8.0), ellipse(.08, .08, n=10), 'beak_u', t=(0, -1, 0))], bone, cut=cuts[0], flags=ARMOR)
    b.tube('beak', [Ring((0, -8.6, 2.4), ellipse(2.0, 1.2, n=10), 'beak_d'), Ring((0, -9.6, 5.0), ellipse(1.4, .9, n=10), 'beak_d'), Ring((0, -9.8, 7.0), ellipse(.08, .08, n=10), 'beak_d')], bone, cut=cuts[0], flags=ARMOR)

    # Arms. Each lies along its own line far from the body: the animation puts every joint in place.
    def arm(k):
        c, g = skin(k)
        x = np.sin(k.a * 2 * math.pi)
        under = smooth(-.15, -.55, np.cos(k.a * 2 * math.pi))
        belly = ramp(.45 + .5 * (fbm(k.p, .9, 6, 3) - .5) + .2 * (k.r - .5), pale, 6)
        c = mix(c, belly, under)
        g = g * (1 - under)[..., None]
        # Two rows of suckers that shrink towards the tip
        size = np.interp(k.s, [0, 1], [2.5, 1.0])
        lane = k.around / (2 * math.pi) * .46
        for q in (1, -1):
            u = ((k.l / size + (.5 if q > 0 else 0)) % 1 - .5) * size
            w = (k.arc - k.around / 2) * np.interp(k.s, [0, 1], [1, 3.4]) - q * lane
            r = np.hypot(u, w) / (size * .40)
            c = mix(c, ramp(.5 + .5 * (1 - r) + .2 * (k.r - .5), ['#5c2030', '#b0546a', '#ffc9b8'], 5), r < 1)
            c = mix(c, rgb('#2a0a16'), r < .42)
            c = mix(c, rgb('#ffe9d6'), (r > .78) & (r < 1))
            hot = (r > .42) & (r < .62)
            g[hot] = rgb('#ff5a7a') * .35
        return c, g
    for i in range(ARMS):
        c = b.cut()
        x = 120 + 24 * i
        rs = []
        for j in range(JOINTS):
            q = j / (JOINTS - 1)
            r = 2.35 * (1 - q) ** .85 + .24
            if j == JOINTS - 1:
                r = .12
            rs.append(Ring((x, 0, -j * SEG), ellipse(r * 1.06, r, r * .86, n=10), f'k{i}_{j}', t=(0, 0, -1)))
        b.tube(f'arm{i}', rs, arm, cut=c, share='arm', density=6)
    return b.build()


if __name__ == '__main__':
    make()
