from sculpt import *


def make():
    """Peixe-Lua-Jangada: a sunfish as wide as a plaza. It lies on its side to sunbathe and people mistake it for a raft."""
    b = Beast('peixelua', density=7, atlas=1024, reach=8)
    b.bone('root', None, (0, 0, 0))
    b.bone('jaw', 'root', (0, -1.0, 11))
    b.bone('up', 'root', (0, 8.5, -5)); b.bone('up2', 'up', (0, 15.5, -8))
    b.bone('dn', 'root', (0, -8.5, -5)); b.bone('dn2', 'dn', (0, -15.5, -8))
    b.bone('rud', 'root', (0, 0, -10.5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('fin_' + s, 'root', (2.7 * q, -.6, 3.5))

    pal = ['#3a4a5c', '#5a7086', '#8098aa', '#a8bcc4', '#cfdcd8', '#eef0e2']

    def skin(k):
        n = fbm(k.p, .16, 4, 5)
        fine = fbm(k.p, .8, 7, 3)
        r = np.hypot(k.p[..., 1], k.p[..., 2])
        t = .60 + .75 * (n - .5) + .25 * (fine - .5) - .022 * np.maximum(r - 4, 0) + .08 * (k.r - .5)
        c = ramp(t, pal, 10)
        # Craters: this one wants to be the moon
        d, e, who = cells(k.p[..., 1] * .27, k.p[..., 2] * .27, 5)
        crater = (who > .42)
        c = mix(c, c * .70, crater & (d < .30))
        c = mix(c, np.minimum(1, c * 1.22 + .05), crater & (d > .30) & (d < .38))
        d2, _, w2 = cells(k.p[..., 1] * .75, k.p[..., 2] * .75, 9)
        c = mix(c, c * .78, (d2 < .22) & (w2 > .5))
        c = mix(c, rgb('#f8fbff'), marks(k, 3.5, 8, .08, .3) * .6)
        hem = smooth(9.6, 11.6, r) * smooth(-.5, .2, fine - .4)
        c = mix(c, ramp(.3 + .5 * (fine - .5), pal, 6), hem * .7)
        g = np.zeros(c.shape)
        halo = crater & (d > .32) & (d < .37)
        g[halo] = rgb('#bcd8ff') * .35
        return c, g
    cuts = [b.cut() for _ in range(4)]
    keys = [(12.6, -.6, .9, 1.0, 1.2, 2), (11.4, -.4, 1.5, 2.6, 2.6, 2.1), (8.5, 0, 2.3, 6.6, 6.2, 2.1), (4.5, 0, 2.9, 9.9, 9.6, 2.1), (0, 0, 3.05, 11.4, 11.2, 2.1), (-4.5, 0, 2.7, 10.9, 10.8, 2.2), (-8.5, 0, 1.9, 9.4, 9.2, 2.4), (-11, 0, 1.0, 8.4, 8.2, 2.8)]
    b.tube('body', along(keys, [12.6, 11.2, 8.8, 6, 3, 0, -3.2, -6.4, -9, -11], [('root', 60)], n=22), skin, cut=[cuts[0]] * 3 + [cuts[1]] * 2 + [cuts[2]] * 2 + [cuts[3]] * 2, ribs=dict(thick=.2, reach=.85))
    b.tube('jaw', along([(12.4, -1.5, .7, .3, .5, 2), (10.8, -2.0, 1.2, .5, 1.0, 2), (9.2, -2.6, .9, .4, .7, 2)], [12.4, 10.8, 9.2], [('jaw', 60)], n=8), skin, cut=cuts[0])
    b.tube('beak', [Ring((0, -.2, 12.2), ellipse(.8, .6, n=8), 'root'), Ring((0, -.6, 13.3), ellipse(.5, .35, n=8), 'root'), Ring((0, -.8, 13.7), ellipse(.05, .05, n=8), 'root')], lambda k: ramp(.4 + .5 * k.s, ['#8a7a5a', '#d8c89a', '#f8f0d0'], 4), cut=cuts[0])

    def vane(k):
        c, g = skin(k)
        ray = np.abs(np.sin(k.a * 2 * math.pi * 5)) < .22
        c = mix(c, ramp(.25 + .3 * k.s, pal, 6), .45 + .3 * k.s)
        return mix(c, c * .72, ray), g * 0
    for name, q in (('up', 1), ('dn', -1)):
        b.tube(name, blade([(0, 8.0 * q, -4.6), (0, 11.5 * q, -5.8), (0, 15.5 * q, -7.6), (0, 19.0 * q, -9.6), (0, 21.6 * q, -11.8)], [3.4, 2.9, 2.3, 1.5, .1], [1.3, .9, .6, .36, .05], lambda j: [(name, None, 1), (name, None, 1), (name, name + '2', .5), (name + '2', None, 1), (name + '2', None, 1)][j], up=(1, 0, 0), n=8), vane, cut=cuts[2], share='vane', ribs=dict(thick=.7, ribs=False))
    for i in range(5):
        y = (i - 2) * 3.5
        b.tube('rudder', blade([(0, y, -10.4), (0, y * 1.04, -12.4), (0, y * 1.05, -14.4 + abs(i - 2) * .5), (0, y * 1.03, -15.2 + abs(i - 2) * .6)], [1.95, 2.05, 1.7, .2], [.75, .45, .28, .06], 'rud', up=(1, 0, 0), n=8), vane, cut=cuts[3], share='rudder')
    for s, q in (('l', 1), ('r', -1)):
        b.tube('fin', blade([(2.6 * q, -.6, 3.6), (3.7 * q, -.2, 1.6), (4.4 * q, .1, -.6), (4.6 * q, .2, -2)], [1.0, 1.5, 1.2, .1], [.3, .24, .16, .04], 'fin_' + s, up=(q, 0, 0), n=8), vane, cut=cuts[1], share='fin')
        b.ball('eye', (1.75 * q, 1.0, 9.6), .85, 'root', eye('#f0d070', glow=.3), to=(q, .05, .2), n=10, m=6, cut=cuts[0], share='eye', density=10, flags=WEAK)
    return b.build()


if __name__ == '__main__':
    make()
