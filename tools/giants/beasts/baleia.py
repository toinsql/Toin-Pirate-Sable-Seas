from sculpt import *


def make():
    b = Beast('baleia', density=6, atlas=1024, reach=14)
    b.bone('root', None, (0, 0, 0))
    b.bone('head', 'root', (0, 0, 13))
    b.bone('jaw', 'head', (0, -3.2, 14))
    chain = [('head', 13), ('root', 11)]
    prev = 'root'
    for i, z in enumerate((-8, -19, -29, -38, -46)):
        b.bone(f't{i+1}', prev, (0, 0, z))
        prev = f't{i+1}'
    b.bone('fluke', 't5', (0, .4, -53))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 'root', (8.2 * q, -5, 8))
        b.bone('fin2_' + s, 'fin_' + s, (15 * q, -7.5, 2))
        b.bone('fl_' + s, 'fluke', (1.5 * q, .4, -54))
    spine = [('root', 13), ('t1', -8), ('t2', -19), ('t3', -29), ('t4', -38), ('t5', -46), ('fluke', -53)]

    top = ['#0e1420', '#182338', '#22324c', '#2f4460', '#46607c']
    belly = ['#8d9aa0', '#b9c1bd', '#dcdcce', '#f0ecdc']

    def hide(k, groove=True):
        n = fbm(k.p * np.array([1, 1, .5]), .22, 2, 5)
        fine = fbm(k.p, 1.1, 4, 3)
        t = .34 + .55 * (n - .5) + .35 * (fine - .5) + .10 * (k.r - .5)
        c = ramp(t, top, 9)
        # White underside with a torn border
        edge = -k.n[..., 1] * 1.05 + .9 * (fbm(k.p, .13, 8, 4) - .5) - .18
        bl = ramp(.62 + .5 * (fine - .5) + .4 * (n - .5) + .08 * (k.r - .5), belly, 7)
        white = smooth(-.02, .10, edge)
        c = mix(c, bl, white)
        speck = (cells(k.l * 1.3, k.arc * 1.3, 4)[0] < .2) & (np.abs(edge) < .5) & (cells(k.l * 1.3, k.arc * 1.3, 4)[2] < .4)
        c = mix(c, bl * .8, speck & (white < .5))
        if groove:
            g = np.abs(((k.a * 46) % 1) - .5) * 2
            low = smooth(-.12, -.42, k.n[..., 1]) * smooth(-24, -10, k.p[..., 2])
            c = mix(c, c * .52 + rgb('#3a2f3a') * .12, (g > .74) * low)
            c = mix(c, np.minimum(1, c * 1.1), (g < .22) * low * .8)
        c = mix(c, rgb('#8fa3b0'), marks(k, 5.5, 12, .10, .5) * .55 * (white < .6))
        c = mix(c, rgb('#0a0f18'), marks(k, 4.2, 31, .06, -1.6) * .6)
        on, s, pit = barnacles(k, .30, .8, 5)
        c = mix(c, ramp(s, ['#6f6b5c', '#b4ab92', '#e2dac0'], 4), on)
        c = mix(c, rgb('#2a2620'), on & pit)
        return c, white

    # Rose windows: rings of coloured light along the flanks
    windows = [(9.5, 1.9, 0), (1.5, 2.5, 1), (-7.5, 2.8, 2), (-16.5, 2.4, 3), (-24.5, 1.9, 4), (-31.5, 1.45, 5), (-37.5, 1.05, 6)]
    glass = [rgb(x) for x in ('#37e0d0', '#5aa8ff', '#ffc24d', '#ff6f91', '#9a7bff')]

    def rose(k, c, y0=1.6):
        glow = np.zeros(c.shape)
        for z0, r0, i in windows:
            for q in (1, -1):
                dx = k.p[..., 2] - z0
                dy = (k.p[..., 1] - y0 + .035 * z0 * 0) * 1.15
                on = (k.p[..., 0] * q > 0)
                r = np.hypot(dx, dy) / r0
                a = np.arctan2(dy, dx)
                petals = 8 if r0 > 2 else 6
                f = np.abs(((a / (2 * math.pi) * petals) % 1) - .5) * 2
                lead = (np.abs(r - .30) < .055) | (np.abs(r - .68) < .05) | (np.abs(r - 1) < .06) | ((f > .86) & (r > .3) & (r < 1))
                ins = (r < 1.03) & on
                which = np.where(r < .3, 2, np.where(r < .68, 0 + (np.floor(a / (2 * math.pi) * petals) % 2), 3 + (np.floor(a / (2 * math.pi) * petals + .5) % 2))).astype(int)
                col = np.array(glass)[which]
                lum = (.42 + .35 * k.r) * (1 - .25 * r)
                c = np.where((ins & ~lead)[..., None], col * (.30 + .30 * k.r[..., None]), c)
                c = np.where((ins & lead)[..., None], rgb('#0a0e17'), c)
                glow = np.where((ins & ~lead)[..., None], col * lum[..., None], glow)
        return c, glow

    def body(k):
        c, w = hide(k)
        moss = smooth(.60, .70, fbm(k.p, .2, 21, 4) + .16 * (k.n[..., 1] - .8)) * (k.n[..., 1] > .55)
        c = mix(c, ramp(.5 + .9 * (fbm(k.p, 1.6, 6, 3) - .5) + .3 * (k.r - .5), ['#1c3a2c', '#2f5a3a', '#5a8248', '#90a858'], 5), moss)
        return rose(k, c)

    keys = [(15.5, .4, 8.4, 7.2, 9.6, 2.2), (12, .3, 9.9, 8.1, 11.2, 2.2), (7, .2, 10.5, 8.8, 11.4, 2.2), (0, 0, 10.9, 9.2, 10.6, 2.15), (-8, 0, 10.2, 8.8, 9.6, 2.1), (-18, .1, 8.2, 7.6, 7.7, 2.05),
            (-29, .2, 5.7, 5.8, 5.6, 2), (-39, .3, 3.3, 4.2, 3.9, 2), (-47, .4, 1.8, 2.9, 2.7, 2), (-54, .4, 1.1, 1.3, 1.3, 2), (-56, .4, .3, .4, .4, 2)]
    zs = [15.5, 13, 10, 7, 3, -1, -5, -9, -13, -17, -21, -25, -29, -33, -37, -41, -45, -49, -53, -56]
    rings = along(keys, zs, spine, n=20)
    cuts = [b.cut() for _ in range(9)]
    b.tube('body', rings, body, cut=[cuts[min(8, max(0, i - 1) // 2)] for i in range(len(rings) - 1)], ribs=dict(thick=.42, reach=.8))

    # Rostrum: the narrow arched upper jaw, with its row of knobs
    hc = b.cut()
    up = [(12.5, 1.6, 8.8, 6.6, 3.2, 2.2), (18, 1.7, 8.2, 5.6, 2.4, 2.2), (24, 1.4, 7.2, 4.3, 1.9, 2.2), (30, .9, 5.9, 3.1, 1.6, 2.2), (36, .2, 4.3, 2.1, 1.3, 2.2), (41, -.5, 2.4, 1.3, 1.0, 2.1), (43, -.8, .9, .6, .6, 2)]

    def snout(k):
        c, w = hide(k, False)
        under = k.n[..., 1] < -.55
        c = np.where(under[..., None], ramp(.5 + .6 * (fbm(k.p, .9, 3, 3) - .5) + .2 * (k.r - .5), ['#5a2b38', '#8a4450', '#b4666a'], 5), c)
        knob = np.zeros(k.ao.shape, bool)
        shade = np.zeros(k.ao.shape)
        for z in np.arange(16, 42, 3.1):
            for x, r in ((0, .95), (.62, .8), (-.62, .8)):
                wx = x * np.interp(z, [12, 43], [8, 1.5])
                q = np.hypot(k.p[..., 2] - z, k.p[..., 0] - wx) / (r * np.interp(z, [12, 43], [1, .6]))
                h = (q < 1) & (k.n[..., 1] > .2)
                knob |= h
                shade = np.where(h, 1 - q, shade)
        c = np.where(knob[..., None], ramp(shade * .8 + .15 * k.r, ['#141c2a', '#34465c', '#6a8296', '#93a8b4'], 5), c)
        return c
    b.tube('head', along(up, [12.5, 16, 20, 24, 28, 32, 36, 39.5, 42, 43], [('head', 60)], n=18), snout, cut=hc)

    # Baleen: two curtains of plates
    def baleen(k):
        f = (k.l * 3.0) % 1
        c = ramp(.35 + .5 * (1 - np.abs(f - .5) * 2) + .25 * (k.r - .5), ['#2a2118', '#6b573a', '#b39a68', '#dcc890'], 5)
        return c
    for q in (1, -1):
        rs = []
        for z in np.linspace(15, 40, 8):
            x = np.interp(z, [12, 18, 24, 30, 36, 41], [7.2, 6.9, 6.0, 4.8, 3.3, 1.5])
            y = np.interp(z, [12, 24, 36, 41], [-1.6, -1.2, -1.3, -1.5])
            h = np.interp(z, [15, 26, 40], [1.9, 2.1, .7])
            rs.append(Ring((x * q, y - h * .4, z), ellipse(.42, h, n=6), 'head', t=(0, 0, 1)))
        b.tube('baleen', rs, baleen, cut=hc, share='baleen', density=4)

    # Lower jaw: a deep pleated bowl, flat inside
    jaw = [(10.5, -4.6, 8.0, 1.0, 5.4, 2.1), (14, -4.4, 9.1, 1.0, 6.4, 2.1), (18, -4.2, 9.2, .9, 6.3, 2.1), (24, -3.6, 8.6, .8, 5.4, 2.1), (31, -3.1, 7.1, .7, 4.0, 2.1), (37, -2.8, 5.0, .6, 2.6, 2.1), (42, -2.6, 2.6, .5, 1.4, 2.0), (44, -2.5, .8, .3, .5, 2)]

    def chin(k):
        c, w = hide(k, False)
        out = k.n[..., 1] < .35
        g = np.abs(((k.a * 46) % 1) - .5) * 2
        low = smooth(.1, -.15, k.n[..., 1])
        c = mix(c, c * .5 + rgb('#3a2f3a') * .12, (g > .72) * low)
        c = mix(c, np.minimum(1, c * 1.1), (g < .22) * low * .8)
        gum = ramp(.5 + .7 * (fbm(k.p, .8, 13, 3) - .5) + .2 * (k.r - .5), ['#4a1f2e', '#7c3646', '#a9565e', '#c97a78'], 6)
        return np.where(out[..., None], c, gum)
    b.tube('jaw', along(jaw, [10.5, 13, 16, 19, 23, 27, 31, 35, 39, 42, 44], [('jaw', 60)], n=18), chin, cut=hc)

    def tongue(k):
        return ramp(.5 + .8 * (fbm(k.p, .7, 5, 3) - .5) + .2 * (k.r - .5), ['#7a2d3c', '#ab4a56', '#d0706e'], 5)
    b.tube('jaw', along([(13, -3.4, 5.4, 1.5, 1, 2), (22, -2.9, 5.2, 1.6, 1, 2), (32, -2.6, 3.4, 1.0, 1, 2), (37, -2.6, .8, .3, .6, 2)], [13, 18, 24, 30, 34, 37], [('jaw', 60)], n=10), tongue, cut=hc, density=3)

    for q in (1, -1):
        s = 'l' if q > 0 else 'r'
        b.ball('eye', (7.75 * q, -.55, 18.6), .95, 'head', eye('#c98a2e', glow=.35), to=(q, -.05, .25), n=10, m=7, cut=hc, share='eye', density=10)
        b.ball('head', (7.5 * q, -.4, 18.4), 1.3, 'head', lambda k: ramp(.35 + .4 * (k.r - .5) + .3 * k.s, top, 7), to=(-q, .1, -.1), n=8, m=5, cut=hc, share='lid', density=5)
        # Flippers as long as a third of the body, white below, scalloped ahead
        fc = b.cut()
        pts = [(7.0 * q, -5, 8), (11 * q, -6.3, 5.6), (15 * q, -7.6, 2.4), (19 * q, -8.6, -1.4), (23 * q, -9.2, -5.4), (26.2 * q, -9.4, -9), (28 * q, -9.4, -11.5)]
        ch = [2.6, 3.1, 2.9, 2.6, 2.1, 1.4, .3]
        th = [1.4, 1.1, .85, .65, .5, .35, .1]

        def fin(k):
            c, w = hide(k, False)
            e = np.abs(np.sin(k.l * 1.15)) > .8
            edge = np.abs(k.n[..., 1]) < .5
            c = mix(c, rgb('#dfe2d8') * (.8 + .2 * k.r[..., None]), (edge & e) * .7)
            return c
        bo = lambda i, s=s: (('fin_' + s, 'root', .5), ('fin_' + s, None, 1.), ('fin_' + s, 'fin2_' + s, .5), ('fin2_' + s, None, 1.), ('fin2_' + s, None, 1.), ('fin2_' + s, None, 1.), ('fin2_' + s, None, 1.))[i]
        b.tube('fin', blade(pts, ch, th, bo, up=(.12 * q, 1, .05), n=8), fin, cut=fc, share='fin')
        # Flukes
        pts = [(0, .4, -52.5), (3 * q, .6, -54.2), (6.5 * q, .8, -56), (10 * q, 1.0, -58.2), (13 * q, 1.1, -61), (14.6 * q, 1.1, -63.4)]
        bo = lambda i, s=s: ('fluke', None, 1.) if i < 1 else ('fl_' + s, 'fluke', .6) if i == 1 else ('fl_' + s, None, 1.)
        b.tube('fluke', blade(pts, [2.6, 3.6, 3.4, 2.6, 1.6, .2], [1.0, .8, .6, .42, .28, .08], bo, up=(0, 1, 0), n=8), fin, cut=cuts[8], share='fluke')
    # Hump fin
    rs = [Ring((0, 8.0, -20), ellipse(.9, 3.2, n=8), 't2', up=(0, 0, 1), t=(0, 1, -.35)), Ring((0, 9.4, -20.8), ellipse(.6, 2.2, n=8), 't2', up=(0, 0, 1), t=(0, 1, -.45)),
          Ring((0, 10.6, -22), ellipse(.35, 1.2, n=8), 't2', up=(0, 0, 1), t=(0, 1, -.7)), Ring((0, 11.2, -23.2), ellipse(.08, .2, n=8), 't2', up=(0, 0, 1), t=(0, 1, -.8))]
    b.tube('body', rs, lambda k: hide(k, False)[0], cut=cuts[4])
    # Blowhole
    b.tube('blow', [Ring((0, 7.1, 14.5), ellipse(1.7, 1.9, n=10), 'head', up=(0, 0, 1), t=(0, 1, 0)), Ring((0, 8.0, 14.3), ellipse(1.3, 1.5, n=10), 'head', up=(0, 0, 1), t=(0, 1, 0)), Ring((0, 8.35, 14.2), ellipse(.8, 1.0, n=10), 'head', up=(0, 0, 1), t=(0, 1, 0))],
           lambda k: mix(ramp(.4 + .4 * (k.r - .5), top, 7), rgb('#05070b'), (np.abs(np.abs(k.p[..., 0]) - .32) < .16) & (k.p[..., 1] > 8.2) & (np.abs(k.p[..., 2] - 14.2) < .6)), cut=hc)
    return b.build()


if __name__ == '__main__':
    make()
