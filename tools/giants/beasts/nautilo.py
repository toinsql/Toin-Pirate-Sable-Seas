from sculpt import *


def make():
    """Nautilo-Torre: a spiral of nacre with a door. When it is afraid the door shuts and the whole tower just floats."""
    b = Beast('nautilo', density=6, atlas=1024, reach=9)
    b.bone('root', None, (0, 0, 0))
    T0 = math.radians(-68)
    turns = 2.35
    N = 30

    def place(t):
        """Along the spiral: t 0 is the mouth, 1 the heart of the shell. The mouth looks ahead from below."""
        a = t * turns * 2 * math.pi
        r = 11.2 * math.exp(-1.12 * t * turns)
        ang = T0 - a
        return np.array([0, math.sin(ang) * r + 2.2, math.cos(ang) * r - 1.0]), r
    c0, _ = place(0.0)
    fwd = c0 - place(.004)[0]
    fwd /= np.linalg.norm(fwd)
    top = np.array([0, fwd[2], -fwd[1]])

    def ahead(u, v=0, x=0):
        return c0 + fwd * u + top * v + np.array([x, 0, 0])
    b.bone('hood', 'root', ahead(-.4, 5.0))
    b.bone('body', 'root', ahead(0))
    for i in range(10):
        for j in range(5):
            b.bone(f'k{i}_{j}', 'body' if j == 0 else f'k{i}_{j-1}', (60 + 6 * i, 0, -2.6 * j))
    b.bone('funnel', 'body', ahead(1.5, -3.6))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('eye_' + s, 'body', ahead(1.6, 1.2, 4.3 * q))

    cream = ['#a8906a', '#d2bd94', '#efe2c2', '#fffaf0']
    flame = ['#5a1a10', '#94301a', '#c85a2a', '#e8945a']
    def shell(k):
        t = k.s
        n = fbm(k.p, .35, 4, 4)
        x = np.sin(k.a * 2 * math.pi)
        c = ramp(.72 + .4 * (n - .5) + .10 * (k.r - .5) + .12 * k.n[..., 1], cream, 7)
        # Tiger stripes that branch towards the middle
        s = np.sin(k.l * 1.15 + 1.9 * np.abs(x) + 2.6 * (fbm(k.p, .5, 9, 3) - .5))
        stripe = (s > .15 + .75 * np.abs(x)) & (k.ring > 2.5)
        c = mix(c, ramp(.5 + .6 * (n - .5) + .15 * (k.r - .5), flame, 6), stripe)
        growth = np.abs(np.sin(k.l * 4.4)) < .10
        c = mix(c, c * .82, growth)
        # Portholes along the outer wall, one per chamber
        u = (k.l / 3.4) % 1 - .5
        w = np.minimum(k.a, 1 - k.a) * k.around
        hole = np.hypot(u * 3.4, w * 1.0) < .55
        frame = (np.hypot(u * 3.4, w) >= .55) & (np.hypot(u * 3.4, w) < .85)
        live = (k.ring > 3) & (k.ring < 20)
        c = mix(c, rgb('#c89a3a'), frame & live)
        c = mix(c, rgb('#ffd070'), hole & live)
        g = np.where((hole & live)[..., None], rgb('#ffb84a') * .95, 0)
        lipz = k.ring < 1.0
        pearl = ramp(.5 + .5 * np.sin(k.arc * .9 + k.l * 2), ['#c8a8e0', '#a8d8e8', '#f8d0e0', '#fffaf0'], 8)
        c = mix(c, pearl, lipz)
        on, sh, pit = barnacles(k, .25, .8, 4)
        c = mix(c, ramp(sh, ['#6f6b5c', '#b4ab92', '#e2dac0'], 4), on)
        return c, g
    cuts = [b.cut() for _ in range(6)]
    rs = []
    ts = np.linspace(0, 1, N) ** 1.0
    for i, t in enumerate(ts):
        c, r = place(t)
        c2, _ = place(min(1, t + .004)); c1, _ = place(max(0, t - .004))
        outward = c - np.array([0, 2.2, -1.0])
        h = r * .52
        rs.append(Ring(c * np.array([1, 1, 1]) - outward * 0, ellipse(h * 1.12, h * .92, h * .80, n=14, power=2.1), 'root', up=outward, t=c2 - c1))
    b.tube('shell', rs, shell, cut=[cuts[min(5, i // 5)] for i in range(N - 1)], flags=ARMOR)
    def flesh(k):
        n = fbm(k.p, .7, 3, 4)
        c = ramp(.5 + .7 * (n - .5) + .15 * (k.r - .5), ['#8a4a3a', '#c87a5a', '#f0b48a', '#ffe0c0'], 7)
        d, _, w = cells(k.l * .9, k.arc * .9, 5)
        return mix(c, rgb('#a83a2a'), (d < .22) & (w > .5))
    ring = lambda u, w, h, v=0: Ring(ahead(u, v), ellipse(w, h, n=12), 'body', up=top, t=fwd)
    b.tube('body', [ring(-1.5, 5.4, 4.5), ring(1.4, 5.0, 4.3), ring(3.6, 3.7, 3.3, -.2), ring(4.9, 1.7, 1.5, -.4)], flesh, cut=cuts[0])

    def door(k):
        c, g = shell(k)
        n = fbm(k.p, .8, 6, 4)
        c = ramp(.45 + .7 * (n - .5) + .2 * (k.r - .5), ['#4a2014', '#7a3a20', '#b0683a', '#e0a870'], 7)
        d, e, w = cells(k.l * .8, k.arc * .8, 12)
        c = mix(c, rgb('#fff0d0'), d < .16)
        return c, g * 0
    lid = lambda u, v, w, h, tilt: Ring(ahead(u, v), ellipse(w, h, h * 1.15, n=10), 'hood', up=top, t=fwd - top * tilt)
    b.tube('hood', [lid(-1.2, 5.2, 4.4, .8, .05), lid(2.6, 5.1, 5.2, 1.15, .15), lid(6.2, 4.2, 4.4, 1.0, .35), lid(9.0, 2.8, 2.6, .7, .55), lid(10.4, 1.9, .5, .3, .7)], door, cut=cuts[0], flags=ARMOR)
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye', ahead(1.6, 1.2, 4.7 * q), 1.35, 'eye_' + s, eye('#ffb03a', slit=True, glow=.5), to=(q, .05, .45), n=12, m=7, cut=cuts[0], share='eye', density=9, flags=WEAK)
    ten = lambda k: (mix(ramp(.4 + .5 * k.s + .2 * (k.r - .5), ['#a85a48', '#e89a78', '#ffe0c8'], 6), rgb('#a83a2a'), np.sin(k.l * 4) > .6), np.zeros(k.p.shape))
    for i in range(10):
        rs = [Ring((60 + 6 * i, 0, -2.6 * j), ellipse(.55 * (1 - j / 5.6) + .06, .55 * (1 - j / 5.6) + .06, n=6), f'k{i}_{min(j, 4)}', t=(0, 0, -1)) for j in range(6)]
        b.tube('tentacle', rs, ten, cut=cuts[0], share='ten', density=6)
    pipe = lambda u, v, w: Ring(ahead(u, v), ellipse(w, w * .78, n=8), 'funnel', up=top, t=fwd - top * .25)
    b.tube('funnel', [pipe(.8, -3.4, 1.5), pipe(3.6, -4.2, 1.0), pipe(5.4, -4.7, 1.25)], flesh, cut=cuts[0])
    return b.build()


if __name__ == '__main__':
    make()
