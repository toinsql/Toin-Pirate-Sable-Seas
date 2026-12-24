from sculpt import *


def make():
    b = Beast('tamarutaca', density=8, atlas=1024, reach=8)
    b.bone('root', None, (0, 0, 0))
    b.bone('front', 'root', (0, 0, 4))
    b.bone('head', 'front', (0, .6, 12.5))
    prev = 'root'
    az = [-2, -6, -10, -14, -18, -22]
    for i, z in enumerate(az):
        b.bone(f'a{i+1}', prev, (0, .4, z))
        prev = f'a{i+1}'
    b.bone('fan', 'a6', (0, .2, -26))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('eye_' + s, 'head', (1.3 * q, 2.2, 14.5))
        b.bone('eyeb_' + s, 'eye_' + s, (2.1 * q, 4.3, 16.2))
        b.bone('arm_' + s, 'front', (3.6 * q, -1.2, 9.5))
        b.bone('fore_' + s, 'arm_' + s, (4.6 * q, -1.8, 17.5))
        b.bone('club_' + s, 'fore_' + s, (4.4 * q, -4.0, 10.8))
        b.bone('scale_' + s, 'head', (2.3 * q, .5, 14.6))
        b.bone('whip_' + s, 'head', (1.0 * q, .7, 15.6))
        b.bone('whip2_' + s, 'whip_' + s, (3.4 * q, 3.4, 22))
        for i, z in enumerate((6.5, 3.5, .5)):
            b.bone(f'leg{i}_{s}', 'front' if i < 2 else 'root', (3.4 * q, -2.6, z))
            b.bone(f'shin{i}_{s}', f'leg{i}_{s}', (8.0 * q, -2.0 - .2 * i, z + 1.5 - i * 1.3))
        for i in range(5):
            b.bone(f'oar{i}_{s}', f'a{i+1}', (2.8 * q, -2.6, az[i] - 1.6))
        b.bone('wing_' + s, 'fan', (2.2 * q, 0, -27))

    green = ['#0b2a22', '#12483a', '#1d6b4e', '#3a9a63', '#7cc46e', '#c6e38a']
    red = ['#5a130e', '#96230f', '#d1431a', '#f2762c', '#ffb35c']
    blue = ['#0a1c66', '#1438a8', '#1f6fe0', '#36b4f5', '#8cf0ff']

    def shell(k, i=0, spots=False):
        n = fbm(k.p, .55, 3 + i, 4)
        up = k.n[..., 1] * .5 + .5
        t = .18 + .42 * up + .55 * (n - .5) + .12 * (k.r - .5)
        c = ramp(t, green, 9)
        # The rear rim of each plate glows orange, with a dark crease before it
        rim = k.s > .80
        c = mix(c, ramp(.3 + .5 * up + .3 * (k.r - .5), red, 6), rim)
        c = mix(c, rgb('#071a18'), (k.s > .73) & (k.s <= .80))
        c = mix(c, ramp(.6 + .3 * (k.r - .5), blue, 5), (np.abs(k.s - .9) < .035))
        pores = cells(k.l * 1.6, k.arc * 1.6, 11 + i)
        c = mix(c, c * .55, (pores[0] < .16) & (k.s < .7))
        e = np.zeros(c.shape)
        e[np.abs(k.s - .9) < .035] = rgb('#1f8fff') * .35
        if spots:
            low = smooth(.55, .15, up) * (np.abs(k.n[..., 0]) > .3)
            d, _, who = cells(k.l * .8, k.arc * .8, 23)
            white = ramp(.75 + .3 * (k.r - .5), ['#c9b48a', '#f3e4bf', '#fff7de'], 4)
            c = mix(c, white, low * (k.s < .74))
            c = mix(c, rgb('#3a140c'), low * (d < .30) * (k.s < .74))
            c = mix(c, rgb('#d1431a'), low * (d < .17) * (k.s < .74))
        return c, e

    # Overlapping plates, each on its own bone
    bone_at = ['root'] + [f'a{i+1}' for i in range(6)]
    starts = [1.5] + az
    dims = [(4.6, 3.5, 3.2)] + [(4.75, 3.5, 3.1), (4.8, 3.45, 3.0), (4.7, 3.35, 2.9), (4.5, 3.2, 2.8), (4.2, 3.0, 2.6), (3.8, 2.7, 2.3)]
    for i, (bn, z, (rx, up, dn)) in enumerate(zip(bone_at, starts, dims)):
        c = b.cut()
        L = 5.1
        rings = [Ring((0, .1, z + 1.1), ellipse(rx * .86, up * .84, dn * .8, n=16, power=2.3), bn), Ring((0, .2, z), ellipse(rx * .95, up * .94, dn * .9, n=16, power=2.3), bn),
                 Ring((0, .2, z - L * .55), ellipse(rx, up, dn * .92, n=16, power=2.4), bn), Ring((0, .15, z - L + .3), ellipse(rx * 1.07, up * 1.08, dn * .95, n=16, power=2.4), bn),
                 Ring((0, .1, z - L), ellipse(rx * .9, up * .9, dn * .85, n=16, power=2.4), bn)]
        b.tube('plate', rings, lambda k, i=i: shell(k, i), cut=c, flags=ARMOR, ribs=dict(thick=.4, ribs=False) if i == 0 else None)
        for q in (1, -1):
            b.spike('plate', (rx * .93 * q, -.6, z - L + 1.6), (rx * 1.24 * q, -1.5, z - L - .9), .62, bn, lambda k: ramp(.35 + .6 * k.s + .2 * (k.r - .5), red, 6), n=6, cut=c, share='pleura', flags=ARMOR)

    # Carapace over the front, its saddle painted like a shield
    fc = b.cut()
    keys = [(1.2, .3, 4.5, 3.4, 3.1, 2.4), (5, .5, 4.9, 3.9, 3.2, 2.4), (9, .7, 4.8, 4.0, 3.1, 2.4), (12, .8, 4.0, 3.3, 2.8, 2.3), (14.2, .9, 2.6, 2.1, 2.0, 2.1), (15.6, 1.0, .9, .8, .8, 2)]
    b.tube('carapace', along(keys, [1.2, 3, 5.5, 8, 10.5, 12.5, 14.2, 15.6], [('front', 60)], n=18), lambda k: shell(k, 7, True), cut=fc, flags=ARMOR, ribs=None)
    b.spike('carapace', (0, 3.4, 12.6), (0, 3.3, 17.6), .95, 'front', lambda k: ramp(.3 + .7 * k.s + .2 * (k.r - .5), red, 6), n=6, cut=fc, flat=.6)
    # Head under the shield
    hc = b.cut()
    face = lambda k: mix(ramp(.35 + .5 * (fbm(k.p, 1.1, 5, 3) - .5) + .3 * k.n[..., 1] + .1 * (k.r - .5), green, 8), rgb('#f2762c'), cells(k.l * 1.8, k.arc * 1.8, 6)[0] < .14)
    b.tube('head', along([(11.5, .2, 3.0, 1.9, 2.2, 2.2), (14, .5, 2.6, 1.7, 1.8, 2.2), (16.2, .7, 1.6, 1.1, 1.3, 2), (17.2, .7, .5, .4, .5, 2)], [11.5, 13, 14.6, 16.2, 17.2], [('head', 60)], n=12), face, cut=hc)
    for q in (.7, -.7):
        for j in range(3):
            b.spike('mouth', (q * (1 + j * .5), -1.0 - .1 * j, 14.8 - j), (q * (.5 + j * .7), -2.6, 16.2 - j * .9), .32, 'head', lambda k: ramp(.2 + .8 * k.s, red, 5), n=5, cut=hc, share='palp')

    def compound(k):
        # A gem split by a band of six rows, the way these eyes really are
        y = k.p[..., 1] - 5.35
        d, e, who = cells(k.l * 3.2, k.arc * 3.2, 4, .25)
        c = ramp(.45 + .5 * (who - .5) + .35 * k.n[..., 1], ['#3b0d4a', '#7a1f8a', '#d0428e', '#ff8a6b'], 6)
        c = mix(c, c * .5, e < .12)
        band = np.abs(y) < .30
        c = mix(c, ramp(.5 + .5 * np.sin(k.arc * 6), ['#0b0b16', '#19e0d8', '#e8fff4'], 5), band)
        pup = (np.hypot(k.p[..., 1] - 5.35, k.p[..., 2] - 17.4) < .9) & (np.abs(y) > .3) & (np.abs(y) < .75)
        c = mix(c, rgb('#07030c'), pup)
        g = np.zeros(c.shape)
        g[band] = rgb('#19e0d8') * .55
        return c, g
    for s, q in (('l', 1), ('r', -1)):
        ec = hc
        b.tube('stalk', [Ring((1.2 * q, 1.9, 14.3), ellipse(.55, .55, n=8), 'eye_' + s), Ring((1.7 * q, 3.2, 15.3), ellipse(.42, .42, n=8), 'eye_' + s), Ring((2.1 * q, 4.4, 16.2), ellipse(.6, .6, n=8), 'eye_' + s)],
               lambda k: ramp(.4 + .4 * (k.r - .5) + .3 * np.sin(k.l * 6), red, 6), cut=ec, share='stalk')
        rs = []
        for t in np.linspace(-1, 1, 8):
            r = math.sqrt(max(0, 1 - t * t))
            rs.append(Ring((2.15 * q + t * .55 * q, 5.35, 16.4 + t * 1.55), ellipse(1.05 * r, 1.25 * r, n=12), 'eyeb_' + s, t=(.33 * q, 0, .94)))
        b.tube('eye', rs, compound, cut=ec, flags=WEAK, share='gem', density=10)
        # Paddles beside the face
        b.tube('scale', blade([(2.0 * q, .5, 14.2), (3.4 * q, .7, 16.2), (4.6 * q, .8, 18.6), (5.2 * q, .8, 20.6)], [.6, 1.35, 1.3, .1], [.35, .28, .2, .05], 'scale_' + s, n=8),
               lambda k: (mix(ramp(.4 + .5 * k.s + .2 * (k.r - .5), blue, 6), rgb('#ff6fae'), smooth(.55, .95, np.abs(np.cos(k.a * 2 * math.pi - math.pi / 2)) * (.5 + .5 * k.s))), rgb('#1f6fe0') * .22 * np.ones(k.p.shape)), cut=ec, share='paddle')
        pts = [(.9 * q, .8, 15.6), (1.9 * q, 2.2, 18.8), (3.4 * q, 3.4, 22), (5.4 * q, 4.0, 26), (7.6 * q, 3.8, 30.5)]
        b.tube('whip', [Ring(p, ellipse(r, r, n=5), 'whip_' + s if i < 2 else 'whip2_' + s, bone2='whip_' + s if i == 2 else None, w=.5 if i == 2 else 1) for i, (p, r) in enumerate(zip(pts, (.3, .24, .18, .12, .03)))],
               lambda k: ramp(.5 + .5 * np.sin(k.l * 4), red, 4), cut=ec, share='whip')

        # Raptorial arm: folded like a spring, ending in the hammer
        ac = b.cut()
        def limb(k):
            c = ramp(.25 + .4 * (k.n[..., 1] * .5 + .5) + .5 * (fbm(k.p, .9, 8, 3) - .5) + .12 * (k.r - .5), ['#12331a', '#2c6a35', '#75a53e', '#d8c23a', '#ff8f2a'], 8)
            d, _, w = cells(k.l * .9, k.arc * .9, 31)
            return mix(c, rgb('#fff2cf'), (d < .22) & (k.s > .15))
        b.tube('arm', [Ring((3.3 * q, -.9, 8.4), ellipse(1.1, 1.3, n=10), 'arm_' + s), Ring((4.0 * q, -1.1, 11.5), ellipse(1.5, 1.9, n=10), 'arm_' + s), Ring((4.5 * q, -1.4, 15), ellipse(1.35, 1.7, n=10), 'arm_' + s), Ring((4.7 * q, -1.8, 17.6), ellipse(1.0, 1.15, n=10), 'arm_' + s), Ring((4.7 * q, -2.0, 18.4), ellipse(.4, .5, n=10), 'arm_' + s)],
               limb, cut=ac, share='merus', flags=ARMOR)
        b.tube('arm', [Ring((4.7 * q, -1.7, 18.3), ellipse(.8, .8, n=10), 'fore_' + s), Ring((4.6 * q, -2.7, 16.4), ellipse(1.15, 1.05, n=10), 'fore_' + s), Ring((4.5 * q, -3.4, 13.5), ellipse(1.05, .95, n=10), 'fore_' + s), Ring((4.4 * q, -4.0, 10.9), ellipse(.95, .9, n=10), 'fore_' + s)],
               limb, cut=ac, share='carpus', flags=ARMOR)

        def club(k):
            heat = smooth(.25, .8, k.s)
            c = ramp(.2 + .7 * k.s + .25 * (fbm(k.p, 1.4, 4, 3) - .5) + .1 * (k.r - .5), ['#7a1c0c', '#c93a14', '#ff7a24', '#ffc26a', '#fff0d0'], 7)
            crack = np.abs(noise(k.p, 1.7, 3) - .5) < .04
            c = mix(c, rgb('#3a0d08'), crack * (k.s > .2))
            g = np.where((crack & (k.s > .3))[..., None], rgb('#ff8a2a') * .8, 0) * heat[..., None]
            return c, g
        b.tube('club', [Ring((4.4 * q, -3.9, 11.6), ellipse(.8, .8, n=12), 'club_' + s), Ring((4.35 * q, -4.3, 13.0), ellipse(1.25, 1.35, n=12), 'club_' + s), Ring((4.3 * q, -4.7, 15.2), ellipse(1.85, 1.75, n=12), 'club_' + s), Ring((4.3 * q, -4.9, 17.4), ellipse(1.95, 1.8, n=12), 'club_' + s),
                        Ring((4.3 * q, -4.9, 19.0), ellipse(1.35, 1.3, n=12), 'club_' + s), Ring((4.3 * q, -4.8, 19.8), ellipse(.3, .3, n=12), 'club_' + s)], club, cut=ac, share='club', flags=ARMOR | WEAK)

        for i, z in enumerate((6.5, 3.5, .5)):
            hb = 'front' if i < 2 else 'root'
            y = -2.0 - .2 * i
            foot = z + 3.2 - i * 2.6
            stripe = lambda k: ramp(.45 + .45 * np.sin(k.l * 3.1) + .15 * (k.r - .5), ['#5a130e', '#d1431a', '#ffb35c', '#fff0cf'], 5)
            b.tube('leg', [Ring((3.0 * q, -2.4, z), ellipse(.7, .7, n=6), f'leg{i}_{s}'), Ring((5.6 * q, -1.6, z + .8 - i * .6), ellipse(.6, .6, n=6), f'leg{i}_{s}'), Ring((8.0 * q, y, z + 1.5 - i * 1.3), ellipse(.5, .5, n=6), f'leg{i}_{s}')], stripe, cut=fc, share='leg', density=6)
            b.tube('leg', [Ring((8.0 * q, y, z + 1.5 - i * 1.3), ellipse(.52, .52, n=6), f'shin{i}_{s}'), Ring((9.6 * q, y - 3.6, z + 2.4 - i * 2), ellipse(.36, .36, n=6), f'shin{i}_{s}'), Ring((10.2 * q, y - 7.6, foot), ellipse(.06, .06, n=6), f'shin{i}_{s}')], stripe, cut=fc, share='shin', density=6)
        for i in range(5):
            z = az[i] - 1.6
            b.tube('oar', blade([(2.6 * q, -2.3, z), (3.4 * q, -4.2, z - .3), (3.7 * q, -6.2, z - .9), (3.6 * q, -7.4, z - 1.3)], [.6, 1.5, 1.4, .2], [.3, .25, .18, .05], f'oar{i}_{s}', up=(q, 0, 0), n=6),
                   lambda k: ramp(.2 + .8 * k.s + .3 * (k.r - .5) + .2 * np.sin(k.arc * 5), ['#96230f', '#f2762c', '#ffd07a', '#ff7fae'], 6), cut=i + 1, share='oar', density=5)
        # Tail fan
        b.tube('wing', blade([(1.8 * q, 0, -26.4), (4.0 * q, -.1, -28.2), (6.4 * q, -.3, -30.6), (7.6 * q, -.4, -33.2)], [1.0, 2.0, 2.1, .2], [.5, .4, .3, .08], 'wing_' + s, n=8),
               lambda k: (mix(ramp(.2 + .8 * k.s + .15 * (k.r - .5), blue, 7), ramp(.8 + .3 * (k.r - .5), red, 5), (np.abs(k.s - .55) < .09) | (k.s > .9)), (rgb('#36b4f5') * .3)[None, None] * (np.abs(k.s - .3) < .12)[..., None]), cut=6, share='wing')
    keys = [(-25.2, .1, 3.6, 2.3, 1.9, 2.4), (-28, .1, 4.1, 1.9, 1.4, 2.6), (-31.5, 0, 3.6, 1.2, .9, 2.8), (-34, -.1, 2.0, .5, .4, 2.6), (-34.8, -.1, .5, .15, .15, 2)]

    def telson(k):
        c, e = shell(k, 9)
        ridge = np.abs(np.sin(k.p[..., 0] * 1.5)) < .22
        c = mix(c, ramp(.7 + .2 * (k.r - .5), red, 5), ridge & (k.n[..., 1] > .2))
        spot = np.hypot(np.abs(k.p[..., 0]) - 1.9, (k.p[..., 2] + 28.6) * .9)
        c = mix(c, rgb('#0a0f1c'), (spot < 1.0) & (k.n[..., 1] > 0))
        c = mix(c, rgb('#8cf0ff'), (np.abs(spot - .8) < .14) & (k.n[..., 1] > 0))
        e = np.where(((np.abs(spot - .8) < .14) & (k.n[..., 1] > 0))[..., None], rgb('#36b4f5') * .7, e)
        return c, e
    b.tube('fan', along(keys, [-25.2, -26.8, -28.8, -31, -33, -34.2, -34.8], [('fan', 0)], n=14), telson, cut=6, flags=ARMOR)
    for x in (-3, -1.6, 1.6, 3):
        b.spike('fan', (x, 0, -32.6 + abs(x) * .45), (x * 1.25, .2, -36.2 + abs(x) * .5), .45, 'fan', lambda k: ramp(.4 + .6 * k.s, red, 5), n=5, cut=6, share='thorn')
    return b.build()


if __name__ == '__main__':
    make()
