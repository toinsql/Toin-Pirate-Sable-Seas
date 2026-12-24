from sculpt import *


def make():
    """Breu, o Monge do Mar: a hill of night that rises out of a flat sea, looks at you, and asks for a ladle."""
    b = Beast('breu', density=5, atlas=1024, reach=12)
    b.bone('root', None, (0, 0, 0)); b.bone('chest', 'root', (0, 8, 0)); b.bone('neck', 'chest', (0, 20, 0)); b.bone('head', 'neck', (0, 26, .5))
    for s, q in (('l', 1), ('r', -1)):
        b.bone('eye_' + s, 'head', (3.1 * q, 33, 6.6))
        b.bone('arm_' + s, 'chest', (10.5 * q, 17.5, 0)); b.bone('fore_' + s, 'arm_' + s, (15 * q, 5, 2)); b.bone('hand_' + s, 'fore_' + s, (16 * q, -9, 6))
        for f in range(4):
            b.bone(f'fin{f}_{s}', 'hand_' + s, (16 * q + (f - 1.5) * 1.7, -13.4, 7.0)); b.bone(f'fin{f}b_{s}', f'fin{f}_{s}', (16 * q + (f - 1.5) * 1.9, -17, 7.6))
        b.bone('thumb_' + s, 'hand_' + s, (13.2 * q, -10.6, 7.6))
    b.bone('ladle', 'hand_r', (-16, -13, 8))
    for i in range(7):
        b.bone(f'bead{i}', 'chest', (6.4 * math.sin((i - 3) * .55), 17.0 - 3.2 * math.cos((i - 3) * .55), 8.2 * math.cos((i - 3) * .3)))
    pitch = ['#010103', '#04050b', '#090c18', '#121a2c', '#22324a', '#4a6a86']

    def tar(k, wet=1.0):
        # It is made of water that light never got to
        flow = fbm(k.p * np.array([1, .28, 1]), .5, 4, 5)
        drip = np.abs(fbm(k.p * np.array([1.2, .16, 1.2]), .9, 8, 3) - .5)
        t = .20 + .55 * (flow - .5) + .10 * (k.r - .5) + .10 * k.n[..., 1]
        c = ramp(t, pitch, 9)
        c = mix(c, rgb('#6a94b4'), smooth(.02, .0, drip) * .55)
        d, _, w = cells(k.l * .5, k.arc * .5, 6)
        spark = (d < .07) & (w > .95)
        c = mix(c, rgb('#a8e8ff'), spark)
        return c, np.where(spark[..., None], rgb('#6ad8ff') * .8, 0)
    cuts = [b.cut() for _ in range(8)]
    r = lambda y, w, f, bk, bone, b2=None, wt=1.0, z=0, p=2.2: Ring((0, y, z), ellipse(w, bk, f, n=18, power=p), bone, up=(0, 0, -1), t=(0, 1, 0), bone2=b2, w=wt)
    b.tube('torso', [r(-34, 15, 13, 12, 'root'), r(-24, 14.4, 12.4, 11.6, 'root'), r(-14, 13.4, 11.4, 10.6, 'root'), r(-4, 12.4, 10.4, 9.8, 'root'), r(5, 11.8, 9.6, 9.0, 'root', 'chest', .5), r(12, 12.4, 9.0, 8.4, 'chest'), r(17.6, 11.8, 7.8, 7.4, 'chest'), r(21, 8.2, 6.2, 6.0, 'chest', 'neck', .5), r(23.6, 5.4, 5.0, 4.8, 'neck')], tar, cut=[cuts[0], cuts[0], cuts[1], cuts[1], cuts[2], cuts[2], cuts[3], cuts[3]], ribs=dict(thick=.5, reach=.9))
    b.tube('head', [r(23.0, 4.4, 4.4, 4.2, 'neck', 'head', .5), r(26, 6.6, 6.6, 6.2, 'head', z=.4), r(30, 8.1, 7.9, 7.6, 'head', z=.4), r(34.6, 8.4, 8.0, 8.0, 'head', z=.2), r(38.6, 7.0, 6.6, 6.8, 'head'), r(41.4, 4.4, 4.2, 4.4, 'head'), r(42.6, 1.4, 1.4, 1.4, 'head')], tar, cut=cuts[4])

    def moonlit(k):
        q = (1 - k.s) * 1.25
        c = ramp(1 - q * .8 + .08 * (k.r - .5), ['#6a9ab0', '#c8f0ff', '#ffffff'], 5)
        return c, c * 1.0
    for s, q in (('l', 1), ('r', -1)):
        b.ball('eye', (3.1 * q, 33, 6.7), 1.75, 'eye_' + s, moonlit, to=(.32 * q, 0, 1), n=12, m=7, cut=cuts[4], share='eye', density=6, flags=WEAK)
        sh = np.array([10.5 * q, 17.5, 0]); el = np.array([15 * q, 5, 2]); wr = np.array([16 * q, -9, 6])
        b.tube('arm', [Ring(sh + (-3 * q, .4, 0), ellipse(4.2, 4.4, n=10), 'chest'), Ring(sh + (1 * q, -2, 0), ellipse(3.8, 3.9, n=10), 'arm_' + s, t=(.4 * q, -1, 0)), Ring((sh + el) / 2 + (.6 * q, 0, 0), ellipse(3.0, 3.0, n=10), 'arm_' + s, t=el - sh), Ring(el, ellipse(2.7, 2.7, n=10), 'arm_' + s, t=wr - sh, bone2='fore_' + s, w=.5), Ring((el + wr) / 2, ellipse(2.6, 2.6, n=10), 'fore_' + s, t=wr - el), Ring(wr, ellipse(1.9, 1.9, n=10), 'fore_' + s, t=wr - el, bone2='hand_' + s, w=.5)], tar, cut=cuts[5 if q > 0 else 6], share='arm', ribs=dict(thick=.4, ribs=False))
        b.tube('palm', [Ring(wr, ellipse(1.8, 1.6, n=8), 'hand_' + s, t=(0, -1, .2)), Ring(wr + (0, -2.4, .6), ellipse(3.6, 1.5, n=8), 'hand_' + s, t=(0, -1, .2)), Ring(wr + (0, -5.0, 1.1), ellipse(3.6, 1.1, n=8), 'hand_' + s, t=(0, -1, .2))], tar, cut=cuts[5 if q > 0 else 6], share='palm')
        for f in range(4):
            x = 16 * q + (f - 1.5) * 1.7
            b.tube('finger', [Ring((x, -13.2, 6.9), ellipse(.95, .85, n=6), f'fin{f}_{s}', t=(0, -1, .2)), Ring((x + (f - 1.5) * .2, -17, 7.6), ellipse(.75, .7, n=6), f'fin{f}_{s}', t=(0, -1, .2), bone2=f'fin{f}b_{s}', w=.5), Ring((x + (f - 1.5) * .4, -21.4, 7.9), ellipse(.3, .3, n=6), f'fin{f}b_{s}', t=(0, -1, .1))], tar, cut=cuts[5 if q > 0 else 6], share='finger')
        b.spike('finger', (13.4 * q, -10.4, 7.4), (10.6 * q, -15.4, 9.2), .9, 'thumb_' + s, tar, n=6, cut=cuts[5 if q > 0 else 6], share='thumb')

    def bead(k):
        n = fbm(k.p, 1.1, 5, 3)
        c = ramp(.45 + .6 * (n - .5) + .3 * k.n[..., 1], ['#2a120a', '#6a2c14', '#b0582a', '#f0a868'], 6)
        return mix(c, rgb('#ffe0a0'), np.abs(k.s - .5) < .06)
    for i in range(7):
        p = b.at(f'bead{i}') + np.array([0, 0, 1.0])
        b.ball('bead', p, 1.35, f'bead{i}', bead, n=8, m=6, cut=cuts[3], share='bead', to=(1, 0, 0))

    def oak(k):
        g = fbm(k.p * np.array([.4, 1.4, 1.4]), .9, 6, 4)
        c = ramp(.45 + .6 * (g - .5), ['#1a1410', '#3a2c20', '#5e4a34', '#8a7254'], 7)
        return mix(c, rgb('#3a4a50'), np.abs(((k.l / 4) % 1) - .5) < .08)
    b.tube('ladle', [Ring((-16, -13, -6), ellipse(.8, .8, n=8), 'ladle', t=(0, 0, 1)), Ring((-16, -13, 8), ellipse(.8, .8, n=8), 'ladle', t=(0, 0, 1)), Ring((-16, -13, 24), ellipse(.9, .9, n=8), 'ladle', t=(0, 0, 1))], oak, cut=cuts[7])
    b.tube('ladle', [Ring((-16, -17.5, 28), ellipse(4.4, 4.4, n=12), 'ladle', up=(0, 0, 1), t=(0, 1, 0)), Ring((-16, -14.5, 28), ellipse(5.2, 5.2, n=12), 'ladle', up=(0, 0, 1), t=(0, 1, 0)), Ring((-16, -10.6, 28), ellipse(5.4, 5.4, n=12), 'ladle', up=(0, 0, 1), t=(0, 1, 0))], oak, cut=cuts[7])
    b.tube('water', [Ring((-16, -10.7, 28), ellipse(4.9, 4.9, n=12), 'ladle', up=(0, 0, 1), t=(0, 1, 0)), Ring((-16, -10.2, 28), ellipse(4.6, 4.6, n=12), 'ladle', up=(0, 0, 1), t=(0, 1, 0))], lambda k: ramp(.5 + .5 * np.sin(k.p[..., 0] * 2 + k.p[..., 2]), ['#0a1a2a', '#1a4a6a', '#5a9ac0'], 5), cut=cuts[7])
    return b.build()


if __name__ == '__main__':
    make()
