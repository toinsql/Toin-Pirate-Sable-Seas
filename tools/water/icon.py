"""O desenho do tambor da maré, 16x16. python3 tools/water/icon.py"""
import sys
sys.path.insert(0, 'tools/giants')
import importlib.util, types, re
src = open('tools/giants/icons.py').read()
# Só as ferramentas de desenho, sem refazer os outros ícones.
start = src.index('# ------------------------------------------------------------ painted'); end = src.index('\n\n\n', src.index('def save'))if '\n\n\n' in src[src.index('def save'):] else src.index("\nIcon()")
ns = {}
exec(src[:src.index("draw('giant_meat'")] + src[start:src.index('Image.fromarray(self.c')] + "Image.fromarray(self.c.astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png')\n", ns)
Icon = ns['Icon']
wood, skin, gold = ['#4a2a18', '#7a4a28', '#a8703c', '#cf9a5c'], ['#1c5c78', '#2f93ad', '#6fd0d8', '#c8f6f0'], ['#8a5a1c', '#d8a03c', '#ffe08a']
i = Icon()
i.bar((8, 9.4), (8, 10.6), 5.4, 4.6, wood)
i.orb(8, 5.2, 6, 2.7, skin)
i.dots([(3, 8), (6, 9), (9, 9), (12, 8)], '#ffe08a').dots([(4, 10), (7, 11), (10, 11)], '#d8a03c')
i.dots([(6, 5), (7, 4), (8, 5), (9, 4), (10, 5)], '#f4fffc')
i.save('tide_drum', '#1c120c')
