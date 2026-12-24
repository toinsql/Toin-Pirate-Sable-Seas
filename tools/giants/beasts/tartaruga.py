from sculpt import *


def make():
    """Tartaruga-Ilha: a shell that has been an island for so long that it forgot. Moss, palms, a well and the stones of a village."""
    b = Beast('tartaruga', density=6, atlas=1024, reach=12)
    b.bone('root', None, (0, 0, 0))
    b.bone('neck', 'root', (0, -1.5, 21))
    b.bone('neck2', 'neck', (0, -.6, 27))
    b.bone('head', 'neck2', (0, .4, 32))
    b.bone('jaw', 'head', (0, -.6, 33.5))
    b.bone('tail', 'root', (0, -3, -23))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('arm_' + s, 'root', (14 * q, -3.5, 12))
        b.bone('arm2_' + s, 'arm_' + s, (25 * q, -4.5, 7))
        b.bone('leg_' + s, 'root', (11.5 * q, -3.5, -16))
        b.bone('leg2_' + s, 'leg_' + s, (18 * q, -4.2, -21))
    b.bone('palm0', 'root', (4, 11.5, -4)); b.bone('palm1', 'root', (-7, 9.8, 3)); b.bone('palm2', 'root', (1.5, 10.8, 8))
    for i in range(3):
        b.bone(f'top{i}', f'palm{i}', [(5.2, 20.2, -5.5), (-9.6, 17.4, 4.2), (2.6, 18.2, 9.8)][i])

    moss = ['#15280f', '#24421a', '#3d6426', '#5f8a30', '#8fb548']
    horn = ['#1d1a10', '#3a3118', '#5f4d22', '#8d7432', '#b89a52']
    skin = ['#14282a', '#1f4442', '#33685c', '#5a9478', '#9cc49a']

    def island(k):
        n = fbm(k.p, .16, 3, 5)
        fine = fbm(k.p, .9, 8, 3)
        # Scutes: a row down the middle and one on each side, each with growth rings
        z, x = k.p[..., 2], k.p[..., 0]
        row = np.where(np.abs(x) < 6.2, 0, 1)
        u = np.where(row == 0, x / 12.4, (np.abs(x) - 11.5) / 11)
        v = (z + np.where(row == 0, 0, 5)) / 10
        f = (v % 1) - .5
        d = np.maximum(np.abs(u) * 1.8, np.abs(f) * 2)
        c = ramp(.38 + .5 * (n - .5) + .25 * (fine - .5) + .18 * np.sin(d * 26) * .4 + .08 * (k.r - .5), horn, 9)
        c = mix(c, rgb('#120f08'), d > .93)
        # Moss and grass take the flat ground, bare horn shows on the steep rim
        flat = smooth(.50, .78, k.n[..., 1] + .55 * (n - .5) + .3 * (fine - .5))
        g = ramp(.42 + .7 * (fbm(k.p, .33, 12, 4) - .5) + .35 * (fine - .5) + .14 * (k.r - .5), moss, 9)
        c = mix(c, g, flat)
        path = np.abs(x + 2.2 * np.sin(z * .23) - 1) < .85 + .3 * fine
        c = mix(c, ramp(.5 + .6 * (fine - .5) + .2 * (k.r - .5), ['#7d6a44', '#a89062', '#d0ba88'], 5), path & (flat > .5) & (np.abs(z) < 15))
        flower = (cells(k.l * 1.1, k.arc * 1.1, 41)[0] < .16) & (cells(k.l * 1.1, k.arc * 1.1, 41)[2] > .74) & (flat > .7)
        c = mix(c, rgb('#ffd34d'), flower)
        on, s, pit = barnacles(k, .6, .9, 9)
        rim = smooth(1.5, -2.5, k.p[..., 1])
        c = mix(c, ramp(s, ['#6f6b5c', '#b4ab92', '#e2dac0'], 4), on * rim)
        c = mix(c, rgb('#2a2620'), on * pit * rim)
        return c

    cuts = [b.cut() for _ in range(5)]
    zs = [25.5, 23.5, 20, 15, 9.5, 4, -2, -8, -14, -19, -23, -25.5]
    keys = [(26, -.8, .6, .4, .4, 2), (24, -.6, 6.4, 2.8, 1.8, 2.3), (20.5, -.5, 12.2, 6.0, 2.6, 2.4), (15, -.4, 17.2, 8.9, 3.2, 2.4), (8, -.3, 20.3, 10.9, 3.6, 2.4), (0, -.3, 21.2, 11.8, 3.8, 2.4), (-8, -.4, 20.0, 11.2, 3.6, 2.4), (-15, -.6, 16.2, 8.6, 3.0, 2.3), (-21, -.9, 9.8, 4.8, 2.3, 2.2), (-25, -1.2, 3.4, 1.4, 1.2, 2.1), (-26, -1.3, .4, .3, .3, 2)]
    b.tube('shell', along(keys, zs, [('root', 60)], n=20), island, cut=[cuts[0], cuts[0], cuts[0], cuts[1], cuts[1], cuts[2], cuts[2], cuts[3], cuts[3], cuts[4], cuts[4]], flags=ARMOR, ribs=dict(thick=.25, reach=.8))

    def plastron(k):
        n = fbm(k.p, .3, 5, 4)
        c = ramp(.55 + .6 * (n - .5) + .12 * (k.r - .5), ['#6e5a30', '#a58b4e', '#d6bd7c', '#efdfa8'], 7)
        seam = (np.abs(((k.p[..., 2] + 40) / 8.5) % 1 - .5) > .465) | (np.abs(k.p[..., 0]) < .22)
        return mix(c, rgb('#4a3a1c'), seam)
    b.tube('plastron', along([(20, -4.6, 7, 1.2, 1.4, 3), (10, -4.8, 14, 1.4, 1.6, 3), (-8, -4.8, 14, 1.4, 1.6, 3), (-20, -4.2, 6, 1.0, 1.2, 3)], [20, 12, 2, -9, -20], [('root', 60)], n=12), plastron, cut=[cuts[0], cuts[1], cuts[2], cuts[3]], flags=ARMOR, share='plastron')

    def hide(k):
        d, e, who = cells(k.l * .85, k.arc * .85, 6)
        n = fbm(k.p, .4, 3, 4)
        up = k.n[..., 1] * .5 + .5
        c = ramp(.18 + .45 * up + .55 * (n - .5) + .25 * (who - .5), skin, 9)
        c = mix(c, ramp(.8 + .3 * (k.r - .5), ['#8fae88', '#cddcae', '#f0f0cc'], 5), smooth(.30, .10, up))
        return mix(c, c * .52, e < .10)
    nc = b.cut()
    b.tube('neck', along([(18, -1.8, 4.2, 3.2, 3.0, 2.2), (24, -1.2, 3.6, 2.8, 2.9, 2.1), (29, -.2, 3.0, 2.5, 2.6, 2.1), (33, .6, 3.1, 2.7, 2.2, 2.2)], [18, 21, 24, 27, 30, 32.5], [('neck', 21), ('neck2', 27), ('head', 32)], n=14), hide, cut=nc, ribs=dict(thick=.5, reach=.3))
    hc = b.cut()
    b.tube('head', along([(31.5, .8, 3.0, 2.6, 1.6, 2.3), (34.5, 1.2, 3.7, 3.1, 1.6, 2.4), (38, 1.1, 3.3, 2.7, 1.4, 2.4), (41, .6, 2.1, 1.8, 1.5, 2.3), (42.8, -.1, .9, .8, 1.5, 2.2), (43.6, -1.0, .2, .2, .7, 2)], [31.5, 33.2, 35, 37, 39, 41, 42.8, 43.6], [('head', 60)], n=14), hide, cut=hc)
    b.tube('jaw', along([(32.5, -.6, 2.7, .7, 1.6, 2.2), (36, -.7, 3.0, .7, 1.7, 2.3), (39.5, -.7, 2.0, .6, 1.2, 2.2), (41.8, -.7, .4, .3, .4, 2)], [32.5, 34.5, 37, 39.5, 41.8], [('jaw', 60)], n=10), hide, cut=hc)
    for q in (1, -1):
        b.ball('eye', (3.35 * q, 2.1, 37.2), .85, 'head', eye('#e8b83a', glow=.25), to=(q, .15, .35), n=10, m=6, cut=hc, share='eye', density=9, flags=WEAK)
        b.spike('brow', (2.6 * q, 3.6, 36.2), (3.6 * q, 5.2, 33.2), .8, 'head', lambda k: ramp(.3 + .6 * k.s + .2 * (k.r - .5), horn, 6), n=6, cut=hc, share='brow')
    # Beard of weed under the chin
    for i, x in enumerate((-1.4, 0, 1.3)):
        b.tube('beard', blade([(x, -2.0, 37.5 - i * .6), (x * 1.2, -4.4, 36.8), (x * 1.5, -7.2 - (i == 1) * 1.6, 35.4)], [.55, .6, .06], [.14, .12, .03], 'jaw', up=(0, 0, 1), n=6), lambda k: ramp(.2 + .7 * k.s + .2 * (k.r - .5), moss, 6), cut=hc, share='beard')

    for i, (s, q) in enumerate((('l', 1), ('r', -1))):
        ac = b.cut()
        b.tube('arm', blade([(11 * q, -3.0, 13), (17 * q, -3.6, 12.5), (23 * q, -4.2, 9), (29 * q, -4.9, 3.5), (34.5 * q, -5.5, -3.5), (37.5 * q, -5.8, -9)], [3.6, 4.3, 4.6, 3.9, 2.4, .3], [2.0, 1.7, 1.25, .85, .5, .1],
                         lambda j: [('arm_' + s, None, 1), ('arm_' + s, None, 1), ('arm_' + s, 'arm2_' + s, .5), ('arm2_' + s, None, 1), ('arm2_' + s, None, 1), ('arm2_' + s, None, 1)][j], n=10), hide, cut=ac, share='arm', ribs=dict(thick=.9, ribs=False))
        lc = b.cut()
        b.tube('leg', blade([(9 * q, -3.2, -14.5), (13 * q, -3.6, -17.5), (17.5 * q, -4.2, -21), (20.5 * q, -4.7, -26), (21.2 * q, -5.0, -29.5)], [3.0, 3.4, 3.6, 2.8, .3], [1.6, 1.4, 1.0, .6, .1],
                         lambda j: [('leg_' + s, None, 1), ('leg_' + s, None, 1), ('leg_' + s, 'leg2_' + s, .5), ('leg2_' + s, None, 1), ('leg2_' + s, None, 1)][j], n=8), hide, cut=lc, share='leg', ribs=dict(thick=.9, ribs=False))
    b.tube('tail', along([(-21, -2.6, 2.2, 1.6, 1.4, 2), (-27, -3.2, 1.3, .9, .8, 2), (-33, -4, .1, .1, .1, 2)], [-21, -24, -28, -33], [('tail', 60)], n=8), hide, cut=cuts[4])

    # What people left behind
    stone = lambda k: mix(ramp(.45 + .6 * (fbm(k.p, 1.1, 6, 4) - .5) + .2 * (k.r - .5) + .12 * k.n[..., 1], ['#4b5049', '#737a6c', '#9aa08c', '#c6c9b0'], 7), ramp(.5 + .4 * (k.r - .5), moss, 5), smooth(.52, .66, fbm(k.p, .7, 9, 3)))
    box = lambda w, d: poly([(w, d), (w, -d), (-w, -d), (-w, d)])
    def post(x, z, y0, y1, w, dx=0, dz=0, bone='root', part='ruin', cut=2, paint=stone, share=None):
        b.tube(part, [Ring((x, y0, z), box(w, w), bone, up=(0, 0, 1), t=(0, 1, 0)), Ring((x + dx, y1, z + dz), box(w * .94, w * .94), bone, up=(0, 0, 1), t=(0, 1, 0))], paint, cut=cuts[cut], flags=ARMOR, hard=True, share=share)
    for i, (x, z, h) in enumerate(((-2.5, -9.5, 5.2), (3.5, -10, 6.6), (4.2, -14.5, 3.6), (-3.2, -14.2, 7.0))):
        post(x, z, 8 - abs(z) * .12, 8.6 + h, .75, dx=.2 * (i - 1.5), dz=.15 * i, cut=3, share='pillar')
    b.tube('ruin', [Ring((3.8, 15.4, -9.6), box(.7, .55), 'root', up=(0, 1, 0)), Ring((-3.6, 16.2, -14.8), box(.7, .55), 'root', up=(0, 1, 0))], stone, cut=cuts[3], flags=ARMOR, hard=True)
    for a in range(8):
        t = a * math.pi / 4
        post(8.2 + 1.7 * math.cos(t), 1 + 1.7 * math.sin(t), 8.6, 11.4 + .2 * (a % 2), .62, share='well')
    bark = lambda k: ramp(.4 + .35 * np.sin(k.l * 5) * .6 + .3 * (k.r - .5), ['#3a2a18', '#5f4526', '#8c6a3c', '#b08c55'], 6)
    leaf = lambda k: mix(ramp(.25 + .6 * k.s + .25 * (k.r - .5), ['#1c3a14', '#2f6420', '#58952e', '#9cc84a'], 7), rgb('#d6c86a'), (np.abs(k.a - .25) < .05) | (np.abs(k.a - .75) < .05))
    for i, (p, t) in enumerate((((4, 10, -4), (5.2, 20.2, -5.5)), ((-7, 8.6, 3), (-9.6, 17.4, 4.2)), ((1.5, 10, 8), (2.6, 18.2, 9.8)))):
        p, t = np.array(p, float), np.array(t, float)
        mid = (p + t) / 2 + np.array([.9, 0, -.4])
        b.tube('palm', [Ring(p, ellipse(.62, .62, n=7), f'palm{i}', up=(0, 0, 1)), Ring(mid, ellipse(.44, .44, n=7), f'palm{i}', up=(0, 0, 1)), Ring(t, ellipse(.4, .4, n=7), f'palm{i}', up=(0, 0, 1), bone2=f'top{i}', w=.5)], bark, cut=cuts[2], share='palm')
        for j in range(7):
            a = j * 2 * math.pi / 7 + i
            d = np.array([math.cos(a), 0, math.sin(a)])
            b.tube('leaf', blade([t + d * .2 + (0, .1, 0), t + d * 2.4 + (0, .9, 0), t + d * 4.6 + (0, .1, 0), t + d * 6.2 + (0, -1.8, 0)], [.18, .85, .75, .05], [.12, .12, .1, .03], f'top{i}', n=6), leaf, cut=cuts[2], share='leaf', density=7)
    return b.build()


if __name__ == '__main__':
    make()
