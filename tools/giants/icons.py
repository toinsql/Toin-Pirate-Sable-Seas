"""Item pictures, 16x16, drawn by code like the rest. python3 tools/giants/icons.py"""
import os
import numpy as np
from PIL import Image

OUT = 'src/main/resources/assets/sableseas/textures/item'


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
def draw(name, rows, pal, glow=None):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, len(rows), [len(r) for r in rows])
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c not in ' .': im.putpixel((x, y), rgb(pal[c]))
    os.makedirs(OUT, exist_ok=True)
    im.save(f'{OUT}/{name}.png')


draw('giant_meat', [
    '................',
    '.....aaaaaa.....',
    '...aabbbbbbaa...',
    '..abbccccccbba..',
    '.abccdddcccccba.',
    '.abcddeedccddcba',
    'abccdeffeddcccba',
    'abcddeffedcccdba',
    'abcccdeeddcccdba',
    '.abcccddccccddba',
    '.abbdccccccddbba',
    '..abbdddddddbba.',
    '...agbbbbbbbba..',
    '....agggggbba...',
    '.....aaaaaaa....',
    '................'], dict(a='#3a0d14', b='#e8c9ae', c='#b23a40', d='#d05a52', e='#efe0c0', f='#c9b48a', g='#caa58c'))
draw('giant_steak', [
    '................',
    '.....aaaaaa.....',
    '...aabbbbbbaa...',
    '..abbccccccbba..',
    '.abccdddcccccba.',
    '.abcddeedccddcba',
    'abccdeffeddcccba',
    'abcddeffedcccdba',
    'abcccdeeddcccdba',
    '.abcccddccccddba',
    '.abbdccccccddbba',
    '..abbdddddddbba.',
    '...agbbbbbbbba..',
    '....agggggbba...',
    '.....aaaaaaa....',
    '................'], dict(a='#2a130a', b='#c98d4e', c='#7a4222', d='#9a5a2e', e='#efe0c0', f='#c9b48a', g='#a86f3a'))
draw('giant_bone', [
    '................',
    '...........aa...',
    '..........abba..',
    '.........abccba.',
    '.........abcccba',
    '........abcccba.',
    '.......abccba...',
    '......abccba....',
    '.....abcdba.....',
    '....abcdba......',
    '..aabcdba.......',
    '.abbccdba.......',
    '.abcccdba.......',
    '..abccba........',
    '...abba.........',
    '....aa..........'], dict(a='#5f5236', b='#f3ead0', c='#ddd0a8', d='#b9a77c'))
draw('carving_knife', [
    '............aaa.',
    '...........abba.',
    '..........abcba.',
    '.........abccba.',
    '........abccba..',
    '.......abccba...',
    '......abccba....',
    '.....abccba.....',
    '....abccda......',
    '...abccda.......',
    '...acbda........',
    '..eeada.........',
    '.effea..........',
    '.fgfe...........',
    'efge............',
    '.ee.............'], dict(a='#2b3440', b='#eef6fa', c='#b9c7d2', d='#7e8c99', e='#2e1c10', f='#8a5a30', g='#c08a4c'))


# ------------------------------------------------------------ painted with a few round and straight strokes
class Icon:
    """Shaded shapes on 16x16, lit from the top left, with a dark line around them at the end."""
    def __init__(self): self.c = np.zeros((16, 16, 4)); self.y, self.x = np.mgrid[0:16, 0:16] + .5

    def put(self, mask, t, pal):
        pal = np.array([[int(h[i:i + 2], 16) for i in (1, 3, 5)] for h in pal], float)
        q = np.clip((t * len(pal)).astype(int), 0, len(pal) - 1)
        self.c[mask] = np.concatenate([pal[q], np.full(q.shape + (1,), 255.)], -1)[mask]
        return self

    def orb(self, cx, cy, rx, ry, pal, hole=0, turn=0):
        ca, sa = np.cos(turn), np.sin(turn)
        dx, dy = self.x - cx, self.y - cy
        u, v = (dx * ca + dy * sa) / rx, (-dx * sa + dy * ca) / ry
        d = np.hypot(u, v)
        t = .62 - .42 * (dx / rx * .6 + dy / ry * .8) - .12 * d
        return self.put((d <= 1) & (d >= hole), t, pal)

    def bar(self, a, b, w0, w1, pal, bend=0):
        a, b = np.array(a, float), np.array(b, float)
        best = np.full((16, 16), 9.); side = np.zeros((16, 16)); along = np.zeros((16, 16))
        n = np.array([-(b - a)[1], (b - a)[0]]) / np.hypot(*(b - a))
        for k in np.linspace(0, 1, 40):
            p = a + (b - a) * k + n * bend * np.sin(k * np.pi)
            w = w0 + (w1 - w0) * k
            d = np.hypot(self.x - p[0], self.y - p[1]) / w
            m = d < best
            best[m] = d[m]; side[m] = ((self.x - p[0]) * .6 + (self.y - p[1]) * .8)[m] / w; along[m] = k
        self.along = along
        return self.put(best <= 1, .55 - .45 * side, pal)

    def dot(self, x, y, color): self.c[y, x] = rgb(color); return self

    def dots(self, spots, color):
        for x, y in spots: self.dot(x, y, color)
        return self

    def save(self, name, line):
        a = self.c[..., 3] > 0
        edge = np.zeros_like(a)
        for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)): edge |= np.roll(a, (dy, dx), (0, 1))
        edge &= ~a
        edge[0, :] &= a[1, :]; edge[-1, :] &= a[-2, :]; edge[:, 0] &= a[:, 1]; edge[:, -1] &= a[:, -2]
        self.c[edge] = rgb(line)
        Image.fromarray(self.c.astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png')


gold = ['#6a3d0c', '#a86a18', '#dca030', '#f8d468', '#fff4b8']
bone = ['#8a7a5a', '#b8a680', '#ddd0ac', '#f6efda']
wood = ['#3a2210', '#5e3a1c', '#84562c', '#a87844']
teal = ['#0c3a44', '#14626a', '#209a94', '#5ad8c0', '#c0fff0']

Icon().bar((8, 1.5), (8, 4), .7, .7, gold).orb(8, 9.2, 4.6, 5, ['#6a2a08', '#c86410', '#ffae30', '#ffe07a', '#fffbd8']).orb(8, 9.4, 1.3, 3.2, ['#1a0a04']).bar((4.5, 4.2), (11.5, 4.2), .7, .7, gold).bar((5, 14.2), (11, 14.2), .7, .7, gold).dot(7, 7, '#fff8d0').save('boiuna_lantern', '#2a1006')
Icon().orb(8, 9.4, 5, 4.8, gold, hole=.62).orb(8, 4.4, 2.6, 2.4, teal).dot(7, 3, '#ffffff').save('norato_ring', '#2a1a06')
Icon().bar((2.5, 13.5), (9, 6), 2.0, 1.4, ['#4a0f22', '#7a1c36', '#b03250', '#e0647a'], bend=-2.6).bar((9, 6), (13.4, 3.4), 1.2, .5, ['#4a0f22', '#7a1c36', '#b03250', '#e0647a'], bend=2.2).dots([(3, 11), (5, 10), (7, 9), (9, 7), (11, 5)], '#f0c8b0').bar((1.6, 11.6), (4.6, 14.6), .8, .8, gold).save('kraken_grapple', '#1e0610')
Icon().bar((2.6, 13.4), (8.6, 7.4), .9, .9, wood).orb(10.6, 5.2, 3.9, 3.5, ['#6a2408', '#b04a10', '#ea7e20', '#ffb850', '#ffe8a8'], turn=-.7).dots([(9, 4), (11, 5), (12, 3), (10, 7)], '#3a1206').bar((7.2, 6.4), (9.6, 8.8), .7, .7, teal).save('thunder_club', '#200a04')
Icon().orb(9.6, 6.2, 4.6, 4.4, ['#7a4632', '#b87858', '#e8b48c', '#fce4c4']).bar((8.6, 9.4), (3.2, 13.2), 2.2, .7, ['#7a4632', '#b87858', '#e8b48c', '#fce4c4']).orb(9.8, 6.2, 2.4, 2.2, ['#8a3a4a', '#d06a74', '#ffa8a0']).orb(10, 6.4, 1.0, .9, ['#4a1424']).dots([(6, 3), (12, 2), (14, 6)], '#fff8e0').save('hermit_conch', '#2e140c')
Icon().bar((13.4, 2.6), (6.6, 9.4), .8, .8, wood).orb(5.4, 10.6, 3.8, 3.4, ['#1a1a2a', '#34344e', '#56567c']).orb(5.4, 10.2, 2.4, 1.9, ['#020208', '#101038', '#2a2a80']).dot(5, 10, '#a0a0ff').save('umibozu_ladle', '#0a0a14')
Icon().bar((2.4, 13.6), (10, 6), .7, .7, ['#2a3a6a', '#4a64a8', '#8ab0f0']).bar((10, 6), (13.8, 2.2), 1.3, .4, ['#3a8ad0', '#8ad8ff', '#f0ffff']).bar((8.2, 4.4), (11.6, 7.8), .6, .6, gold).dots([(12, 7), (13, 6), (7, 2), (8, 3), (14, 8), (6, 3)], '#fff27a').save('storm_harpoon', '#0a1230')
Icon().bar((3, 13), (7.4, 4), .7, .5, ['#1a2430', '#34485a', '#5a7890'], bend=-2).orb(10.4, 6.4, 3.7, 3.7, ['#0a5a6a', '#1ac0b8', '#8affe0', '#f0fff4']).dot(9, 5, '#ffffff').dots([(5, 11), (3, 9)], '#5a7890').save('abyss_lure', '#06141c')
Icon().orb(8, 8, 6, 6, ['#0a2a5a', '#1a5a9a', '#3a9ad0', '#8ae0f0']).orb(8, 8, 4.3, 4.3, ['#dff8ff'], hole=.8).orb(8.4, 8.2, 2.3, 2.3, ['#061430', '#0c2450']).dots([(3, 5), (4, 3), (12, 12), (13, 10), (6, 2), (10, 13)], '#e8fcff').save('maelstrom_heart', '#040c20')
Icon().bar((2.6, 13.4), (5.6, 10.4), .8, .8, wood).bar((5.4, 10.6), (13.6, 2.4), 1.6, .7, ['#4a5a2a', '#7a8a3e', '#aeb860', '#e0e098']).dots([(8, 10), (10, 8), (12, 6), (13, 4), (6, 6), (8, 4), (10, 2)], '#fffbe8').bar((4.2, 9), (7, 11.8), .7, .7, ['#7a1a1a', '#c03a30']).save('maw_blade', '#161c08')
i = Icon(); i.orb(7.4, 8, 5.8, 6, ['#6a7ab0', '#a8b8e0', '#dfe8ff', '#ffffff']); i.c[np.hypot(i.x - 11, i.y - 6.4) < 4.5] = 0; i.dots([(4, 9), (6, 12), (3, 6)], '#8a98c8').dots([(11, 5), (13, 9)], '#fffbd0').save('moon_shard', '#20284a')
Icon().orb(8, 8.4, 5.6, 6, ['#7a1c10', '#b83220', '#e05a34', '#ff9a5a']).orb(5.6, 6.8, 1.5, 1.3, ['#fffbe8']).orb(10.4, 6.8, 1.5, 1.3, ['#fffbe8']).dots([(5, 6), (10, 6)], '#0a0a0a').bar((5, 11.4), (11, 11.4), 1.0, 1.0, ['#fffbe8']).dots([(6, 11), (8, 11), (10, 11)], '#3a0a06').bar((4, 4.2), (7, 5), .6, .6, ['#1a0a06']).bar((12, 4.2), (9, 5), .6, .6, ['#1a0a06']).dots([(2, 3), (13, 3)], '#f8d468').save('carranca_mask', '#2a0804')
Icon().bar((3, 3), (8, 6), 1.6, 2.4, ['#1a2270', '#2c3cb0', '#5a70e8']).bar((13, 3), (8, 6), 1.6, 2.4, ['#1a2270', '#2c3cb0', '#5a70e8']).bar((6, 7), (4.4, 13.6), 2.2, .9, ['#5a4ab8', '#8a7ae8', '#c8bcff'], bend=.8).bar((10, 7), (11.6, 13.6), 2.2, .9, ['#5a4ab8', '#8a7ae8', '#c8bcff'], bend=-.8).dots([(4, 3), (12, 4), (7, 6), (9, 5)], '#e8f4ff').save('veil_cape', '#0a0c30')
Icon().put((abs(np.mgrid[0:16, 0:16][1] - 7.5) < 6) & (abs(np.mgrid[0:16, 0:16][0] - 7.5) < 5.5), .2 + .5 * np.random.RandomState(4).rand(16, 16), ['#140c34', '#22145a', '#321c78']).dots([(4, 5), (6, 7), (9, 6), (11, 9), (8, 10), (5, 11)], '#ffffff').dots([(5, 6), (7, 6), (10, 7), (10, 10), (7, 11)], '#6a8ae0').save('star_chart', '#d8b060')
Icon().orb(8, 7.4, 5.4, 5.2, ['#b06a14', '#e8a83a', '#ffd878', '#fff8d8']).bar((8, 12.4), (8, 14.4), .9, .6, ['#8a3a2a', '#d06a50']).dots([(5, 9), (9, 5), (11, 8), (7, 11)], '#8a4a10').dots([(2, 2), (13, 2), (1, 7), (14, 8), (3, 12), (12, 12)], '#f6efda').dot(6, 5, '#ffffff').save('puffer_bladder', '#3a1c06')
Icon().orb(7.4, 9.2, 4.8, 4, ['#7a1c24', '#b23a40', '#d86a60']).bar((11, 6), (13, 2.4), .7, .7, bone).orb(5.6, 8.4, 1.4, 1.2, ['#a8b8e0', '#ffffff']).dots([(9, 9), (8, 11), (10, 10)], '#ffd860').bar((11, 12), (13.6, 10), .6, .5, ['#6a7480', '#b8c4d0']).save('giant_bait', '#2a0a0e')
Icon().orb(6.4, 9.6, 4.4, 3.8, ['#8a7a5a', '#c0b08a', '#e8dcb8', '#fffaea']).orb(11.2, 6.2, 2.8, 2.6, ['#8a7a5a', '#c0b08a', '#e8dcb8', '#fffaea']).dots([(5, 10), (8, 8), (11, 7), (7, 11)], '#6a5a3a').save('ambergris', '#3a3020')
Icon().bar((3, 13), (12.6, 4.4), 2.4, .8, ['#4a0f22', '#7a1c36', '#b03250', '#e0647a'], bend=-2.2).dots([(4, 11), (5, 9), (7, 8), (9, 7), (11, 5)], '#f0c8b0').orb(3.2, 13, 1.8, 1.6, ['#e8b0a0', '#ffe0d0']).save('kraken_arm', '#1e0610')
Icon().orb(8, 8, 4.8, 5.4, ['#6a7a9a', '#a0b0cc', '#d4e0f0', '#ffffff'], turn=.5).orb(8.6, 8.4, 3, 3.4, ['#c8d8f0', '#ffffff'], hole=.72, turn=.5).dot(6, 5, '#ffffff').save('moon_scale', '#28304a')
Icon().orb(7.6, 9, 5.4, 3.8, ['#a8a07a', '#d8d0aa', '#f4eed0', '#ffffff']).orb(9.4, 6.6, 3.6, 2.8, ['#a8a07a', '#d8d0aa', '#f4eed0', '#ffffff']).bar((3, 12), (11, 12.4), .8, .8, ['#3a4a5a', '#5a6e80']).save('blubber', '#3a3620')
