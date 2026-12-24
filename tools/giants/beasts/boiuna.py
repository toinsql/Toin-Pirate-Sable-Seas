from sculpt import *

SEG = 3.2
N = 38


def make():
    b = Beast('boiuna', density=7, atlas=1024, reach=7)
    b.bone('root', None, (0, 0, 0))
    b.bone('head', 'root', (0, 0, 0))
    b.bone('jaw', 'head', (0, -1.0, 1.6))
    prev = 'root'
    joints = [('head', 2.0)]
    for i in range(N):
        z = -i * SEG
        b.bone(f's{i}', prev, (0, 0, z))
        joints.append((f's{i}', z))
        prev = f's{i}'
    for s, q in (('l', 1), ('r', -1)):
        b.bone('hood_' + s, 's2', (2.4 * q, .6, -2.2 * SEG))
        b.bone('hood2_' + s, 'hood_' + s, (7.5 * q, 2.8, -2.4 * SEG))
    b.bone('tongue', 'jaw', (0, -.6, 9))

    night = ['#04060c', '#0a1020', '#13203a', '#1d3558', '#2f5a7c', '#5fa0a8']
    wood = ['#2b1a10', '#4a2e1b', '#7a4f2c', '#a87440', '#d3a660']

    def coat(k, size=1.05):
        r, who, rim = scales(k.l, k.arc - k.around / 2, size, 3, .8)
        up = k.n[..., 1] * .5 + .5
        t = .14 + .34 * up + .30 * (1 - r) + .26 * (who - .5) + .10 * (k.r - .5)
        # Diamonds along the back, the way old rivers snakes wear them
        w = np.abs(((k.l / 6.4) % 1) - .5) * 2
        across = np.abs(k.a - np.round(k.a)) * 2
        dia = np.abs(across * 2.1 + w * .8 - .62)
        c = ramp(t, night, 9)
        gold = ramp(.35 + .6 * (1 - r) + .2 * (k.r - .5), ['#3a2408', '#8a5a14', '#d89a2c', '#ffd873'], 5)
        c = mix(c, gold, (dia < .085))
        c = mix(c, ramp(t * .8 + .35, ['#0c2230', '#16505a', '#2f9a8c', '#9fe8c4'], 6), (across * 2.1 + w * .8 < .5) & (dia > .085))
        c = mix(c, c * .35, rim)
        # Belly planked like a hull
        low = k.n[..., 1] < -.42
        plank = (k.l / 1.05) % 1
        nail = (np.hypot(((k.l / 1.05) % 1 - .5) * 1.05, ((k.arc / 1.7) % 1 - .5) * 1.7) < .13)
        p = ramp(.42 + .5 * (fbm(k.p * np.array([.35, 1, 3.4]), .8, 6, 4) - .5) + .18 * (_h(np.floor(k.l / 1.05)) - .5) + .12 * (k.r - .5), wood, 8)
        p = mix(p, p * .35, plank < .14)
        p = mix(p, rgb('#c9b27a'), nail)
        c = np.where(low[..., None], p, c)
        e = np.where(((dia < .085) & ~low)[..., None], rgb('#ffb642') * .22, 0)
        return c, e

    def _h(i):
        return _hash(i, i * 0, i * 0, 4)
    from sculpt import _hash

    # Body
    L = N * SEG
    keys = [(2.4, 0, 1.9, 1.7, 1.7, 2.1), (0, 0, 2.2, 1.9, 1.9, 2.1), (-6, 0, 2.3, 2.1, 2.1, 2.1), (-16, 0, 2.9, 2.7, 2.7, 2.1), (-34, 0, 3.6, 3.4, 3.3, 2.1), (-62, 0, 3.7, 3.5, 3.4, 2.1), (-88, 0, 2.9, 2.8, 2.7, 2.1), (-106, 0, 1.8, 1.8, 1.7, 2.1), (-118, 0, .85, .9, .85, 2), (-L, 0, .12, .12, .12, 2)]
    zs = [2.4, 1.0] + [-(i * SEG / 2) for i in range(0, N * 2 + 1)]
    rings = along(keys, zs, joints, n=14)
    cuts = [b.cut() for _ in range(18)]
    b.tube('body', rings, coat, cut=[cuts[min(17, max(0, (i - 2)) // 4)] for i in range(len(rings) - 1)], ribs=dict(thick=.5, reach=.95))
    # Ridge of thorns like the pegs of a rail
    for i in range(2, 30, 1):
        z = -i * SEG - .6
        top = float(np.interp(-z, [-k[0] for k in keys], [k[3] for k in keys]))
        r = float(np.interp(i, [2, 6, 18, 30], [.35, .5, .62, .25]))
        b.spike('body', (0, top - .25, z), (0, top + r * 3.3, z - r * 2.4), r, f's{i}', lambda k: mix(ramp(.2 + .8 * k.s + .15 * (k.r - .5), ['#0a1020', '#2a4058', '#8a9a98', '#e8dcb4'], 6), rgb('#e8dcb4'), k.s > .85), n=5, cut=cuts[min(17, i // 2)], share='thorn', steps=2, up=(0, 0, 1))

    # Head: a skull shaped like a prow
    hc = b.cut()

    def face(k):
        c, e = coat(k, .8)
        under = k.n[..., 1] < -.5
        gum = ramp(.45 + .6 * (fbm(k.p, 1.4, 3, 3) - .5) + .2 * (k.r - .5), ['#3a0f1c', '#7c2338', '#b84a54', '#e08c84'], 5)
        c = np.where((under)[..., None], gum, c)
        lip = np.abs(k.n[..., 1] + .35) < .13
        c = mix(c, ramp(.6 + .3 * (k.r - .5), wood, 5), lip)
        return c, np.where(under[..., None], 0, e)
    up = [(-.5, .4, 2.5, 2.1, 1.0, 2.2), (2, .6, 3.4, 2.5, 1.2, 2.3), (4.5, .7, 3.9, 2.4, 1.2, 2.4), (7.5, .5, 3.3, 1.9, 1.1, 2.4), (10.5, .2, 2.4, 1.4, .9, 2.4), (13, -.1, 1.6, 1.0, .8, 2.3), (14.4, -.3, .7, .45, .45, 2)]
    b.tube('head', along(up, [-.5, 1.4, 3.2, 5, 7, 9, 11, 12.8, 14, 14.4], [('head', 60)], n=16), face, cut=hc)
    jw = [(-.2, -1.2, 2.3, .6, 1.2, 2.2), (3, -1.3, 3.3, .5, 1.3, 2.3), (6.5, -1.1, 3.1, .45, 1.2, 2.3), (10, -1.0, 2.1, .4, .9, 2.2), (12.6, -.9, 1.2, .35, .6, 2.1), (13.6, -.9, .4, .15, .25, 2)]

    def chin(k):
        c, e = coat(k, .8)
        top = k.n[..., 1] > .45
        gum = ramp(.45 + .6 * (fbm(k.p, 1.4, 9, 3) - .5) + .2 * (k.r - .5), ['#3a0f1c', '#7c2338', '#b84a54', '#e08c84'], 5)
        return np.where(top[..., None], gum, c), np.where(top[..., None], 0, e)
    b.tube('jaw', along(jw, [-.2, 1.6, 3.6, 6, 8.4, 10.6, 12.4, 13.6], [('jaw', 60)], n=14), chin, cut=hc)
    ivory = lambda k: ramp(.25 + .75 * k.s + .15 * (k.r - .5), ['#8a7650', '#cdbb8c', '#f4ead0', '#ffffff'], 6)
    for q in (1, -1):
        b.spike('fang', (1.5 * q, -.2, 11.4), (1.7 * q, -4.4, 11.0), .5, 'head', ivory, bend=(0, 0, .5), cut=hc, share='fang', n=6, up=(0, 0, 1), steps=4)
        b.spike('fang', (2.3 * q, -.2, 8.9), (2.5 * q, -2.6, 8.6), .36, 'head', ivory, cut=hc, share='fang2', n=5, up=(0, 0, 1))
        for j, z in enumerate((6.8, 5.2, 3.6)):
            b.spike('tooth', (2.9 * q, -.3, z), (3.0 * q, -1.6, z - .3), .26, 'head', ivory, cut=hc, share='tooth', n=5, up=(0, 0, 1), steps=2)
        for j, z in enumerate((11.2, 9.4, 7.6, 5.8)):
            b.spike('tooth', ((1.5 + .35 * j) * q, -.9, z), ((1.6 + .35 * j) * q, .7, z - .3), .24, 'jaw', ivory, cut=hc, share='tooth', n=5, up=(0, 0, 1), steps=2)
        # Lanterns for eyes: glass held by a wrought frame

        def lantern(k):
            a = k.a * 8
            bar = (np.abs(a - np.round(a)) < .10) | (np.abs(k.s - .52) < .045) | (k.s < .30)
            hot = smooth(.35, 1, k.s)
            c = ramp(.55 + .45 * hot + .15 * (k.r - .5), ['#a84a0c', '#ff9a24', '#ffd75e', '#fff6cf'], 6)
            e = np.where(bar[..., None], 0, c * (.75 + .35 * hot[..., None]))
            return np.where(bar[..., None], ramp(.3 + .5 * (k.r - .3), ['#0b0908', '#2b221b', '#5a4a36'], 4), c), e
        b.ball('eye', (3.25 * q, 1.95, 4.6), 1.45, 'head', lantern, to=(.8 * q, .22, .56), n=12, m=8, cut=hc, share='lantern', density=9, flags=WEAK)
        b.tube('head', blade([(3.0 * q, 3.0, 2.6), (3.7 * q, 3.35, 5.0), (2.9 * q, 2.9, 7.2)], [1.0, 1.4, .3], [.35, .45, .15], 'head', up=(q * .4, 1, 0), n=8), lambda k: coat(k, .6), cut=hc, share='brow')
        # Horns swept back, bound with rope
        def horn(k):
            c = ramp(.15 + .8 * k.s + .25 * (fbm(k.p, 1.2, 4, 3) - .5), ['#16120f', '#4a3a2a', '#9c8258', '#efe2b8'], 7)
            return mix(c, ramp(.5 + .5 * np.sin(k.arc * 9 + k.l * 7), ['#6b5230', '#c8a868'], 3), (np.abs(((k.l / 2.6) % 1) - .5) < .16) & (k.s < .7))
        pts = [(1.8 * q, 2.4, 1.0), (2.7 * q, 4.4, -1.6), (3.0 * q, 6.0, -5.2), (2.4 * q, 6.9, -9.2), (1.4 * q, 7.6, -12.6)]
        b.tube('horn', [Ring(p, ellipse(r, r, n=8), 'head') for p, r in zip(pts, (.95, .8, .58, .34, .05))], horn, cut=hc, share='horn')
        # Hood: a torn sail between spars of bone
        def sail(k):
            t = k.s
            cloth = ramp(.38 + .5 * (fbm(k.p, .5, 7, 4) - .5) + .12 * (k.r - .5) + .15 * np.sin(k.p[..., 2] * 2.2), ['#120f16', '#2a2030', '#4c3340', '#7c4a4a', '#b07a5c'], 8)
            mark = np.hypot(np.abs(k.p[..., 0]) - 7.4, (k.p[..., 2] + 7.6) * 1.0)
            ring = (np.abs(mark - 2.1) < .33) | (mark < .8)
            c = mix(cloth, ramp(.6 + .4 * (k.r - .5), ['#8a5a14', '#ffc24d', '#fff0b0'], 4), ring)
            spar = np.abs(np.sin(k.p[..., 2] * 1.05 + .4)) < .13
            c = mix(c, ramp(.5 + .3 * k.r, ['#3a2d20', '#8a7450', '#d9c79a'], 4), spar)
            e = np.where((ring & ~spar)[..., None], rgb('#ffb642') * .5, 0)
            return c, e
        zc = -2.3 * SEG
        pts = [(1.9 * q, .5, zc), (4.6 * q, 1.7, zc - .1), (7.5 * q, 2.9, zc - .3), (10.2 * q, 3.6, zc - .8), (12.2 * q, 3.8, zc - 1.6)]
        bo = lambda i, s=s_(q): [('s2', 'hood_' + s, .5), ('hood_' + s, None, 1.), ('hood_' + s, 'hood2_' + s, .5), ('hood2_' + s, None, 1.), ('hood2_' + s, None, 1.)][i]
        b.tube('hood', blade(pts, [5.2, 7.2, 7.4, 5.6, 1.6], [.9, .45, .35, .28, .1], bo, up=(-.35 * q, 1, 0), n=10), sail, cut=hc, share='hood')
    b.tube('tongue', [Ring((0, -.45, 2.5), ellipse(.9, .3, n=6), 'jaw'), Ring((0, -.4, 6), ellipse(.8, .25, n=6), 'jaw'), Ring((0, -.4, 9.4), ellipse(.55, .2, n=6), 'tongue'), Ring((0, -.4, 12.6), ellipse(.4, .16, n=6), 'tongue')], lambda k: ramp(.4 + .4 * (k.r - .5) + .3 * k.s, ['#2a0b1c', '#6a1a3c', '#c23a5c'], 4), cut=hc)
    for q in (1, -1):
        b.spike('tongue', (.15 * q, -.4, 12.4), (1.3 * q, -.4, 16.4), .3, 'tongue', lambda k: rgb('#c23a5c') * np.ones(k.p.shape), n=4, cut=hc, share='fork', steps=2)
    return b.build()


def s_(q):
    return 'l' if q > 0 else 'r'


if __name__ == '__main__':
    make()
