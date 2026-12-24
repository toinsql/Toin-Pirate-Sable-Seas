from sculpt import *

N, SEG = 32, 4.6


def make():
    """Come-Lua: the dragon that swallows the moon. It shines through the belly, and every bell in the world knows its name."""
    b = Beast('comelua', density=5, atlas=1024, reach=9)
    b.bone('root', None, (0, 0, 0)); b.bone('head', 'root', (0, 0, 0)); b.bone('jaw', 'head', (0, -2.4, 0)); b.bone('pouch', 'jaw', (0, -5, 5))
    prev, joints = 'root', [('head', 2.6)]
    for i in range(N):
        b.bone(f's{i}', prev, (0, 0, -i * SEG)); joints.append((f's{i}', -i * SEG)); prev = f's{i}'
    b.bone('moon', 's7', (0, -1.0, -7.5 * SEG))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('gill_' + s, 'head', (4.6 * q, .5, -1)); b.bone('wing_' + s, 's4', (4.2 * q, 2.6, -4 * SEG)); b.bone('wing2_' + s, 'wing_' + s, (14 * q, 8, -4.6 * SEG)); b.bone('wing3_' + s, 'wing2_' + s, (25 * q, 9.5, -5.8 * SEG))
        for j in range(4):
            b.bone(f'barb{j}_{s}', 'head' if j == 0 else f'barb{j-1}_{s}', (2.2 * q, -.8 - .2 * j, 13.5 + 3.4 * j))
    ink = ['#07050f', '#120d28', '#221848', '#3c2c74', '#6a54ac', '#a898dc']
    lune = ['#8a96c8', '#c8d2f0', '#f4f6ff', '#fffdf0']

    def coat(k):
        r, who, rim = scales(k.l, k.arc - k.around / 2, 1.7, 3, .8)
        up = k.n[..., 1] * .5 + .5
        n = fbm(k.p, .2, 4, 4)
        c = ramp(.08 + .32 * up + .28 * (1 - r) + .22 * (who - .5) + .35 * (n - .5), ink, 10)
        c = mix(c, c * .45, rim)
        g = np.zeros(c.shape)
        # Crescents down the flank, from thin to full
        w = ((k.l / 9.2) % 1 - .5) * 9.2
        y = k.p[..., 1] - 1.0
        side = np.abs(k.n[..., 0]) > .55
        phase = np.floor(k.l / 9.2) % 5
        disc = np.hypot(w, y) < 1.7
        bite = np.hypot(w - .5 - phase * .62, y) < 1.65
        cres = disc & ~bite & side
        c = mix(c, rgb('#f4f0d0'), cres)
        g[cres] = rgb('#d8dcff') * .85
        d, _, wh = cells(k.l * 1.2, k.arc * 1.2, 21)
        star = (d < .12) & (wh > .72)
        c = mix(c, rgb('#ffffff'), star); g[star] = rgb('#a8b8ff') * .7
        return c, g
    L = N * SEG
    keys = [(2.6, 0, 3.8, 3.4, 3.2, 2.1), (0, 0, 4.2, 3.8, 3.6, 2.1), (-12, 0, 4.0, 3.8, 3.6, 2.1), (-22, 0, 5.0, 4.6, 4.8, 2.1), (-34, -.6, 7.8, 7.0, 7.8, 2.0), (-46, 0, 5.4, 5.0, 5.0, 2.1), (-72, 0, 4.2, 4.2, 4.0, 2.1), (-112, 0, 2.2, 2.3, 2.2, 2.1), (-L, 0, .25, .3, .3, 2)]
    zs = [2.6] + [-(i * SEG) for i in range(N + 1)]
    cuts = [b.cut() for _ in range(13)]
    rings = along(keys, zs, joints, n=14)

    def belly(k):
        c, g = coat(k)
        n = fbm(k.p, .5, 3, 4)
        vein = np.abs(fbm(k.p, .45, 14, 3) - .5) < .02
        skin = ramp(.4 + .7 * (n - .5), ['#3a3a7a', '#6a74b8', '#a8b8e8', '#e8ecff'], 8)
        z = k.p[..., 2]
        thin = smooth(-20, -28, z) * smooth(-50, -41, z) * smooth(.55, -.1, k.n[..., 1])
        c = mix(c, skin, thin)
        c = mix(c, rgb('#2a1a5a'), vein * (thin > .5))
        g = g * (1 - thin[..., None]) + skin * (.55 * thin * (1 - .6 * vein))[..., None]
        return c, g, np.clip(1 - .62 * thin, 0, 1)
    i0 = 5
    b.tube('body', rings[:i0 + 1], coat, cut=[cuts[min(11, i // 3)] for i in range(i0)], ribs=dict(thick=.45, reach=.95))
    b.tube('belly', rings[i0:13], belly, cut=[cuts[min(11, (i + i0) // 3)] for i in range(12 - i0)], flags=TRANSLUCENT)
    b.tube('body', rings[12:], coat, cut=[cuts[min(11, (i + 12) // 3)] for i in range(len(rings) - 13)], ribs=dict(thick=.45, reach=.95))

    def moon(k):
        q = k.p - np.array([0, -1.0, -7.5 * SEG])
        n = fbm(q, .35, 5, 4)
        d, _, w = cells(np.arctan2(q[..., 0], q[..., 2]) * 3.2, q[..., 1] * .8, 7)
        c = ramp(.62 + .7 * (n - .5) - .22 * ((d < .3) & (w > .4)) + .1 * ((d > .3) & (d < .38) & (w > .4)), lune, 8)
        return c, c * .95
    b.ball('moon', (0, -1.0, -7.5 * SEG), 4.6, 'moon', moon, n=16, m=11, cut=cuts[2], density=6)

    def comb(k):
        ray = np.abs(np.sin(k.a * 2 * math.pi * 4)) < .2
        c = ramp(.2 + .75 * k.s + .15 * (k.r - .5), ['#221848', '#5a3aa0', '#a070e0', '#f0c8ff'], 7)
        return mix(c, c * .6, ray), rgb('#8a5ae8') * (.5 * k.s ** 2)[..., None], .92 - .3 * k.s
    for i in range(1, N - 1):
        z = -i * SEG
        top = float(np.interp(-z, [-k[0] for k in keys], [k[3] for k in keys]))
        h = float(np.interp(i, [1, 6, N - 2], [2.6, 4.2, 1.8]))
        b.tube('comb', blade([(0, top - .3, z), (0, top + h * .6, z - 1.4), (0, top + h, z - 3.8)], [2.1, 1.8, .3], [.36, .24, .06], f's{i}', up=(1, 0, 0), n=6), comb, cut=cuts[min(11, (i + 1) // 3)], share='comb%d' % (i % 2), flags=TRANSLUCENT)
    for s, q in (('l', 1), ('r', -1)):
        def sail(k):
            ray = np.abs(np.sin(k.p[..., 2] * .9 + 1.2)) < .14
            n = fbm(k.p, .25, 9, 4)
            c = ramp(.2 + .5 * n + .3 * k.s, ['#120d28', '#2c2060', '#5a3aa0', '#a070e0', '#f0c8ff'], 9)
            c = mix(c, rgb('#d8c8ff'), ray)
            d, _, w = cells(k.p[..., 0] * .8, k.p[..., 2] * .8, 4)
            star = (d < .13) & (w > .6)
            g = np.where(star[..., None], rgb('#e8ecff') * .9, rgb('#8a5ae8') * .25 * k.s[..., None])
            return mix(c, rgb('#ffffff'), star), g, np.clip(.78 - .2 * k.s + .2 * ray, 0, 1)
        z = -4 * SEG
        b.tube('wing', blade([(4.2 * q, 2.6, z), (9 * q, 6, z - 1), (14 * q, 8, z - 2.8), (19.5 * q, 9.2, z - 5), (25 * q, 9.5, z - 8.3), (31 * q, 8.4, z - 13), (34 * q, 7, z - 17)], [3.2, 7.0, 9.0, 9.6, 8.6, 5.4, .4], [1.2, .8, .6, .45, .35, .22, .05],
               lambda j, s=s: [('wing_' + s, None, 1), ('wing_' + s, None, 1), ('wing_' + s, 'wing2_' + s, .5), ('wing2_' + s, None, 1), ('wing2_' + s, 'wing3_' + s, .5), ('wing3_' + s, None, 1), ('wing3_' + s, None, 1)][j], n=10), sail, cut=cuts[1], share='wing', flags=TRANSLUCENT)
    b.tube('fluke', blade([(0, 0, -L + 3), (0, 5, -L - 3), (0, 10, -L - 9), (0, 12, -L - 15)], [1.8, 3.4, 2.8, .3], [.4, .3, .2, .05], f's{N-1}', up=(1, 0, 0), n=8), comb, cut=cuts[11], share='fluke', flags=TRANSLUCENT)
    b.tube('fluke', blade([(0, 0, -L + 3), (0, -5, -L - 3), (0, -10, -L - 9), (0, -12, -L - 15)], [1.8, 3.4, 2.8, .3], [.4, .3, .2, .05], f's{N-1}', up=(1, 0, 0), n=8), comb, cut=cuts[11], share='fluke', flags=TRANSLUCENT)
    hc = cuts[12]

    def skull(k):
        c, g = coat(k)
        n = fbm(k.p, .7, 3, 4)
        up = k.n[..., 1]
        c = mix(c, ramp(.4 + .6 * (n - .5) + .3 * up, ['#221848', '#5a4a9a', '#a898dc', '#f0ecff'], 8), smooth(.25, .7, up))
        gum = up < -.45
        c = np.where(gum[..., None], ramp(.5 + .6 * (n - .5), ['#2a0a3a', '#6a1a6a', '#b84a9a'], 5), c)
        return c, g * (~gum)[..., None]
    b.tube('head', along([(-2, .3, 4.0, 3.6, 1.8, 2.2), (2, .8, 5.0, 4.0, 1.8, 2.3), (6, 1.0, 5.2, 3.4, 1.7, 2.4), (10, .6, 4.2, 2.4, 1.5, 2.4), (14, .2, 3.0, 1.7, 1.2, 2.3), (17.2, 0, 1.6, .9, .8, 2.1)], [-2, 0, 2.4, 5, 7.6, 10.4, 13, 15.4, 17.2], [('head', 60)], n=16), skull, cut=hc)
    # The jaw is a gulper's: a rim of bone with a sack under it that opens like a net

    def sack(k):
        n = fbm(k.p, .5, 6, 4)
        fold = np.sin(k.a * 2 * math.pi * 9)
        c = ramp(.4 + .5 * (n - .5) + .14 * fold, ['#1a1040', '#3c2c74', '#6a54ac', '#c0a8f0'], 8)
        return c, rgb('#6a4ae0') * (.12 + .12 * fold)[..., None], .85 + 0 * n
    b.tube('jaw', along([(-1, -2.6, 4.2, .7, 1.2, 2.3), (4, -3.0, 5.4, .6, 1.3, 2.4), (9, -2.8, 4.6, .6, 1.2, 2.4), (14, -2.4, 3.0, .5, 1.0, 2.3), (17.6, -2.0, 1.2, .4, .6, 2.1)], [-1, 1.8, 4.6, 7.6, 10.6, 13.6, 16, 17.6], [('jaw', 60)], n=12), skull, cut=hc)
    b.tube('pouch', along([(-1, -3.4, 3.6, .6, 1.4, 2.1), (4, -3.8, 4.8, .6, 4.2, 2.0), (9, -3.4, 4.0, .6, 3.6, 2.0), (14, -2.8, 2.4, .5, 1.4, 2.1)], [-1, 1.6, 4, 6.6, 9.4, 12, 14], [('pouch', 60)], n=12), sack, cut=hc, flags=TRANSLUCENT)
    fang = lambda k: (ramp(.35 + .65 * k.s, ['#8a96c8', '#e8ecff', '#ffffff'], 5), rgb('#c8d0ff') * (.4 * k.s)[..., None])
    for s, q in (('l', 1), ('r', -1)):
        for j, z in enumerate((16, 13.6, 11.2, 8.8, 6.4, 4.0)):
            x = float(np.interp(z, [4, 9, 16], [4.4, 4.0, 1.9]))
            b.spike('fang', (x * q, -.6, z), (x * 1.04 * q, -3.6 + .25 * j, z + .3), .38, 'head', fang, cut=hc, share='fang', n=5, up=(0, 0, 1))
            if j < 5:
                b.spike('fang', (x * 1.0 * q, -2.6, z - 1.2), (x * 1.06 * q, .3 - .2 * j, z - 1.4), .32, 'jaw', fang, cut=hc, share='fang2', n=5, up=(0, 0, 1))
        b.ball('eye', (4.3 * q, 2.7, 5.4), 1.5, 'head', eye('#fff6c8', slit=True, glow=1.0), to=(q, .25, .5), n=12, m=8, cut=hc, share='eye', density=8, flags=WEAK)
        b.tube('horn', [Ring(p, ellipse(r, r, n=8), 'head') for p, r in zip([(2.4 * q, 3.8, 1), (4.4 * q, 8, -2.6), (4.0 * q, 12.4, -5.4), (1.6 * q, 15.6, -5.6), (-.4 * q, 16.8, -3.6)], (1.1, .9, .66, .4, .06))], lambda k: (ramp(.3 + .7 * k.s, lune, 6), rgb('#d8dcff') * (.7 * k.s ** 2)[..., None]), cut=hc, share='horn')
        b.tube('gill', blade([(4.2 * q, .4, -.5), (8.6 * q, 1.6, -3.4), (12.8 * q, 2.6, -7.4), (15 * q, 3, -11)], [3.0, 4.2, 3.2, .3], [.4, .28, .18, .05], 'gill_' + s, up=(0, 1, .2), n=8), sail, cut=hc, share='gill', flags=TRANSLUCENT)
        pts = [(2.2 * q, -.8 - .2 * j, 13.5 + 3.4 * j) for j in range(5)]
        b.tube('barb', [Ring(p, ellipse(r, r, n=6), f'barb{min(j, 3)}_{s}') for j, (p, r) in enumerate(zip(pts, (.4, .3, .24, .18, .05)))], lambda k: (ramp(.4 + .6 * k.s, ink[2:], 5), rgb('#b8a8ff') * (.8 * k.s ** 3)[..., None]), cut=hc, share='barb')
    return b.build()


if __name__ == '__main__':
    make()
