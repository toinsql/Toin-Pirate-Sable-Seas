from sculpt import *


def make():
    """Arraia-Véu: a manta as wide as a harbour, trailing veils of skin that the light goes through."""
    b = Beast('arraia', density=6, atlas=1024, reach=10)
    b.bone('root', None, (0, 0, 0))
    for s, q in (('l', 1), ('r', -1)):
        prev = 'root'
        for i, x in enumerate((5, 11, 17, 23)):
            b.bone(f'w{i}_{s}', prev, (x * q, 0, 1 - i * 1.3))
            prev = f'w{i}_{s}'
        b.bone('horn_' + s, 'root', (4.2 * q, -.2, 12))
        prev = 'root'
        for i in range(5):
            b.bone(f'v{i}_{s}', prev, ((7 + i * .5) * q, -.2, -10 - i * 6))
            prev = f'v{i}_{s}'
    prev = 'root'
    for i in range(6):
        b.bone(f't{i}', prev, (0, .3, -12 - i * 6))
        prev = f't{i}'

    top = ['#0a0d2a', '#141d4e', '#20347c', '#2f59a8', '#58a0cc', '#a8e0e0']
    low = ['#a9b4c8', '#d3dbe4', '#f2f5f4', '#ffffff']

    def skin(k, belly=True):
        n = fbm(k.p, .13, 4, 5)
        fine = fbm(k.p, .7, 9, 3)
        r = np.hypot(k.p[..., 0], k.p[..., 2])
        t = .30 + .7 * (n - .5) + .25 * (fine - .5) + .010 * r + .08 * (k.r - .5)
        c = ramp(t, top, 10)
        # Shoulder marks, white and torn, one pattern per animal
        m = np.abs(np.abs(k.p[..., 0]) - 6.5 - 2.4 * np.sin(k.p[..., 2] * .35)) < 1.5 + 1.6 * (n - .5)
        c = mix(c, ramp(.7 + .4 * (fine - .5), low, 5), m & (k.p[..., 2] > 1) & (k.p[..., 2] < 10.5))
        g = np.zeros(c.shape)
        # Rivers of light that follow the wing
        flow = np.abs(np.sin(np.abs(k.p[..., 0]) * .42 + 2.6 * fbm(k.p, .09, 21, 3) + k.p[..., 2] * .16))
        river = (flow < .055) & (np.abs(k.p[..., 0]) > 7)
        c = mix(c, rgb('#66ffe6'), river)
        g[river] = rgb('#2ce8d4') * .8
        dots = (cells(k.l * .6, k.arc * .6, 17)[0] < .13) & (np.abs(k.p[..., 0]) > 5)
        c = mix(c, rgb('#d8fff6'), dots)
        g[dots] = rgb('#7affea') * .55
        if belly:
            under = smooth(-.15, -.45, k.n[..., 1])
            w = ramp(.65 + .5 * (n - .5) + .2 * (fine - .5), low, 6)
            spots = (cells(k.l * .35, k.arc * .35, 6)[0] < .25) & (cells(k.l * .35, k.arc * .35, 6)[2] > .6)
            w = mix(w, rgb('#2a3350'), spots)
            gill = (np.abs(((k.p[..., 2] - 1) / 1.7) % 1 - .5) < .13) & (np.abs(k.p[..., 2] - 4.5) < 4.3) & (np.abs(np.abs(k.p[..., 0]) - 3.4) < 1.5)
            w = mix(w, rgb('#1a1f38'), gill)
            c = mix(c, w, under)
            g = g * (1 - under)[..., None]
        return c, g
    cuts = [b.cut() for _ in range(3)]
    b.tube('body', along([(14.5, 0, 2.6, .5, .5, 2.2), (12.5, 0, 4.8, 1.7, 1.4, 2.3), (8, .1, 6.4, 2.9, 2.2, 2.3), (1, .1, 6.8, 3.2, 2.4, 2.3), (-6, .1, 5.6, 2.5, 1.9, 2.2), (-11, .2, 3.0, 1.5, 1.1, 2.1), (-14.5, .3, 1.1, .8, .6, 2)], [14.5, 12.5, 9.5, 5, 0, -5, -9.5, -14.5], [('root', 60)], n=16),
           skin, cut=[cuts[0]] * 3 + [cuts[1]] * 2 + [cuts[2]] * 2, ribs=dict(thick=.35, reach=.6))
    # Mouth: a dark slot between the horns
    b.tube('mouth', [Ring((0, -.2, 13.9), ellipse(2.9, .75, n=10, power=3), 'root'), Ring((0, -.2, 14.9), ellipse(2.6, .55, n=10, power=3), 'root')], lambda k: ramp(.2 + .3 * (k.r - .5), ['#05060f', '#141a30'], 3), cut=cuts[0])
    for s, q in (('l', 1), ('r', -1)):
        wc = [b.cut(), b.cut()]
        pts = [(3.5, 0, 2.5), (8, .1, 2.2), (13, .1, 1.0), (18, 0, -1.0), (22.5, 0, -3.6), (26.5, 0, -7.2), (29.5, .1, -11.5)]
        ch = [11.5, 9.9, 7.9, 5.9, 4.1, 2.3, .2]
        th = [2.3, 1.7, 1.15, .8, .55, .32, .06]
        bones = [('root', None, 1), ('root', f'w0_{s}', .4), (f'w0_{s}', f'w1_{s}', .5), (f'w1_{s}', f'w2_{s}', .5), (f'w2_{s}', f'w3_{s}', .5), (f'w3_{s}', None, 1), (f'w3_{s}', None, 1)]
        b.tube('wing_' + s, blade([(x * q, y, z) for x, y, z in pts], ch, th, lambda j: bones[j], n=12), skin, cut=[wc[0]] * 3 + [wc[1]] * 3, share='wing', ribs=dict(thick=.5, ribs=False))
        b.tube('horn', blade([(3.6 * q, 0, 12), (4.3 * q, -.4, 15), (4.2 * q, -1.2, 18), (3.2 * q, -1.7, 20.4)], [1.1, 1.3, .95, .1], [.8, .55, .4, .08], 'horn_' + s, up=(q, .2, 0), n=8), skin, cut=cuts[0], share='horn')
        b.ball('eye', (5.7 * q, .2, 11.2), .72, 'root', eye('#48d8c8', glow=.5), to=(q, .1, .4), n=9, m=6, cut=cuts[0], share='eye', density=10, flags=WEAK)

        def veil(k):
            t = k.s
            ph = np.sin(k.a * 2 * math.pi * 6 + 3 * fbm(k.p, .3, 5, 3))
            c = ramp(.25 + .55 * t + .22 * ph + .12 * (k.r - .5), ['#1b2f8a', '#3b62d0', '#7a7cf0', '#d08af0', '#ffc4e8'], 9)
            g = np.zeros(c.shape)
            line = np.abs(ph) < .12
            g[line] = rgb('#b48aff') * .55
            hem = t > .93
            c = mix(c, rgb('#fff0ff'), hem)
            g[hem] = rgb('#ff9ce8') * .6
            return c, g, .62 - .28 * t + .2 * line
        rs = []
        for i in range(6):
            t = i / 5
            j = min(i, 4)
            rs.append(Ring(((7 + i * .55) * q, -.2, -8 - i * 6.2), ellipse(3.4 * (1 - .55 * t) + .12, .16 * (1 - t) + .05, n=8), f'v{j}_{s}' if i else 'root', t=(0, 0, -1), bone2=f'v{max(0, j-1)}_{s}' if i > 1 else None, w=.6 if i > 1 else 1))
        b.tube('veil', rs, veil, cut=cuts[2], share='veil', flags=TRANSLUCENT)
    zs = [-12, -18, -24, -30, -36, -42, -50]
    rs = [Ring((0, .3, z), ellipse(.95 * (1 - i / 6.6) + .05, .95 * (1 - i / 6.6) + .05, n=8), 'root' if i == 0 else f't{min(i, 6)-1}', t=(0, 0, -1), bone2=f't{min(i, 5)}', w=.5) for i, z in enumerate(zs)]
    b.tube('tail', rs, lambda k: skin(k, False), cut=cuts[2])
    b.spike('sting', (0, 1.0, -16), (0, 2.6, -23), .5, 't0', lambda k: ramp(.4 + .6 * k.s, ['#8a93a8', '#e8f0f4', '#ffffff'], 5), n=6, cut=cuts[2])
    return b.build()


if __name__ == '__main__':
    make()
