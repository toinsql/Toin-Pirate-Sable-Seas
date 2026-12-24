from sculpt import *

N, SEG = 24, 5.0


def make():
    """Carranca-Rei: a king of the sea that wears the figurehead of every boat it ate, carved into one great wooden face."""
    b = Beast('carranca', density=6, atlas=1024, reach=9)
    b.bone('root', None, (0, 0, 0)); b.bone('head', 'root', (0, 0, 0)); b.bone('jaw', 'head', (0, -4.2, 3.0))
    b.bone('mask', 'head', (0, 2, 9)); b.bone('chin', 'jaw', (0, -5, 10))
    prev, joints = 'root', [('head', 3)]
    for i in range(N):
        b.bone(f's{i}', prev, (0, 0, -i * SEG)); joints.append((f's{i}', -i * SEG)); prev = f's{i}'
    for i in range(9):
        b.bone(f'mane{i}', 'head', (0, 0, -1.5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 's3', (6.5 * q, -2, -3 * SEG)); b.bone('fin2_' + s, 'fin_' + s, (14 * q, -4.4, -3.5 * SEG))
        b.bone('ear_' + s, 'mask', (7.4 * q, 6.5, 5))
    hide = ['#0a1a1c', '#143236', '#1f5450', '#3a8070', '#7ab89a']
    gold = ['#5a3208', '#b0701a', '#f0b83a', '#ffe58a']

    def coat(k):
        r, who, rim = scales(k.l, k.arc - k.around / 2, 2.1, 3, .8)
        up = k.n[..., 1] * .5 + .5
        c = ramp(.12 + .40 * up + .32 * (1 - r) + .24 * (who - .5) + .1 * (k.r - .5), hide, 10)
        c = mix(c, c * .4, rim)
        belly = k.n[..., 1] < -.45
        n = fbm(k.p, .5, 6, 4)
        c = np.where(belly[..., None], ramp(.55 + .6 * (n - .5) - .3 * (np.abs(np.sin(k.l * 1.3)) < .15), ['#6a5638', '#b89a6a', '#e8d3a0', '#fff2cc'], 7), c)
        # Rings of river paint
        band = np.abs(((k.l / 15) % 1) - .5)
        tri = np.abs(((k.a * 10) % 1) - .5) * 2
        c = mix(c, rgb('#c22a1e'), (band < .06) & ~belly)
        c = mix(c, rgb('#f4e6c4'), (band > .06) & (band < .06 + .06 * tri) & ~belly)
        return c
    L = N * SEG
    keys = [(3, 0, 5.2, 5.0, 4.8, 2.2), (0, 0, 5.8, 5.6, 5.3, 2.2), (-14, 0, 6.9, 6.6, 6.2, 2.2), (-40, 0, 7.2, 7.0, 6.6, 2.2), (-74, 0, 5.4, 5.4, 5.0, 2.2), (-100, 0, 2.8, 3.2, 2.8, 2.1), (-L, 0, .5, .7, .6, 2)]
    zs = [3] + [-(i * SEG) for i in range(N + 1)]
    cuts = [b.cut() for _ in range(13)]
    rings = along(keys, zs, joints, n=16)
    b.tube('body', rings, coat, cut=[cuts[min(11, i // 2)] for i in range(len(rings) - 1)], ribs=dict(thick=.7, reach=.95))

    def comb(k):
        ray = np.abs(np.sin(k.a * 2 * math.pi * 5)) < .22
        c = ramp(.2 + .7 * k.s + .2 * (k.r - .5), ['#5a120c', '#a8281a', '#e85a2a', '#ffb04a'], 6)
        return mix(c, c * .5, ray)
    for i in range(3, N - 2):
        z = -i * SEG
        top = float(np.interp(-z, [-k[0] for k in keys], [k[3] for k in keys]))
        h = float(np.interp(i, [3, 8, N - 3], [3.4, 4.6, 2.0]))
        b.tube('comb', blade([(0, top - .4, z), (0, top + h * .6, z - 1.6), (0, top + h, z - 4.2)], [2.6, 2.3, .4], [.45, .3, .08], f's{i}', up=(1, 0, 0), n=6), comb, cut=cuts[min(11, (i + 1) // 2)], share='comb%d' % (i % 2))
    for s, q in (('l', 1), ('r', -1)):
        b.tube('fin', blade([(6.0 * q, -2, -3 * SEG), (10 * q, -3.2, -3.2 * SEG), (14 * q, -4.4, -3.5 * SEG), (18.5 * q, -5.4, -4.1 * SEG), (21.5 * q, -5.8, -4.8 * SEG)], [3.6, 4.6, 4.8, 3.6, .3], [1.2, .8, .5, .3, .06], lambda j, s=s: [('fin_' + s, None, 1), ('fin_' + s, None, 1), ('fin_' + s, 'fin2_' + s, .5), ('fin2_' + s, None, 1), ('fin2_' + s, None, 1)][j], n=10), comb, cut=cuts[2], share='fin')
    b.tube('fluke', blade([(0, 0, -L + 2), (0, 4.4, -L - 3), (0, 9.6, -L - 8), (0, 12.5, -L - 13)], [2.4, 3.2, 2.6, .3], [.6, .4, .25, .05], f's{N-1}', up=(1, 0, 0), n=8), comb, cut=cuts[11], share='fluke')
    b.tube('fluke', blade([(0, 0, -L + 2), (0, -4.4, -L - 3), (0, -8.4, -L - 7), (0, -10.5, -L - 11)], [2.4, 3.0, 2.2, .3], [.6, .4, .25, .05], f's{N-1}', up=(1, 0, 0), n=8), comb, cut=cuts[11], share='fluke')

    # Under the wood: the soft face nobody has seen
    hc = cuts[12]

    def flesh(k):
        n = fbm(k.p, .45, 3, 4)
        d, _, w = cells(k.l * .5, k.arc * .5, 8)
        c = ramp(.5 + .7 * (n - .5) + .15 * (k.r - .5), ['#6a2a3a', '#b85a62', '#f0a08e', '#ffd8bc'], 8)
        c = mix(c, rgb('#8a3a52'), (d < .25) & (w > .5))
        return c
    b.tube('face', along([(-1, 0, 5.6, 5.4, 3.0, 2.2), (4, .4, 6.6, 6.0, 3.2, 2.3), (9, .6, 6.2, 5.2, 3.0, 2.4), (13, .2, 4.8, 3.6, 2.4, 2.4), (15.4, 0, 3.0, 2.0, 1.6, 2.3)], [-1, 2, 5, 8, 11, 13.6, 15.4], [('head', 60)], n=16), flesh, cut=hc, flags=WEAK)
    b.tube('jaw', along([(1, -4.6, 5.2, 1.2, 2.6, 2.3), (6, -4.8, 6.2, 1.0, 2.8, 2.4), (11, -4.6, 5.2, .9, 2.4, 2.4), (14.6, -4.4, 3.2, .7, 1.4, 2.3)], [1, 4, 7, 10, 12.6, 14.6], [('jaw', 60)], n=14), lambda k: np.where((k.n[..., 1] > .4)[..., None], ramp(.4 + .6 * (fbm(k.p, .8, 5, 3) - .5), ['#4a0f1c', '#8a2438', '#c85058'], 5), coat(k)), cut=hc)

    mc = b.cut()
    # The mask: planks, paint, bulging eyes, a grin of pegs
    paint_red, white, black, green = rgb('#c8281c'), rgb('#fbf3dc'), rgb('#120c0a'), rgb('#1e7a4a')

    def wood(k, base=None):
        grain = fbm(k.p * np.array([1.6, .35, 1.6]), .9, 6, 4)
        crack = np.abs(fbm(k.p * np.array([1, .3, 1]), .7, 9, 3) - .5) < .012
        c = ramp(.45 + .7 * (grain - .5) + .15 * (k.r - .5), ['#2e1808', '#5a3416', '#8a5626', '#b87e3e', '#dca860'], 8)
        return mix(c, c * .3, crack), grain

    def mask(k):
        c, g = wood(k)
        x, y = np.abs(k.p[..., 0]), k.p[..., 1]
        worn = g < .62
        c = mix(c, paint_red * (.65 + .6 * g[..., None]), worn & (y < 6.8) & (y > -2.2))
        c = mix(c, green * (.6 + .8 * g[..., None]), worn & (y >= 6.8))
        # War paint: white tears and black brows
        c = mix(c, white * (.75 + .4 * g[..., None]), worn & (np.abs(x - 3.6) < 1.0 + .12 * y) & (y < 1.2))
        c = mix(c, black, worn & (np.abs(y - 6.4 - .25 * x) < .7) & (x > 1.2) & (x < 7))
        c = mix(c, ramp(.7, gold, 0) if False else rgb('#f0b83a'), worn & (np.abs(y - 7.4) < .35))
        return c
    m = lambda z, y, w, u, d, p=2.6: Ring((0, y, z), ellipse(w, u, d, n=16, power=p), 'mask', t=(0, 0, 1))
    b.tube('mask', [m(6.5, 2.4, 8.4, 7.4, 4.8), m(10.5, 2.6, 8.0, 7.2, 4.6), m(13.6, 2.4, 6.8, 6.2, 4.0), m(16.0, 1.6, 5.4, 4.0, 3.0), m(17.4, 1.2, 4.6, 2.6, 2.4)], mask, cut=mc, flags=ARMOR)

    def nose(k):
        c, g = wood(k)
        return mix(c, paint_red * (.55 + .8 * g[..., None]), g < .66)
    b.tube('mask', [Ring((0, 6.4, 14.6), ellipse(1.2, 1.0, n=8), 'mask', t=(0, -.8, .6)), Ring((0, 4.0, 17.4), ellipse(1.9, 1.6, n=8), 'mask', t=(0, -.7, .7)), Ring((0, 1.4, 20.0), ellipse(3.2, 2.0, n=8), 'mask', t=(0, -.5, .8)), Ring((0, .2, 20.8), ellipse(1.8, 1.0, n=8), 'mask', t=(0, -.5, .8))], nose, cut=mc, flags=ARMOR)
    peg = lambda k: ramp(.45 + .4 * k.n[..., 1] + .2 * (k.r - .5), ['#a8946a', '#e8dab0', '#fffbea'], 4)
    for i in range(-4, 5):
        x = i * 1.05
        b.tube('tooth', [Ring((x, -.4, 17.2 - abs(i) * .35), box_(.5, .62), 'mask', up=(0, 0, 1), t=(0, -1, 0)), Ring((x, -3.6 + abs(i) * .12, 17.6 - abs(i) * .35), box_(.42, .5), 'mask', up=(0, 0, 1), t=(0, -1, 0))], peg, cut=mc, share='peg', hard=True)
        b.tube('tooth', [Ring((x, -6.2, 15.6 - abs(i) * .35), box_(.5, .6), 'chin', up=(0, 0, 1), t=(0, 1, 0)), Ring((x, -3.4, 16.2 - abs(i) * .35), box_(.42, .5), 'chin', up=(0, 0, 1), t=(0, 1, 0))], peg, cut=mc, share='peg', hard=True)

    def chin(k):
        c, g = wood(k)
        c = mix(c, paint_red * (.6 + .7 * g[..., None]), g < .6)
        return mix(c, black * (1 + g[..., None]), (np.abs(k.p[..., 0]) < 2.2) & (k.p[..., 1] < -6.4) & (g < .66))
    j = lambda z, y, w, u, d: Ring((0, y, z), ellipse(w, u, d, n=14, power=2.6), 'chin', t=(0, 0, 1))
    b.tube('chin', [j(3, -5.0, 7.0, 1.4, 3.0), j(8, -5.4, 7.0, 1.2, 3.2), j(12.6, -5.6, 5.8, 1.0, 3.0), j(16.4, -5.8, 4.6, .8, 2.4)], chin, cut=mc, flags=ARMOR)
    b.spike('beard', (0, -7.6, 14.5), (0, -15.5, 16.5), 2.2, 'chin', chin, n=7, cut=mc, up=(0, 0, 1), flags=ARMOR)
    for s, q in (('l', 1), ('r', -1)):
        def orb(k):
            r = (1 - k.s) * 1.25
            c = np.where((r < .22)[..., None], black, np.where((r < .34)[..., None], paint_red, white * (.85 + .15 * k.r[..., None])))
            c = mix(c, rgb('#8a1410'), (np.abs(np.sin(k.a * 2 * math.pi * 5)) < .06) & (r > .34) & (r < .7))
            return c, np.where((r < .34)[..., None] & (r > .22)[..., None], rgb('#ff4a2a') * .9, 0)
        b.ball('eye', (3.9 * q, 4.3, 14.6), 2.35, 'mask', orb, to=(.28 * q, .05, 1), n=12, m=8, cut=mc, share='eye', density=8, flags=WEAK)
        b.tube('ear', blade([(7.0 * q, 6.0, 6.5), (9.6 * q, 9.4, 5.6), (10.8 * q, 13.0, 4.4)], [2.4, 2.0, .3], [.9, .6, .1], 'ear_' + s, up=(-q * .6, .4, .5), n=8), mask, cut=mc, share='ear')
        b.spike('horn', (4.6 * q, 8.6, 9.0), (8.4 * q, 16.4, 5.6), 1.25, 'mask', lambda k: ramp(.2 + .8 * k.s + .2 * np.sin(k.l * 4), ['#2e1808', '#8a6a3a', '#e8d3a0', '#fffbea'], 6), n=8, bend=(1.6 * q, 0, 0), cut=mc, share='horn', steps=4)
    # A mane of carved flames
    for i in range(9):
        a = math.radians(-100 + i * 25)
        d = np.array([math.sin(a), math.cos(a), 0])
        o = np.array([0, 1.2, 0])
        b.tube('mane', blade([o + d * 5.6 + (0, 0, 4), o + d * 10.4 + (0, 0, 1.6), o + d * 14.6 + (0, 0, -3.2), o + d * 16.4 + (0, 0, -8.4)], [2.6, 3.0, 2.2, .2], [.9, .7, .45, .08], f'mane{i}', up=(0, .2, 1), n=8), lambda k, i=i: mix(wood(k)[0], (rgb('#e8a02a') if i % 2 else paint_red) * (.6 + .7 * wood(k)[1][..., None]), (wood(k)[1] < .6)), cut=hc, share='mane%d' % (i % 2))
    return b.build()


def box_(w, h): return np.array([(0, h), (w, h), (w, 0), (w, -h), (0, -h), (-w, -h), (-w, 0), (-w, h)], float)


if __name__ == '__main__':
    make()
