from sculpt import *


def make():
    """What passes under the ship. Nobody has seen all of it. It has too many eyes."""
    b = Beast('sombra', density=4, atlas=1024, reach=14)
    b.bone('head', None, (0, 0, 0))
    js = [('head', 14)]
    prev = 'head'
    for i in range(9):
        z = -6 - i * 14
        b.bone(f's{i}', prev, (0, 0, z)); prev = f's{i}'
        js.append((f's{i}', z))
    b.bone('jaw', 'head', (0, -5, 18))

    def hide(k):
        n = fbm(k.p, .12, 3, 5)
        c = ramp(.35 + .7 * (n - .5) + .16 * k.n[..., 1] + .08 * (k.r - .5), ['#010204', '#050a10', '#0c1620', '#18262f', '#2a3a40'], 8)
        old = np.abs(fbm(k.p, .22, 14, 3) - .5) < .018
        c = mix(c, rgb('#4a5a58'), old * .5)
        d, e, w = cells(k.l / 5, k.arc / 5, 8)
        spot = (d < .12) & (w > .55) & (np.abs(k.n[..., 0]) > .5)
        return mix(c, rgb('#2a8a80'), spot), np.where(spot[..., None], rgb('#1fa898') * .6, 0)
    body = along([(44, -1, .8, .5, .5, 2.2), (38, 0, 9, 4, 4, 2.6), (26, 1, 15, 8, 6, 2.6), (10, 2, 17, 11, 9, 2.4), (-10, 2, 16, 12, 10, 2.3), (-34, 1, 13, 10, 8, 2.2), (-62, 0, 9, 7, 6, 2.2), (-90, 0, 5, 4.4, 4, 2.1), (-116, 0, 2, 2, 2, 2), (-128, 0, .2, .2, .2, 2)], [44, 40, 34, 26, 16, 6, -6, -20, -34, -48, -62, -76, -90, -104, -118, -128], js, n=16)
    b.tube('body', body, hide, flags=ARMOR)
    b.tube('jaw', [Ring((0, -4, 14), ellipse(13, 3.4, 4.4, n=14), 'jaw', t=(0, 0, 1)), Ring((0, -4.2, 28), ellipse(12, 2.4, 4, n=14), 'jaw', t=(0, 0, 1)), Ring((0, -3.6, 39), ellipse(7.4, 1.4, 2.6, n=14), 'jaw', t=(0, 0, 1)), Ring((0, -2.4, 44.6), ellipse(.8, .4, .6, n=14), 'jaw', t=(0, 0, 1))], hide, flags=ARMOR)
    ivory = lambda k: ramp(.25 + .7 * k.s, ['#18242a', '#4a5c5c', '#a8bcb0', '#e8f2e0'], 6)
    for q in (1, -1):
        for i in range(9):
            z = 41 - i * 3
            x = float(np.interp(-z, [-44, -38, -26, -14], [2, 9.4, 14, 15.5])) * q * .94
            b.spike('tooth', (x, -.6, z), (x * 1.02, -6.4 - (i % 3), z + 1.2), .8, 'head', ivory, n=5, share='tooth', up=(0, 0, 1), steps=2)
            b.spike('tooth', (x * .92, -3.2, z - 1.2), (x * .96, 2.4 + (i % 2) * 1.4, z), .7, 'jaw', ivory, n=5, share='tooth', up=(0, 0, 1), steps=2)
        for i, (x, y, z, r) in enumerate(((13.0, 6.2, 26, 3.0), (15.3, 3.6, 19, 2.0), (14.8, 8.4, 17.5, 1.7), (9.4, 6.4, 34, 1.7), (16.0, 6.4, 11, 1.4), (13.0, 10.6, 8, 1.2))):
            b.bone(f'eye{i}_{"l" if q > 0 else "r"}', 'head', (x * q * .9, y * .94, z))
            b.ball('eye', (x * q * .94, y * .96, z), r, f'eye{i}_{"l" if q > 0 else "r"}', eye('#ffb02a', slit=True, glow=1.0), to=(q, .55, .25), n=12, m=8, share=f'eye{i}', density=6, flags=WEAK)
        for i, (z, s) in enumerate(((4, 1.0), (-30, .72), (-64, .5))):
            jn = ['head', 's2', 's4'][i]
            w = [16, 12.6, 8][i]
            b.bone(f'fin{i}_{"l" if q > 0 else "r"}', jn, (w * q * .9, 0, z))
            b.tube('fin', blade([(w * q * .8, 0, z), ((w + 16 * s) * q, -3 * s, z - 8 * s), ((w + 28 * s) * q, -4 * s, z - 22 * s), ((w + 32 * s) * q, -3 * s, z - 36 * s)], [8 * s, 7 * s, 5 * s, .4], [1.4 * s, 1.0 * s, .6 * s, .1], f'fin{i}_{"l" if q > 0 else "r"}', n=8), hide, share=f'fin{i}')
    for i in range(12):
        z = -8 - i * 9
        y = float(np.interp(-z, [0, 10, 34, 62, 90, 118], [13, 14, 11, 7, 4.4, 2]))
        b.spike('spine', (0, y - 1, z + 3), (0, y + 7 - i * .4, z - 5), 2.0 - i * .1, f's{min(8, i * 9 // 14)}', hide, n=6, share='spine', flat=.3, up=(0, 0, 1))
    return b.build()


if __name__ == '__main__':
    make()
