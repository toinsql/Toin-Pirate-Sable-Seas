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
