"""Models, block states, recipes, loot tables and weights of the bow blocks and of the deck fittings.

Run from the root of the repository: python3 tools/manobras/assets/fittings.py
Every model faces north. Textures are named, never copied: they come from the game itself.
"""
import json, os, sys

ROOT = 'src/main/resources/'
ASSETS, DATA = ROOT + 'assets/sableseas/', ROOT + 'data/sableseas/'
MC = 'minecraft:block/'
TEX = dict(w='stripped_spruce_log', p='spruce_planks', d='dark_oak_planks', o='stripped_dark_oak_log', b='polished_deepslate',
           i='iron_block', g='gold_block', c='cut_copper', h='hay_block_side', k='black_concrete', r='red_terracotta', t='white_terracotta',
           y='yellow_terracotta', n='brown_terracotta', m='dark_prismarine', s='prismarine_bricks', a='stripped_birch_log', u='orange_terracotta',
           e='green_terracotta', f='bone_block_side', j='raw_gold_block', q='quartz_block_bottom', x='black_terracotta', l='stripped_acacia_log')


def box(x0, y0, z0, x1, y1, z1, tex, along=None, rot=None, faces=None, glow=0, end=None):
    """along: axis of the grain. rot: (axis, angle, origin). end: texture of the two faces across the grain."""
    e = dict(**{'from': [x0, y0, z0], 'to': [x1, y1, z1]}, faces={})
    if rot:
        e['rotation'] = dict(axis=rot[0], angle=rot[1], origin=list(rot[2]))
    if glow:
        e['neoforge_data'] = dict(block_light=glow, sky_light=glow)
        e['shade'] = False
    size = (x1 - x0, y1 - y0, z1 - z0)
    planes = dict(north=(0, 1), south=(0, 1), west=(2, 1), east=(2, 1), up=(0, 2), down=(0, 2))
    for name, (u, v) in planes.items():
        if faces and name not in faces:
            continue
        t = tex
        if end and along is not None and 'xyz'[3 - u - v] == along:
            t = end
        # The grain of the game's logs runs along v. Turn the face where the beam runs along u.
        turn = along is not None and 'xyz'[u] == along
        w, h = (size[v], size[u]) if turn else (size[u], size[v])
        w, h = min(16, max(.5, w)), min(16, max(.5, h))
        ou, ov = min(16 - w, max(0, (x0, y0, z0)[v if turn else u] % 16)), min(16 - h, max(0, 16 - ((x0, y0, z0)[u if turn else v] % 16) - h))
        face = dict(texture='#' + t, uv=[round(ou, 3), round(ov, 3), round(ou + w, 3), round(ov + h, 3)])
        if turn:
            face['rotation'] = 90
        e['faces'][name] = face
    return e


def model(parts, particle='p', display=None):
    used = {particle}
    for e in parts:
        used |= {f['texture'][1:] for f in e['faces'].values()}
    out = dict(parent='minecraft:block/block', textures={'particle': '#' + particle}, elements=parts)
    for k in sorted(used):
        out['textures'][k] = MC + TEX[k]
    if display:
        out['display'] = display
    return out


def gui(scale, y=0, turn=225, x=0):
    return dict(gui=dict(rotation=[30, turn, 0], translation=[x, y, 0], scale=[scale] * 3), fixed=dict(rotation=[0, 180, 0], scale=[scale] * 3))


M = {}

# ---- Bow ----
spar = [box(5, 5, 0, 11, 11, 16, 'w', 'z'), box(4.5, 4.5, 2, 11.5, 11.5, 4, 'b'), box(4.5, 4.5, 12, 11.5, 11.5, 14, 'b'),
        box(5.5, 11, 0, 6.2, 11.6, 16, 'h', 'z'), box(9.8, 11, 0, 10.5, 11.6, 16, 'h', 'z')]
M['bowsprit'] = model(spar, 'w', gui(.62))
M['bowsprit_tip'] = model([box(5, 5, 7, 11, 11, 16, 'w', 'z'), box(5.7, 5.7, 1, 10.3, 10.3, 7, 'w', 'z'), box(4.5, 4.5, 6, 11.5, 11.5, 8, 'g'),
                           box(4.5, 4.5, 12, 11.5, 11.5, 14, 'b'), box(5.2, 5.2, 0, 10.8, 10.8, 1.6, 'g'), box(7.2, 10.3, 2.4, 8.8, 12.6, 4, 'b'),
                           box(5.5, 11, 8, 6.2, 11.6, 16, 'h', 'z'), box(9.8, 11, 8, 10.5, 11.6, 16, 'h', 'z')], 'w')
beak = [box(0, 13, 0, 16, 16, 2, 'd', 'x'), box(0, 13, 14, 16, 16, 16, 'd', 'x'), box(0, 13, 2, 2, 16, 14, 'd', 'z'), box(14, 13, 2, 16, 16, 14, 'd', 'z')]
beak += [box(x, 14, 2, x + 1.4, 15.4, 14, 'p', 'z') for x in (3.8, 7.3, 10.8)]
beak += [box(2, 13.6, z, 14, 14.8, z + 1.3, 'p', 'x') for z in (3.8, 6.4, 9, 11.6)]
for x in (1, 13):
    beak += [box(x, 6, 12, x + 2, 13, 16, 'd', 'y'), box(x, 9, 8, x + 2, 13, 12, 'd', 'y'), box(x, 11.3, 3.5, x + 2, 13, 8, 'd', 'z')]
M['beakhead'] = model(beak, 'd', gui(.62))
M['cutwater'] = model([box(3, 0, 9, 13, 16, 16, 'd', 'y'), box(5, 0, 5, 11, 16, 9, 'd', 'y'), box(6.4, 0, 1.6, 9.6, 16, 5, 'o', 'y'),
                       box(7, 0, .6, 9, 16, 1.8, 'i'), box(2.6, 2, 8.6, 13.4, 3.6, 13, 'b'), box(2.6, 12, 8.6, 13.4, 13.6, 13, 'b'),
                       box(6, 2, 1.4, 10, 3.6, 5, 'b'), box(6, 12, 1.4, 10, 13.6, 5, 'b')], 'd', gui(.62))

LEAN = ('x', -22.5, (8, 4, 12))


def scroll():
    """The knee of the head, carved, that every figure stands on."""
    return [box(6, 0, 10, 10, 6, 16, 'd', 'y'), box(5.4, 5, 11, 10.6, 16, 16, 'd', 'y'), box(6.6, 0, 7.4, 9.4, 2.6, 10, 'j'),
            box(4.8, 13.6, 13, 11.2, 15.4, 16.2, 'g')]


carranca = scroll() + [
    box(3, 4, 2.5, 13, 14.5, 11, 'l', 'y', LEAN), box(3.6, 3.4, -1.6, 12.4, 5.2, 4, 'l', 'z', LEAN), box(3.4, 8, -2.2, 12.6, 10.4, 4, 'l', 'z', LEAN),
    box(4.2, 5, -1, 11.8, 8.2, 3, 'k', None, LEAN), box(4, 7, -1.9, 12, 8.1, -1.1, 'q', None, LEAN), box(4.2, 5.1, -1.4, 11.8, 6, -.6, 'q', None, LEAN),
    box(4.6, 5.3, -2.3, 11.4, 5.9, .2, 'r', None, LEAN), box(6.6, 10, -3, 9.4, 11.4, 2.6, 'r', None, LEAN),
    box(3.4, 10.6, 1.7, 6.8, 13, 2.8, 'q', None, LEAN), box(9.2, 10.6, 1.7, 12.6, 13, 2.8, 'q', None, LEAN),
    box(4.7, 11.2, 1.3, 6.1, 12.5, 2, 'k', None, LEAN), box(9.9, 11.2, 1.3, 11.3, 12.5, 2, 'k', None, LEAN),
    box(3, 13, 1.2, 7.2, 14, 3, 'x', None, LEAN), box(8.8, 13, 1.2, 13, 14, 3, 'x', None, LEAN),
    box(2, 5, 8, 14, 16.4, 11.6, 'x', 'y', LEAN), box(1.4, 13, 5.6, 3.6, 17, 8, 'l', 'y', LEAN), box(12.4, 13, 5.6, 14.6, 17, 8, 'l', 'y', LEAN)]
sereia = scroll() + [
    box(5.4, 5.4, 6, 10.6, 11.4, 9.6, 'a', 'y', LEAN), box(4.8, 11.2, 6, 11.2, 13, 9.4, 'a', 'x', LEAN), box(6, 13, 5.6, 10, 17, 9.6, 'a', 'y', LEAN),
    box(5.4, 14, 7.4, 10.6, 17.6, 10.6, 'u', 'y', LEAN), box(5.2, 7, 9.2, 10.8, 15, 11, 'u', 'y', LEAN), box(5.8, 16.6, 5.2, 10.2, 17.8, 9, 'u', None, LEAN),
    box(5.2, 9.2, 5.3, 7.8, 11, 6.4, 'g', None, LEAN), box(8.2, 9.2, 5.3, 10.8, 11, 6.4, 'g', None, LEAN),
    box(3, 8, 7, 4.8, 12.6, 9, 'a', 'y', LEAN), box(11.2, 8, 7, 13, 12.6, 9, 'a', 'y', LEAN), box(3, 7.4, 3.4, 4.8, 9, 7.4, 'a', 'z', LEAN), box(11.2, 7.4, 3.4, 13, 9, 7.4, 'a', 'z', LEAN),
    box(6.3, 7, 1.8, 9.7, 10.4, 5, 'q', None, LEAN), box(5, 1.6, 6.4, 11, 5.8, 10.6, 's', None, LEAN), box(5.6, -1.6, 5.4, 10.4, 2, 9.4, 's', None, LEAN),
    box(3.4, -3, 3, 7.6, -1.4, 7, 'm', None, LEAN), box(8.4, -3, 3, 12.6, -1.4, 7, 'm', None, LEAN), box(5, 5, 5.8, 11, 6.2, 10, 'g', None, LEAN)]
leao = scroll() + [
    box(3, 6, 5, 13, 16.6, 10.6, 'j', 'y', LEAN), box(4.4, 7.6, 1.8, 11.6, 14.8, 7, 'g', None, LEAN), box(5.8, 8, -.8, 10.2, 11.2, 3, 'g', None, LEAN),
    box(6.8, 10.6, -1.3, 9.2, 11.8, .2, 'x', None, LEAN), box(6.2, 7, -.4, 9.8, 8.2, 2.6, 'r', None, LEAN), box(6.2, 7.9, -.7, 6.9, 9, 0, 'q', None, LEAN), box(9.1, 7.9, -.7, 9.8, 9, 0, 'q', None, LEAN),
    box(5, 12, 1.3, 7, 13.2, 2.1, 'k', None, LEAN), box(9, 12, 1.3, 11, 13.2, 2.1, 'k', None, LEAN), box(3.4, 15, 4, 5.8, 17.6, 6, 'g', None, LEAN), box(10.2, 15, 4, 12.6, 17.6, 6, 'g', None, LEAN),
    box(5.6, 16.4, 4, 10.4, 18, 9, 'c', None, LEAN), box(6.4, 17.8, 5, 7.2, 19, 6, 'g', None, LEAN), box(8.8, 17.8, 5, 9.6, 19, 6, 'g', None, LEAN),
    box(4, 1.6, 3.6, 6.6, 7, 8, 'j', 'y', LEAN), box(9.4, 1.6, 3.6, 12, 7, 8, 'j', 'y', LEAN), box(3.8, .6, 1.8, 6.8, 2.6, 5, 'g', None, LEAN), box(9.2, .6, 1.8, 12.2, 2.6, 5, 'g', None, LEAN)]
serpente = scroll() + [
    box(5, 2, 7, 11, 9, 12, 'e', 'y', LEAN), box(5.4, 8, 4.6, 10.6, 14, 9.6, 'e', 'y', LEAN), box(4.8, 12.6, -.6, 11.2, 16.4, 7.4, 'e', 'z', LEAN),
    box(5.6, 12, -3.4, 10.4, 14.6, 1, 'e', 'z', LEAN), box(5.8, 10, -2.6, 10.2, 11.2, 4.4, 'e', 'z', LEAN), box(6.2, 11, -2.4, 9.8, 12.2, 3, 'r', None, LEAN),
    box(5.8, 11.1, -3.1, 6.5, 12.3, -2.4, 'f', None, LEAN), box(9.5, 11.1, -3.1, 10.2, 12.3, -2.4, 'f', None, LEAN), box(4.5, 14.2, .4, 5.4, 15.4, 2.2, 'y', None, LEAN), box(10.6, 14.2, .4, 11.5, 15.4, 2.2, 'y', None, LEAN),
    box(5, 15.8, 5.4, 6.2, 17.2, 12, 'f', 'z', LEAN), box(9.8, 15.8, 5.4, 11, 17.2, 12, 'f', 'z', LEAN), box(7.4, 16.2, 1, 8.6, 18, 7, 'm', None, LEAN), box(7.4, 9, 9.4, 8.6, 15, 11.6, 'm', None, LEAN),
    box(5.8, 2.4, 6.4, 10.2, 11, 7.2, 'y', None, LEAN), box(4, 13, 6.4, 4.9, 16.8, 9.4, 'm', None, LEAN), box(11.1, 13, 6.4, 12, 16.8, 9.4, 'm', None, LEAN)]
for i, f in enumerate((carranca, sereia, leao, serpente)):
    M['figurehead' + ('' if i == 0 else f'_{i}')] = model(f, 'd', gui(.6, -.5, 45))
M['ram'] = model([box(3, 3, 8, 13, 13, 16, 'd', 'z'), box(2.6, 2.6, 9.4, 13.4, 13.4, 11, 'b'), box(2.6, 2.6, 13.4, 13.4, 13.4, 15, 'b'),
                  box(4, 4, 4.6, 12, 12, 8.4, 'i'), box(5, 5, 1.6, 11, 11, 4.6, 'i'), box(6.4, 6.4, -1.4, 9.6, 9.6, 1.6, 'i'),
                  box(3.4, 7, 2.6, 12.6, 9, 8, 'c'), box(7, 3.4, 2.6, 9, 12.6, 8, 'c')], 'd', gui(.62))

# ---- Deck ----
pump = [box(5, 0, 5, 11, 12, 11, 'o', 'y'), box(4.5, 1, 4.5, 11.5, 2.4, 11.5, 'b'), box(4.5, 6, 4.5, 11.5, 7.2, 11.5, 'b'), box(4.4, 11.4, 4.4, 11.6, 12.6, 11.6, 'c'),
        box(6.4, 8, .6, 9.6, 10.6, 5, 'c'), box(6, 7.4, 0, 10, 11, 1.2, 'c'), box(6.6, 12.4, 8.6, 9.4, 15.4, 9.6, 'b'), box(6.4, 12.4, 7.4, 6.9, 16, 9.4, 'i'), box(9.1, 12.4, 7.4, 9.6, 16, 9.4, 'i')]
M['bilge_pump'] = model(pump, 'o', gui(.66, -.6, 45))
M['bilge_pump_item'] = model(pump + [box(7.3, 14.4, 5, 8.7, 15.8, 20, 'd', 'z', ('x', 22.5, (8, 15, 8))), box(4.6, 14.4, 19, 11.4, 15.8, 20.4, 'w', 'x', ('x', 22.5, (8, 15, 8)))], 'o', gui(.56, -1, 135))
sc = [box(0, 5, 0, 16, 16, 16, 'p', 'x'), box(0, 0, 0, 3, 5, 16, 'p', 'x'), box(13, 0, 0, 16, 5, 16, 'p', 'x'), box(3, 0, 1.6, 13, 5, 14.4, 'k'),
      box(3, 0, 0, 13, .8, 1.6, 'b'), box(3, 0, 14.4, 13, .8, 16, 'b'), box(3.2, 1, .2, 12.8, 4.9, 1, 'i', None, ('x', -22.5, (8, 4.9, .6))),
      box(2.4, 4.8, -.3, 13.6, 5.6, .3, 'c'), box(2.4, 0, -.3, 3.1, 5, .3, 'c'), box(12.9, 0, -.3, 13.6, 5, .3, 'c'),
      box(4.6, .8, 14.8, 5.4, 5, 15.6, 'b'), box(7.6, .8, 14.8, 8.4, 5, 15.6, 'b'), box(10.6, .8, 14.8, 11.4, 5, 15.6, 'b')]
M['scupper'] = model(sc, 'p', gui(.62, 0, 45))
M['fender'] = model([box(4, 2, 10, 12, 13, 16, 'h', 'y'), box(5, 1, 11, 11, 14, 15.6, 'h', 'y'), box(3.4, 4, 9.4, 12.6, 5.2, 16, 'n'), box(3.4, 7, 9.4, 12.6, 8.2, 16, 'n'), box(3.4, 10, 9.4, 12.6, 11.2, 16, 'n'),
                     box(7.4, 14, 14, 8.6, 18.5, 15.2, 'h', 'y'), box(5.6, 17.6, 13.6, 10.4, 18.8, 16, 'n')], 'h', gui(.8, -1, 45))
frame = [box(2, 0, 7, 4, 13.4, 9, 'd', 'y'), box(12, 0, 7, 14, 13.4, 9, 'd', 'y'), box(1, 13.2, 6.4, 15, 15.6, 9.6, 'd', 'x'), box(1.2, 0, 5.4, 4.6, 1.6, 10.6, 'd', 'z'), box(11.4, 0, 5.4, 14.8, 1.6, 10.6, 'd', 'z'),
         box(.6, 12.8, 6, 1.8, 16, 10, 'g'), box(14.2, 12.8, 6, 15.4, 16, 10, 'g'), box(7, 13, 7, 9, 13.6, 9, 'b')]
M['ship_bell'] = model(frame, 'd')
M['ship_bell_item'] = model(frame + [box(5.8, 8, 5.8, 10.2, 12, 10.2, 'g'), box(4.8, 6, 4.8, 11.2, 8, 11.2, 'g'), box(7, 12, 7, 9, 13.2, 9, 'c'), box(7.4, 3.6, 7.4, 8.6, 6, 8.6, 'h')], 'd', gui(.62))
nest = [box(0, 0, 0, 16, 2, 16, 'd', 'x')]
for a in range(4):
    lo, hi = a * 4 + .3, a * 4 + 3.7
    nest += [box(lo, 2, 0, hi, 9, 1.4, 'p', 'y'), box(lo, 2, 14.6, hi, 9, 16, 'p', 'y')]
    if 0 < a < 3:
        nest += [box(0, 2, lo, 1.4, 9, hi, 'p', 'y'), box(14.6, 2, lo, 16, 9, hi, 'p', 'y')]
    else:
        z0, z1 = (1.4, 3.7) if a == 0 else (12.3, 14.6)
        nest += [box(0, 2, z0, 1.4, 9, z1, 'p', 'y'), box(14.6, 2, z0, 16, 9, z1, 'p', 'y')]
nest += [box(-.4, 4, -.4, 16.4, 5.2, .2, 'b'), box(-.4, 4, 15.8, 16.4, 5.2, 16.4, 'b'), box(-.4, 4, .2, .2, 5.2, 15.8, 'b'), box(15.8, 4, .2, 16.4, 5.2, 15.8, 'b'),
         box(-.4, 9, -.4, 16.4, 10, 1.8, 'd', 'x'), box(-.4, 9, 14.2, 16.4, 10, 16.4, 'd', 'x'), box(-.4, 9, 1.8, 1.8, 10, 14.2, 'd', 'z'), box(14.2, 9, 1.8, 16.4, 10, 14.2, 'd', 'z')]
M['crows_nest'] = model(nest, 'd', gui(.58))
M['binnacle'] = model([box(4, 0, 4, 12, 1.6, 12, 'd', 'x'), box(5, 1.6, 5, 11, 9.4, 11, 'o', 'y'), box(4.6, 7.6, 4.6, 11.4, 8.8, 11.4, 'g'), box(4, 9.4, 4, 12, 12.4, 5, 'g'), box(4, 9.4, 11, 12, 12.4, 12, 'g'),
                       box(4, 9.4, 5, 5, 12.4, 11, 'g'), box(11, 9.4, 5, 12, 12.4, 11, 'g'), box(5, 9.4, 5, 11, 12.6, 11, 'k'), box(4, 12.2, 4, 12, 13, 4.8, 'c'), box(4, 12.2, 11.2, 12, 13, 12, 'c'),
                       box(4, 12.2, 4.8, 4.8, 13, 11.2, 'c'), box(11.2, 12.2, 4.8, 12, 13, 11.2, 'c'), box(1.2, 9, 6.6, 4, 11.8, 9.4, 'r'), box(12, 9, 6.6, 14.8, 11.8, 9.4, 'e')], 'd', gui(.66, 0, 45))
M['bollard'] = model([box(3, 0, 3, 13, 2, 13, 'b'), box(5, 2, 5, 11, 9, 11, 'i'), box(4.2, 9, 4.2, 11.8, 11.4, 11.8, 'i'), box(5, 11.4, 5, 11, 12.2, 11, 'b'), box(2.4, 6.6, 7, 13.6, 8.4, 9, 'b'),
                      box(3.4, 2, 3.4, 4.6, 2.6, 4.6, 'i'), box(11.4, 2, 3.4, 12.6, 2.6, 4.6, 'i'), box(3.4, 2, 11.4, 4.6, 2.6, 12.6, 'i'), box(11.4, 2, 11.4, 12.6, 2.6, 12.6, 'i')], 'b', gui(.72))
dav = [box(1, 0, 8, 15, 1.6, 14, 'd', 'x')]
for x in (1.6, 12.4):
    dav += [box(x, 1, 10, x + 2, 16, 12, 'b'), box(x, 15, 5, x + 2, 17.4, 11, 'b', None, ('x', 22.5, (x + 1, 15.6, 11))), box(x, 17.2, -11, x + 2, 19.2, 6, 'b'), box(x - .3, 15.4, -10.6, x + 2.3, 18, -8.2, 'w'),
            box(x + .3, 5, 6, x + 1.7, 6.4, 12, 'b', None, ('x', -45, (x + 1, 5.6, 11)))]
dav += [box(3.6, 11, 10.4, 12.4, 12.4, 11.6, 'w', 'x')]
M['davit'] = model(dav, 'd', gui(.42, -1.5, 135))
GLASS = (('u', 'ochre_froglight_side', 'orange_terracotta'), ('r', 'red_wool', 'red_terracotta'), ('e', 'verdant_froglight_side', 'green_terracotta'), ('t', 'sea_lantern', 'white_terracotta'))
for i, (_, lit, dim) in enumerate(GLASS):
    for on in (False, True):
        cage = [box(4.4, 1, 4.4, 11.6, 2.4, 11.6, 'g'), box(5.4, 0, 5.4, 10.6, 1, 10.6, 'b'), box(5.4, 2.4, 5.4, 10.6, 9.6, 10.6, 'v', None, None, None, 15 if on else 0),
                box(4.4, 9.6, 4.4, 11.6, 10.8, 11.6, 'g'), box(5.4, 10.8, 5.4, 10.6, 12.2, 10.6, 'c'), box(6.8, 12.2, 6.8, 9.2, 13.4, 9.2, 'g'),
                box(7.4, 13.4, 9, 8.6, 14.6, 16, 'b')]
        cage += [box(a, 2.4, b, a + .9, 9.6, b + .9, 'g') for a in (4.6, 10.5) for b in (4.6, 10.5)] + [box(6.4, 3, 14.8, 9.6, 15.6, 16, 'd', 'y')]
        m = model([e for e in cage], 'b') if 'v' in TEX else None
        TEX['v'] = lit if on else dim
        m = model(cage, 'b', gui(.74, 0, 45))
        M['ship_lantern' + ('' if i == 0 else f'_{i}') + ('_on' if on else '')] = m

if __name__ == '__main__':
    def write(path, data):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write('\n')

    TURN = dict(north=0, east=90, south=180, west=270)
    WEIGHT = dict(bowsprit=.35, beakhead=.3, cutwater=.5, figurehead=.5, ram=1.5, bilge_pump=.5, fender=.15, ship_bell=.4, crows_nest=.3, binnacle=.3, bollard=.3, davit=.5, ship_lantern=.2)
    IDS = ['bowsprit', 'beakhead', 'cutwater', 'figurehead', 'ram', 'bilge_pump', 'scupper', 'fender', 'ship_bell', 'crows_nest', 'binnacle', 'bollard', 'davit', 'ship_lantern']
    for name, m in M.items():
        write(ASSETS + f'models/block/{name}.json', m)
    for name in IDS:
        item = name + '_item' if name + '_item' in M else 'bowsprit_tip' if name == 'bowsprit' else name
        write(ASSETS + f'models/item/{name}.json', dict(parent=f'sableseas:block/{item}', **({'display': M[name]['display']} if item == 'bowsprit_tip' else {})))
        variants = {}
        for face, y in TURN.items():
            def put(extra, m):
                variants[f'facing={face}' + extra] = dict(model=f'sableseas:block/{m}', y=y)
            if name == 'bowsprit':
                put(',on=false', 'bowsprit'), put(',on=true', 'bowsprit_tip')
            elif name == 'figurehead':
                for i in range(4):
                    put(f',style={i}', 'figurehead' + ('' if i == 0 else f'_{i}'))
            elif name == 'ship_lantern':
                for i in range(4):
                    for on in ('false', 'true'):
                        put(f',on={on},style={i}', 'ship_lantern' + ('' if i == 0 else f'_{i}') + ('_on' if on == 'true' else ''))
            else:
                put('', name)
        write(ASSETS + f'blockstates/{name}.json', dict(variants=variants))
    for name in IDS + ['hawsehole']:
        write(DATA + f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'sableseas:{name}'}],
                                                        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    for name, w in WEIGHT.items():
        write(DATA + f'physics_block_properties/{name}.json', {'selector': f'sableseas:{name}', 'properties': {'sable:mass': w, **({'sable:friction': .2} if name == 'fender' else {})}})

    L, P, I, S, G, C, N = ({'tag': 'minecraft:logs'}, {'tag': 'minecraft:planks'}, {'tag': 'c:ingots/iron'}, {'item': 'minecraft:string'}, {'tag': 'c:ingots/gold'}, {'tag': 'c:ingots/copper'}, {'tag': 'c:nuggets/iron'})
    STICK = {'item': 'minecraft:stick'}
    RECIPES = dict(
        bowsprit=(['LLI'], dict(L=L, I=I), 3), beakhead=(['SSS', 'P P'], dict(S=STICK, P=P), 2), cutwater=(['NP', 'NP', 'NP'], dict(N=N, P=P), 3),
        figurehead=([' G ', 'LLL', ' P '], dict(G=G, L=L, P=P), 1), ram=(['II ', 'ILL', 'II '], dict(I=I, L=L), 1), hawsehole=(['PCP', 'C C', 'PCP'], dict(P=P, C=C), 2),
        bilge_pump=([' SI', ' B ', ' O '], dict(S=STICK, I=I, B={'item': 'minecraft:bucket'}, O={'item': 'minecraft:barrel'}), 1), scupper=(['PPP', 'PIP'], dict(P=P, I=I), 2),
        fender=([' S ', 'SHS', ' S '], dict(S=S, H={'tag': 'minecraft:wool'}), 2), ship_bell=(['PPP', 'CGC', 'P P'], dict(P=P, C=C, G=G), 1), crows_nest=(['S S', 'SPS', 'PPP'], dict(S=STICK, P=P), 1),
        binnacle=(['COC', ' P ', ' P '], dict(C=C, O={'item': 'minecraft:compass'}, P=P), 1), bollard=(['ILI', ' L '], dict(I=I, L=L), 2), davit=(['LLI', 'L S', 'L  '], dict(L=L, I=I, S=S), 1),
        ship_lantern=([' C ', 'GTG', ' C '], dict(C=C, G={'tag': 'c:glass_panes'}, T={'item': 'minecraft:torch'}), 1))
    for name, (pattern, key, count) in RECIPES.items():
        write(DATA + f'recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern, 'key': key, 'result': {'id': f'sableseas:{name}', 'count': count}})

    tag = ROOT + 'data/minecraft/tags/block/mineable/axe.json'
    axe = json.load(open(tag))
    axe['values'] += [v for v in (f'sableseas:{n}' for n in IDS + ['hawsehole']) if v not in axe['values']]
    write(tag, axe)

    # The hawsehole is a cable guide that is cut through a whole plank.
    for suffix in ('', '_connected_first', '_connected_second', '_connected_both'):
        m = json.load(open(ASSETS + f'models/block/cable_guide{suffix}.json'))
        for k, v in m['textures'].items():
            m['textures'][k] = 'sableseas:block/hawsehole' if 'abertura' in v else MC + 'spruce_planks' if 'lateral' in v else v
        write(ASSETS + f'models/block/hawsehole{suffix}.json', m)
    states = json.load(open(ASSETS + 'blockstates/cable_guide.json'))
    write(ASSETS + 'blockstates/hawsehole.json', json.loads(json.dumps(states).replace('cable_guide', 'hawsehole')))
    write(ASSETS + 'models/item/hawsehole.json', dict(parent='sableseas:block/hawsehole', display=dict(gui=dict(rotation=[30, 225, 0], scale=[.625] * 3))))
