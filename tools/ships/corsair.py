"""Constrói o corsário, o primeiro navio com tripulação.

    python3 tools/ships/corsair.py                  grava data/sableseas/structure/ships/corsair.nbt
    python3 tools/ships/corsair.py --preview x.png  desenha também um rascunho

Coordenadas do estaleiro: x para boreste, z para a popa (a proa olha para o norte) e y=0 é onde se pisa no convés.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbt  # noqa: E402

DATA_VERSION = 3955
blocks, data = {}, {}
MC, RIG, CBC, CREATE = 'minecraft:', 'sableseas:', 'createbigcannons:', 'create:'


def put(x, y, z, name, tag=None, **props):
    if ':' not in name:
        name = MC + name
    blocks[x, y, z] = (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))
    data.pop((x, y, z), None)
    if tag is not None:
        data[x, y, z] = tag


def clear(x, y, z):
    blocks.pop((x, y, z), None)
    data.pop((x, y, z), None)


def as_long(x, y, z):
    return nbt.Long(((x & 0x3FFFFFF) << 38) | ((z & 0x3FFFFFF) << 12) | (y & 0xFFF))


# ---------------------------------------------------------------- casco
BOW, STERN, POST = -17, 14, 11
BREADTH = {-17: 0, -16: 1, -15: 2, -14: 3, -13: 3, -12: 4, -11: 4}


def breadth(z):
    return BREADTH.get(z, 5 if z < 10 else 4)


def half(y, z):
    """Meia boca em cada fiada, da borda até o fundo. Negativo fica fora do casco."""
    if z > POST:
        return -1
    tuck = {-1: 0, -2: 0, -3: 0, -4: 1, -5: 2, -6: 3}[y]
    run = max(0, z - {-4: 9, -5: 7, -6: 5}.get(y, 99))
    rake = {-4: 1, -5: 2, -6: 3}.get(y, 0)
    if z < BOW + rake:
        return -1
    return breadth(z) - tuck - run


hull = {(x, y, z) for y in range(-6, -1) for z in range(BOW, POST + 1) for x in range(-half(y, z), half(y, z) + 1)}
deck = {(x, z) for z in range(BOW, STERN + 1) for x in range(-breadth(z), breadth(z) + 1)}
SIDES = ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0))
hold = {c for c in hull if all((c[0] + a, c[1] + b, c[2] + d) in hull for a, b, d in SIDES)}
for x, y, z in hull - hold:
    if y == -2:
        put(x, y, z, 'stripped_spruce_log', axis='z')
    elif y == -3:
        put(x, y, z, 'dark_oak_planks')
    else:
        put(x, y, z, 'spruce_planks')
for z in range(BOW + 4, POST + 1):
    put(0, -7, z, 'dark_oak_log', axis='z')
for y in range(-6, 0):
    put(0, y, BOW + (0 if y > -4 else y * -1 - 3), 'dark_oak_log', axis='y')
for x, z in deck:
    put(x, -1, z, 'spruce_planks')
# A alheta fecha por cima do leme.
for z in range(POST + 1, STERN):
    for x in range(-3, 4):
        put(x, -2, z, 'dark_oak_planks')


def edge(x, z, cells=None):
    cells = cells or deck
    return any((x + a, z + b) not in cells for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))


# ---------------------------------------------------------------- borda falsa, canhões e escotilha
CABIN = 5
GUNS = (-5, -1, 3)
for x, z in deck:
    if z < CABIN and edge(x, z):
        put(x, 0, z, 'dark_oak_planks')
        put(x, 1, z, 'dark_oak_fence')
for z in GUNS:
    for s in (-1, 1):
        face = 'east' if s > 0 else 'west'
        back = 'west' if s > 0 else 'east'
        side = {'Facing': face, 'Welds': []}
        put(s * 3, 0, z, CBC + 'cannon_carriage', facing=face, saddled=False)
        put(s * 2, 1, z, CBC + 'cast_iron_cannon_end', {**side, 'Facing': back, 'Connections': [face]}, facing=back)
        put(s * 3, 1, z, CBC + 'cast_iron_cannon_chamber', {**side, 'Connections': [back, face]}, facing=face)
        put(s * 4, 1, z, CBC + 'cast_iron_cannon_barrel', {**side, 'Connections': [back, face]}, facing=face)
        put(s * 5, 1, z, CBC + 'cast_iron_cannon_barrel', {**side, 'Connections': [back]}, facing=face)
        for d in (-1, 1):
            put(s * 5, 1, z + d, 'stripped_dark_oak_log', axis='y')
# Escada para o porão, encostada no pé de carneiro.
for y in range(-5, -1):
    put(0, y, -2, 'stripped_spruce_log', axis='y')
for y in range(-5, 0):
    put(0, y, -3, 'ladder', facing='north', waterlogged=False)
# Escotilha: quem desce abre e fecha.
put(0, 0, -3, 'spruce_trapdoor', facing='north', half='bottom', open=False, powered=False, waterlogged=False)
for z in (-11, 4):
    for y in range(-5, -1):
        put(0, y, z, 'stripped_spruce_log', axis='y')

# ---------------------------------------------------------------- câmara do capitão e tombadilho
aft = {(x, z) for x, z in deck if z >= CABIN}
for x, z in aft:
    rim = edge(x, z, aft)
    put(x, 3, z, 'spruce_planks' if not rim else 'dark_oak_planks')
    if not rim:
        continue
    corner = (abs(x) == breadth(z) and z in (CABIN, 9, STERN)) or (abs(x) == 4 and z in (10, STERN))
    for y in range(3):
        put(x, y, z, 'stripped_dark_oak_log' if corner else 'dark_oak_planks', **({'axis': 'y'} if corner else {}))
    if not corner and (z in (7, 12) or z == STERN and abs(x) in (0, 1, 3)):
        put(x, 1, z, 'glass_pane')
    if not (z == CABIN and abs(x) == 4):
        put(x, 4, z, 'dark_oak_fence')
for y, h in ((0, 'lower'), (1, 'upper')):
    put(0, y, CABIN, 'dark_oak_door', facing='north', half=h, hinge='left', open=False, powered=False)
for x in (-1, 1):
    put(x, 1, CABIN, 'glass_pane')
# Duas escadas sobem do convés ao tombadilho, uma por bordo.
for s in (-1, 1):
    face = 'east' if s > 0 else 'west'
    for i in range(4):
        for y in range(i):
            put(s * (i + 1), y, 4, 'dark_oak_planks')
        put(s * (i + 1), i, 4, 'spruce_stairs', facing=face, half='bottom', shape='straight', waterlogged=False)
    clear(s * 4, 4, CABIN)
put(-3, 0, 12, 'red_bed', facing='south', part='foot', occupied=False)
put(-3, 0, 13, 'red_bed', facing='south', part='head', occupied=False)
put(3, 0, 13, 'chest', {'id': MC + 'chest', 'LootTable': RIG + 'chests/corsair_captain'},
    facing='north', type='single', waterlogged=False)
put(3, 0, 11, 'cartography_table')
put(3, 0, 10, 'bookshelf')
put(-3, 0, 7, 'barrel', {'id': MC + 'barrel', 'LootTable': RIG + 'chests/corsair_hold'}, facing='up', open=False)
put(0, 2, 8, 'lantern', hanging=True, waterlogged=False)

# ---------------------------------------------------------------- governo: timão, eixo, rolamento e leme
STEER = 12
put(0, 4, STEER, RIG + 'deck_wheel', facing='south', on_floor=True)
put(0, 3, STEER, CREATE + 'andesite_encased_shaft', axis='y')
for y in range(3):
    put(0, y, STEER, CREATE + 'shaft', axis='y', waterlogged=False)
put(0, -1, STEER, CREATE + 'andesite_encased_shaft', axis='y')
put(0, -2, STEER, CREATE + 'mechanical_bearing', {'ScrollValue': 1}, facing='down')
for y in range(-6, -2):
    put(0, y, STEER, RIG + 'rudder', {}, facing='north')
GLUE = [[[0, -6, STEER], [0, -3, STEER]]]

# ---------------------------------------------------------------- mastros e aparelho
PROFILE = nbt.Bytes([16] * 17)


def rig(x, y, z, kind, **tag):
    put(x, y, z, RIG + kind, tag, facing='north')
    return x, y, z


def line(x, y, z, kind, end, arm=1, sheet=False, guides=()):
    rig(x, y, z, kind, RouteFacing=2, Line=as_long(end[0] - x, end[1] - y, end[2] - z),
        Fairleads=nbt.Longs([as_long(g[0] - x, g[1] - y, g[2] - z) for g in guides]),
        Paid=0., Tension=nbt.Float(0), Strain=0, Arm=arm, Clew=nbt.Byte(sheet), Haul=2)


def sail(x, y, z, width, height, age):
    rig(x, y, z, 'yard', Hung=nbt.Byte(1), ReverseMount=nbt.Byte(0), HungAt=nbt.Long(age), Measured=nbt.Byte(1),
        Cut=0, Profile=PROFILE, Width=width, Height=height, Color=0x26262E, Fabric=1, Damage=0, Tear=0x8080,
        Angle=0, TrimTarget=0, Opening=60, Target=60, Pressure=nbt.Float(0))


def mast(z, high, yards, pins):
    bands = [y for y, _, _ in yards]
    for y in range(high + 1):
        rig(0, y, z, 'mast_base' if y == 0 else 'mast_band' if y in bands else 'mast', **({} if y in bands else {}))
        if y not in bands:
            data.pop((0, y, z), None)
    for i, (y, w, h) in enumerate(yards):
        for x in range(-(w // 2), w // 2 + 1):
            rig(x, y, z - 1, 'yard')
        sail(0, y, z - 1, w, h, 1 + i)
        s = 1 if i == 0 else -1
        block = rig(s, y, z, 'pulley')
        line(s * 2, 0, z + 1, 'sail_winch', (0, y, z - 1), guides=[block])
        for side in (-1, 1):
            brace, sheet = pins[i]
            line(side * brace[0], brace[1], brace[2], 'cleat', (0, y, z - 1), arm=-side)
            lead = []
            if i:
                below, wide, _ = yards[i - 1]
                lead = [rig(side * (wide // 2 + 1), below, z - 1, 'pulley')]
            line(side * sheet[0], sheet[1], sheet[2], 'cleat', (0, y, z - 1), arm=-side, sheet=True, guides=lead)
    return bands


main, fore = 1, -9
low = mast(main, 18, [(9, 11, 6), (14, 9, 4)], [((5, 1, 2), (5, 1, 0)), ((5, 1, 4), (5, 4, 7))])
front = mast(fore, 15, [(8, 9, 5), (12, 7, 3)], [((5, 1, -8), (5, 1, -10)), ((5, 1, -7), (4, 1, -11))])
for s in (-1, 1):
    line(s * 5, 1, main, 'cleat', (0, low[0], main))
    line(s * 5, 1, fore, 'cleat', (0, front[0], fore))
# Gurupés, com o estai do traquete, e o estai do grande até o pé do traquete.
for x, y, z in ((0, 0, -17), (0, 1, -18), (0, 1, -19), (0, 2, -20), (0, 2, -21)):
    put(x, y, z, 'stripped_dark_oak_log', axis='z')
put(0, 1, -17, 'stripped_dark_oak_log', axis='z')
line(0, 3, -21, 'cleat', (0, front[1], fore))
line(0, 0, -6, 'cleat', (0, low[1], main))
# Cesto da gávea e a escada de corda que leva até ele.
for x in range(-1, 2):
    for z in range(main - 1, main + 2):
        if (x, z) != (0, main):
            put(x, 15, z, 'spruce_slab', type='top', waterlogged=False)
            if z == main - 1:
                put(x, 16, z, 'dark_oak_fence')
for y in range(16):
    put(0, y, main + 1, RIG + 'ratlines', facing='north')
put(0, 19, main, 'black_banner', {'id': MC + 'banner', 'patterns': [{'pattern': MC + 'skull', 'color': 'white'}]}, rotation=8)
rig(0, 16, fore, 'wind_chicken')
for z in (-6, -3, 0, 3, 6):
    rig(0, -8, z, 'keel')

# ---------------------------------------------------------------- lastro
# Pedra no fundo, no porão de vante e no bico de proa. Sem ela os mastros viram o casco assim que a tripulação some,
# e o peso do castelo afunda a popa.
STONES = ('cobblestone', 'andesite', 'cobblestone', 'stone', 'mossy_cobblestone')


def stone(x, y, z):
    put(x, y, z, STONES[(x * 7 + y * 2 + z * 3) % 5])


for z in range(-13, 1):
    for x in (-1, 0, 1):
        if blocks.get((x, -6, z), ('',))[0].endswith('planks'):
            stone(x, -6, z)
for x, y, z in hold:
    if (x, y, z) not in blocks and (y == -5 and -14 <= z <= -4 or y in (-4, -3) and z <= -12):
        stone(x, y, z)

# ---------------------------------------------------------------- carga e luzes
for x, z in ((-2, 5), (-2, 6), (-1, 6)):
    put(x, -5, z, CBC + 'powder_charge', axis='y', waterlogged=False, damp=False)
for x, z in ((2, 5), (2, 6), (1, 6)):
    put(x, -5, z, CBC + 'solid_shot', {}, facing='up', waterlogged=False)
for x, y, z in ((2, -4, -8), (2, -4, -9), (-2, -4, -9), (-2, -4, -7), (2, -5, 1)):
    put(x, y, z, 'barrel', {'id': MC + 'barrel', 'LootTable': RIG + 'chests/corsair_hold'}, facing='up', open=False)
for z in (-7, 3):
    put(1, -2, z, 'lantern', hanging=True, waterlogged=False)
for s in (-1, 1):
    put(s * 4, 5, STERN, 'lantern', hanging=False, waterlogged=False)
    put(s * 5, 5, CABIN, 'lantern', hanging=False, waterlogged=False)
put(0, 2, -17, 'lantern', hanging=False, waterlogged=False)

BE_IDS = {RIG + k: RIG + 'rig' for k in ('yard', 'cleat', 'sail_winch', 'pulley', 'mast_band', 'wind_chicken', 'keel', 'rudder')}
BE_IDS.update({CBC + 'cast_iron_cannon_end': CBC + 'cannon_end', CREATE + 'mechanical_bearing': CREATE + 'mechanical_bearing',
               CBC + 'solid_shot': CBC + 'projectile_block'})


def finish(path):
    lo = [min(c[i] for c in blocks) for i in range(3)]
    size = [max(c[i] for c in blocks) - lo[i] + 1 for i in range(3)]
    palette, index, cells = [], {}, []
    for pos in sorted(blocks, key=lambda c: (c[1], c[2], c[0])):
        state = blocks[pos]
        if state not in index:
            index[state] = len(palette)
            entry = {'Name': state[0]}
            if state[1]:
                entry['Properties'] = dict(state[1])
            palette.append(entry)
        cell = {'state': index[state], 'pos': [pos[i] - lo[i] for i in range(3)]}
        if pos in data:
            tag = {k: v for k, v in data[pos].items()}
            if 'id' not in tag and state[0] in BE_IDS:
                tag['id'] = BE_IDS[state[0]]
            cell['nbt'] = tag
        cells.append(cell)
    nbt.write(path, {'DataVersion': DATA_VERSION, 'size': size, 'palette': palette, 'blocks': cells, 'entities': []})
    return lo, size


def weigh():
    """Mesma conta do NavalPhysics: massa do Sable contra o volume do casco e do ar que ele fecha."""
    light = ('planks', 'log', 'chest', 'barrel', 'shaft')
    faint = ('slab', 'stairs', 'fence', 'door', 'pane', 'lantern', 'ladder')
    known = {'cobblestone': 2, 'mossy_cobblestone': 2, 'andesite': 2, 'stone': 2, 'mast': .28, 'mast_band': .35, 'yard': .24, 'cleat': .15, 'pulley': .18, 'sail_winch': .45, 'keel': 1.5,
             'ratlines': .09, 'black_banner': 0}
    mass = moment = 0
    for (x, y, z), (name, _) in blocks.items():
        short = name.split(':')[1]
        m = known.get(short, .25 if any(k in short for k in faint) else .5 if any(k in short for k in light) else 1)
        mass += m
        moment += m * (y + .5)
    solid = {c for c, (n, _) in blocks.items() if not any(k in n for k in ('fence', 'pane', 'lantern', 'cleat', 'banner', 'mast', 'yard'))}
    wet = solid | hold
    left, level = mass, -9.
    for y in range(-9, 6):
        layer = sum(1 for c in wet if c[1] == y)
        if layer >= left:
            level = y + left / layer
            break
        left -= layer
    return mass, moment / mass, level


if __name__ == '__main__':
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'sableseas')
    out = os.path.join(root, 'structure', 'ships')
    os.makedirs(out, exist_ok=True)
    lo, size = finish(os.path.join(out, 'corsair.nbt'))
    mass, high, level = weigh()
    print('blocos', len(blocks), 'tamanho', size, 'origem', [-v for v in lo], 'cola', GLUE)
    print('massa %.1f centro y=%.2f linha d\'água y=%.2f porão %d' % (mass, high, level, len(hold)))
    if '--preview' in sys.argv:
        import preview
        preview.draw(blocks, sys.argv[sys.argv.index('--preview') + 1], level)
