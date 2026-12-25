"""A frota de navios pequenos. Cada função desenha um navio.

    python3 tools/ships/frota.py                     grava as estruturas e acerta linha d'água, cola e postos nos JSON
    python3 tools/ships/frota.py skiff fisher        só esses
    python3 tools/ships/frota.py --preview pasta     desenha rascunhos em vez de gravar
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from estaleiro import CREATE, MC, RIG, Yard  # noqa: E402

FLEET = {}


def ship(f):
    FLEET[f.__name__] = f
    return f


def log(name, axis='z'):
    return name, {'axis': axis}


def slab(name, kind='bottom'):
    return name + '_slab', {'type': kind, 'waterlogged': False}


def stair(name, facing, half='bottom'):
    return name + '_stairs', {'facing': facing, 'half': half, 'shape': 'straight', 'waterlogged': False}


def door(name, facing, half='bottom', opened=False):
    return name + '_trapdoor', {'facing': facing, 'half': half, 'open': opened, 'powered': False, 'waterlogged': False}


def lamp(kind='lantern', hanging=False):
    return kind, {'hanging': hanging, 'waterlogged': False}


def fire(y, x, z, y0, kind='campfire'):
    y.put(x, y0, z, kind, {'id': MC + 'campfire'}, facing='north', lit=True, signal_fire=False, waterlogged=False)


def boat(name, z0, digits, tuck, skin, wall, rail=None, gaps=(), wheel=True, blades=2, run=None):
    """Casco com convés fechado, borda em volta e o timão na popa, ligado ao rolamento que gira o leme."""
    y = Yard(name)
    plan = y.plan(z0, digits)
    stern = max(plan)
    low = min(tuck)
    y.loft(plan, tuck, {h: -1 - h for h in tuck}, run or {h: 0 if h == -1 else 1 - h for h in tuck}, skin)
    for x, z in y.rim():
        if (abs(x), z) in gaps:
            continue
        spec = wall(x, z) if callable(wall) else wall
        y.put(x, 0, z, *(spec if isinstance(spec, tuple) else (spec,)))
        if rail:
            spec = rail(x, z) if callable(rail) else rail
            if spec:
                y.put(x, 1, z, *(spec if isinstance(spec, tuple) else (spec,)))
    if wheel:
        y.helm(stern - 2, blades=blades)
    y.stern, y.bow, y.low = stern, z0, low
    return y


def floor(y, *also):
    return sorted({c for c in y.hull if c[1] == y.low} | {c for c in y.hold if c[1] in also})


# ================================================================ canoa do explorador
@ship
def canoe():
    """Canoa com flutuador dos dois lados, uma vela e lugar para dois."""
    y = Yard('canoe')
    y.art(-2, -3, """
        .v.
        .#.
        .#.
        .#.
        .#.
        .^.""", **{'#': log('dark_oak_log'), 'v': stair('dark_oak', 'south', 'top'), '^': stair('dark_oak', 'north', 'top')})
    y.art(-1, -5, """
        .v.
        .#.
        ###
        ###
        ###
        ###
        ###
        ###
        ###
        .#.
        .^.""", **{'#': 'spruce_planks', 'v': stair('spruce', 'south', 'top'), '^': stair('spruce', 'north', 'top')})
    y.art(0, -6, """
        .a.
        .o.
        #.#
        #.#
        #.#
        #.#
        #.#
        #.#
        #.#
        #.#
        #.#
        .o.
        .e.""", **{'#': log('stripped_spruce_log'), 'o': log('dark_oak_log', 'y'), 'a': stair('dark_oak', 'north'), 'e': stair('dark_oak', 'south')})
    # Bicos altos, como nas canoas de mar aberto.
    y.put(0, 1, -6, 'dark_oak_fence')
    y.put(0, 2, -6, *lamp())
    y.put(0, 1, 6, *slab('dark_oak'))
    y.put(0, 1, 5, *slab('dark_oak'))
    # Um flutuador de cada lado e os braços que os seguram: com um só ela virava na primeira onda alta.
    for z in range(-2, 4):
        y.both(4, -1, z, *log('stripped_oak_log'))
    y.both(4, -1, -3, *stair('oak', 'south', 'top'))
    y.both(4, -1, 4, *stair('oak', 'north', 'top'))
    for z in (-1, 2):
        for x in (2, 3, 4):
            y.both(x, 0, z, *slab('oak'))
    y.mast(-2, 7, [dict(y=6, w=5, h=5, winch=(1, 1, -1), brace=(1, 1, 1), sheet=(1, 1, 2), color=0xE8C48A)])
    y.helm(3, under=-1, blades=2)
    y.chest(0, 0, -3, 'canoe', kind='barrel')
    y.put(3, 1, 2, 'potted_bamboo')
    y.post('captain', 0, 0, -1)
    return y


# ================================================================ bote dos trombadinhas
@ship
def skiff():
    """Bote preto e baixo, com pano escuro e espaço para o que foi roubado."""
    y = boat('skiff', -6, '011223333222', {-1: 0, -2: 0, -3: 0}, lambda x, h, z: 'spruce_planks' if h == -1 and not y_edge(x, z) else 'dark_oak_planks', 'dark_oak_planks')
    for z in range(-6, -3):
        for x in (-1, 0, 1):
            if (x, z) in y.deck and y.edge(x, z):
                y.put(x, 1, z, *slab('dark_oak'))
    y.put(0, 1, -6, 'dark_oak_planks')
    y.put(0, 2, -6, 'skeleton_skull', {'id': MC + 'skull'}, rotation=0, powered=False)
    y.mast(-2, 8, [dict(y=7, w=5, h=5, winch=(1, 0, -1), brace=(2, 1, 1), sheet=(2, 1, 2), color=0x1E1C22)])
    y.chest(1, 0, -3, 'thief_loot', 'south')
    y.chest(-1, 0, -3, 'thief_loot', kind='barrel')
    y.both(2, 1, -3, *lamp('soul_lantern'))
    y.both(3, 0, -2, 'dark_oak_trapdoor', facing='east', half='bottom', open=True, powered=False, waterlogged=False)
    y.keel(-4, -2, -1, 0)
    y.ballast(floor(y, -2), gm=1)
    y.post('captain', 0, 0, -4)
    y.post('marine', 1, 0, 1)
    y.post('marine', -1, 0, 1)
    return y


def y_edge(x, z):
    return abs(x) > 1


# ================================================================ barco de pesca
@ship
def fisher():
    """Traineira colorida: casa do leme na popa, varal de rede e barris de peixe."""
    def skin(x, h, z):
        return 'mangrove_planks' if h <= -3 else 'birch_planks' if h == -2 or abs(x) < 3 else 'warped_planks'
    y = boat('fisher', -8, '0112233333333332', {-1: 0, -2: 0, -3: 1}, skin, 'warped_planks')
    # Verdugo amarelo por cima da borda e a proa subindo.
    for x, z in y.rim():
        if z < 2:
            y.put(x, 1, z, *(('warped_planks',) if z < -5 else slab('bamboo')))
    y.put(0, 1, -8, 'stripped_mangrove_log', axis='y')
    y.put(0, 2, -8, *lamp())
    y.both(1, 2, -7, *slab('bamboo'))
    # Casa do leme, com teto vermelho.
    for x, z in y.rim():
        if z >= 2:
            corner = (abs(x), z) in ((3, 2), (3, 6), (2, 7))
            y.put(x, 0, z, *(log('stripped_birch_log', 'y') if corner else ('birch_planks',)))
            y.put(x, 1, z, *(log('stripped_birch_log', 'y') if corner else ('glass_pane',)))
    for x in range(-3, 4):
        for z in range(2, 8):
            y.put(x, 2, z, *slab('mangrove'))
    for x in (1, 2):
        y.both(x, 1, 2, 'glass_pane')
        y.both(x, 0, 2, 'birch_planks')
    y.put(0, 3, 6, *lamp())
    y.put(0, 2, 6, 'mangrove_planks')
    y.flag(0, 3, 7, 'orange')
    # Mastro, com o varal de rede entre ele e a casa.
    y.mast(-4, 9, [dict(y=8, w=5, h=5, winch=(1, 0, -3), brace=(3, 1, -2), sheet=(3, 1, -1), color=0xE07A3C)])
    for h in (0, 1):
        y.put(-2, h, 0, 'cobweb')
    y.put(-2, 0, -1, 'cobweb')
    y.chest(2, 0, 1, 'fisher_catch', kind='barrel')
    y.chest(2, 1, 1, 'fisher_catch', kind='barrel')
    y.chest(2, 0, 0, 'fisher_catch', kind='barrel')
    y.put(2, 1, 0, 'orange_carpet')
    y.chest(-2, 0, 5, 'fisher_cabin', 'east')
    y.put(2, 0, 5, 'crafting_table')
    y.anchor(-6, -8)
    y.candle(2, 1, 5, n=2)
    y.ballast(floor(y, -2), gm=1)
    y.post('captain', 1, 0, -5)
    y.post('sailor', 2, 0, -2)
    y.post('sailor', -2, 0, -3)
    y.post('sailor', 0, 0, 0)
    return y


# ================================================================ chalupa dos ladrões
@ship
def thief():
    """Chalupa fina e preta. Porão de carga no meio, ganchos de abordagem nas bordas e nenhuma luz de verdade."""
    def skin(x, h, z):
        return 'dark_oak_planks' if h == -1 and abs(x) > 2 or h < -1 else 'spruce_planks'
    y = boat('thief', -11, '01112233333333333322', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'dark_oak_planks')
    for x, z in y.rim():
        if z <= -7:
            y.put(x, 1, z, 'dark_oak_planks')
        elif z >= 5:
            y.put(x, 1, z, *slab('dark_oak'))
    for h in (0, 1, 2):
        y.put(0, h, -11, 'dark_oak_log', axis='y')
    # Gurupés comprido e a caveira na ponta dele.
    for z, h in ((-12, 2), (-13, 2), (-14, 3)):
        y.put(0, h, z, 'stripped_dark_oak_log', axis='z')
    y.put(0, 3, -13, *slab('dark_oak'))
    y.put(0, 4, -14, 'wither_skeleton_skull', {'id': MC + 'skull'}, rotation=0, powered=False)
    # Gaiúta baixa: o esconderijo do saque fica embaixo dela.
    for z in range(-1, 3):
        for x in (-1, 0, 1):
            y.put(x, 0, z, 'dark_oak_planks' if x else 'spruce_planks')
            y.put(x, 1, z, *slab('dark_oak'))
    y.chest(0, 0, -1, 'thief_loot', 'north')
    y.chest(1, 0, -1, 'thief_loot', kind='barrel')
    y.chest(-1, 0, -1, 'thief_loot', kind='barrel')
    y.chest(0, 0, 2, 'thief_loot', 'south')
    y.put(0, 1, 2, *slab('dark_oak'))
    for z in (-3, 1, 4):
        y.both(3, 1, z, 'chain', axis='y', waterlogged=False)
        y.both(3, 2, z, 'iron_bars')
    y.mast(-4, 13, [dict(y=7, w=9, h=5, winch=(2, 0, -3), brace=(3, 1, -1), sheet=(3, 1, 0)),
                    dict(y=11, w=5, h=3, winch=(-2, 0, -3), brace=(3, 1, 2), sheet=(3, 1, 3))], color=0x17151B)
    for h in range(11):
        y.put(0, h, -3, RIG + 'ratlines', facing='north')
    y.flag(0, 14, -4, 'black', [('stripe_downright', 'purple'), ('skull', 'light_gray')])
    y.both(2, 1, 8, *lamp('soul_lantern'))
    y.both(2, 0, -6, 'barrel', {'id': MC + 'barrel'}, facing='up', open=False)
    y.keel(-5, -4, -2, 0)
    y.ballast(floor(y, -3), gm=1.1)
    y.post('captain', 0, 0, -7)
    y.post('lookout', 0, 0, -9)
    y.post('marine', 2, 0, 1)
    y.post('marine', -2, 0, 1)
    return y


# ================================================================ correio do mar
@ship
def courier():
    """Fino e alto, branco com faixa vermelha. Dois panos grandes para o tamanho do casco."""
    def skin(x, h, z):
        return 'mangrove_planks' if h == -2 else 'birch_planks'
    y = boat('courier', -10, '011122333333333322', {-1: 0, -2: 0, -3: 1}, skin, 'birch_planks')
    for x, z in y.rim():
        y.put(x, 1, z, *(('mangrove_planks',) if z <= -7 else slab('mangrove')))
    for h in (1, 2):
        y.put(0, h, -10, 'stripped_birch_log', axis='y')
    y.anchor(-8, -10)
    for z, h in ((-11, 2), (-12, 3)):
        y.put(0, h, z, 'stripped_birch_log', axis='z')
    y.put(0, 2, -9, *slab('mangrove'))
    y.put(0, 4, -12, 'yellow_banner', {'id': MC + 'banner', 'patterns': []}, rotation=8)
    # A caixa do correio: baú, sino e a mesa onde as cartas são separadas.
    y.chest(2, 0, 2, 'courier_mail', 'west')
    y.chest(2, 0, 1, 'courier_mail', kind='barrel')
    y.put(2, 1, 1, 'red_carpet')
    y.put(-2, 0, 1, 'lectern', facing='east', has_book=False, powered=False)
    y.put(-2, 0, 2, 'loom', facing='east')
    y.bell(-2, 1, 2)
    y.mast(-3, 14, [dict(y=7, w=7, h=5, winch=(1, 0, -2), brace=(3, 2, -1), sheet=(3, 2, 0)),
                    dict(y=12, w=5, h=4, winch=(-1, 0, -2), brace=(3, 2, 2), sheet=(3, 2, 3))], color=0xF7F1E3)
    y.flag(0, 15, -3, 'red', [('stripe_middle', 'white'), ('rhombus', 'yellow')])
    y.both(3, 2, 5, *lamp())
    y.both(1, 0, -5, 'barrel', {'id': MC + 'barrel'}, facing='up', open=False)
    y.candle(1, 1, -5, 'red')
    y.candle(-1, 1, -5, 'white', 2)
    y.keel(-4, -4, -2, 0)
    y.ballast(floor(y, -2), gm=1)
    y.post('captain', 0, 0, -6)
    y.post('marine', 0, 0, 1)
    return y


# ================================================================ barco-loja
@ship
def trader():
    """Barcaça larga com toldos listrados e mercadoria à mostra."""
    def skin(x, h, z):
        return 'jungle_planks' if h == -2 else 'spruce_planks' if h < -2 else 'jungle_planks' if abs(x) > 2 else 'oak_planks'
    y = boat('trader', -10, '1223333333333333333', {-1: 0, -2: 0, -3: 0, -4: 1}, skin, 'jungle_planks', gaps={(3, 0), (3, 1)})
    for x, z in y.rim():
        if z <= -8 or z >= 7:
            y.put(x, 1, z, *slab('jungle'))
    y.both(3, 0, 0, *door('jungle', 'west'))
    y.both(3, 0, 1, *door('jungle', 'west'))
    # Dois toldos, um por cima da banca da proa e outro da popa.
    def awning(z0, z1, a, b):
        for x, z in ((2, z0), (2, z1)):
            for h in (0, 1, 2):
                if (x, h, z) not in y.blocks:
                    y.both(x, h, z, 'stripped_oak_log' if h == 0 else 'oak_fence', **({'axis': 'y'} if h == 0 else {}))
        for z in range(z0 - 1, z1 + 2):
            for x in range(-3, 4):
                name = (a if (x + 3) % 2 == 0 else b) + '_wool'
                if abs(x) < 3:
                    y.put(x, 3, z, name)
                else:
                    y.put(x, 2, z, name)
    awning(-6, -2, 'red', 'white')
    awning(2, 5, 'yellow', 'white')
    for z, name in ((-5, 'melon'), (-4, 'hay_block'), (-3, 'pumpkin')):
        y.put(2, 0, z, name, **({'axis': 'y'} if name == 'hay_block' else {}))
    for z in (-5, -4, -3):
        y.chest(-2, 0, z, 'trader_stock', kind='barrel')
    y.put(-2, 1, -4, 'potted_red_tulip')
    y.put(2, 1, -4, 'potted_blue_orchid')
    y.put(-2, 0, 3, 'loom', facing='east')
    y.put(-2, 0, 4, 'crafting_table')
    y.chest(2, 0, 3, 'trader_stock', 'west')
    y.chest(2, 0, 4, 'trader_stock', kind='barrel')
    y.put(2, 1, 4, 'decorated_pot', {'id': MC + 'decorated_pot'}, facing='north', cracked=False, waterlogged=False)
    y.mast(-8, 10, [dict(y=9, w=7, h=5, winch=(1, 0, -7), brace=(3, 1, -7), sheet=(3, 1, -6), color=0xF2C14E)])
    y.flag(0, 11, -8, 'yellow', [('stripe_center', 'red')])
    for x, z in ((-1, -4), (1, -4), (-1, 4), (1, 3)):
        y.put(x, 2, z, *lamp(hanging=True))
    y.put(0, 4, -4, *lamp())
    y.bell(2, 1, 3, 'east')
    y.candle(2, 1, -3, 'yellow')
    y.candle(-2, 1, -5, 'orange')
    y.candle(-2, 1, 4, 'red', 2)
    y.keel(-5, -4, 0, 2)
    y.ballast(floor(y, -3), gm=1.2)
    y.post('captain', 1, 0, -1)
    y.post('marine', -1, 0, -1)
    y.post('marine', 1, 0, 1)
    return y


# ================================================================ guarda-costeira
@ship
def cutter():
    """Escuna de patrulha com quatro canhões, casco branco e faixa azul."""
    guns = {(3, -4), (3, 1)}

    def skin(x, h, z):
        return 'warped_planks' if h == -2 else 'spruce_planks' if h < -2 else 'birch_planks' if abs(x) > 2 else 'spruce_planks'
    y = boat('cutter', -12, '01122333333333333333322', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'birch_planks', gaps={(3, -4), (3, 1)})
    for x, z in y.rim():
        if (abs(x), z) not in guns and abs(z + 4) != 1 and abs(z - 1) != 1:
            y.put(x, 1, z, *(('birch_planks',) if z <= -8 or z >= 7 else slab('birch')))
    for z in (-5, -3, 0, 2):
        y.both(3, 0, z, 'stripped_birch_log', axis='y')
        y.both(3, 1, z, *slab('warped'))
    for s, zs in ((1, (-4, 1)), (-1, (-4, 1))):
        for z in zs:
            y.gun(s * 2, z, s)
    for h in (1, 2):
        y.put(0, h, -12, 'stripped_birch_log', axis='y')
    y.anchor(-10, -12)
    for z, h in ((-13, 2), (-14, 2), (-15, 3)):
        y.put(0, h, z, 'stripped_spruce_log', axis='z')
    # Tombadilho de um degrau, com lanternas e a bandeira.
    y.mast(-7, 14, [dict(y=8, w=9, h=5, winch=(2, 0, -6), brace=(3, 2, -9), sheet=(3, 2, -8)),
                    dict(y=12, w=5, h=3, winch=(-2, 0, -6), brace=(2, 2, -10), sheet=(3, 2, -9), lead=True)], color=0xF4F6F8)
    y.mast(4, 12, [dict(y=9, w=7, h=5, winch=(2, 0, 5), brace=(3, 2, 7), sheet=(3, 2, 8))], color=0xF4F6F8)
    for h in range(12):
        y.put(0, h, -6, RIG + 'ratlines', facing='north')
    y.flag(0, 13, 4, 'blue', [('cross', 'white'), ('border', 'light_blue')])
    y.both(2, 2, 10, *lamp())
    y.bell(0, 3, -12)
    y.candle(-1, 1, 6, 'light_blue')
    y.chest(1, 0, 6, 'cutter_locker', 'west')
    y.put(-1, 0, 6, 'cartography_table')
    y.keel(-5, -4, -1, 2)
    y.ballast(floor(y, -3), gm=1.2, most=80)
    y.post('captain', 1, 0, 8)
    y.post('lookout', 0, 0, -9)
    y.post('marine', 1, 0, -9)
    y.post('marine', -1, 0, -9)
    return y


# ================================================================ barco da cura
@ship
def healer():
    """Enfermaria flutuante: tenda branca com a cruz vermelha, camas, poções e jardim de ervas."""
    def skin(x, h, z):
        return 'cherry_planks' if h == -2 else 'birch_planks'
    y = boat('healer', -9, '012233333333333332', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'birch_planks', gaps={(3, -3)})
    for x, z in y.rim():
        if z <= -6 or z >= 5:
            y.put(x, 1, z, *slab('cherry'))
    y.both(3, 0, -3, *door('birch', 'west'))
    for z in (-1, 4):
        for h in (1, 2):
            y.both(3, h, z, 'birch_fence')
    for z in range(-2, 6):
        for x in range(-3, 4):
            y.put(x, 3, z, 'white_wool')
    for x, z in ((0, 0), (0, 1), (0, 2), (0, 3), (-1, 1), (1, 1), (-1, 2), (1, 2)):
        y.put(x, 3, z, 'red_wool')
    for s, name in ((1, 'white'), (-1, 'pink')):
        y.put(s * 2, 0, 0, name + '_bed', {'id': MC + 'bed'}, facing='north', part='foot', occupied=False)
        y.put(s * 2, 0, -1, name + '_bed', {'id': MC + 'bed'}, facing='north', part='head', occupied=False)
    y.put(2, 0, 2, 'barrel', {'id': MC + 'barrel', 'LootTable': RIG + 'chests/healer_kit'}, facing='up', open=False)
    y.put(2, 1, 2, 'brewing_stand', {'id': MC + 'brewing_stand'}, has_bottle_0=True, has_bottle_1=True, has_bottle_2=False)
    y.chest(2, 0, 3, 'healer_kit', 'west')
    y.put(-2, 0, 2, 'water_cauldron', level=3)
    y.put(-2, 0, 3, 'composter', level=0)
    y.put(-2, 1, 3, 'potted_allium')
    for x, name in ((2, 'potted_oxeye_daisy'), (-2, 'potted_azure_bluet')):
        y.put(x, 0, -5, 'moss_block')
        y.put(x, 1, -5, name)
    y.mast(-5, 11, [dict(y=10, w=7, h=6, winch=(1, 0, -4), brace=(3, 1, -5), sheet=(3, 1, -4), color=0xFFFFFF)])
    y.flag(0, 12, -5, 'white', [('straight_cross', 'red')])
    for h in (1, 2):
        y.put(0, h, -9, 'stripped_cherry_log', axis='y')
    y.anchor(-7, -9)
    y.put(0, 3, -9, *lamp())
    y.both(1, 2, 3, *lamp(hanging=True))
    y.keel(-5, -3, 0)
    y.ballast(floor(y, -3), gm=1.2)
    y.post('captain', 1, 0, -2)
    y.post('marine', -1, 0, -2)
    y.post('marine', 0, 0, 1)
    return y


# ================================================================ canhoneira
@ship
def gunboat():
    """Remo, um pano pequeno e um canhão na proa. Sozinha assusta pouco. Elas não vêm sozinhas."""
    y = boat('gunboat', -7, '122222222222', {-1: 0, -2: 0, -3: 0}, lambda x, h, z: 'dark_oak_planks' if h <= -3 else 'spruce_planks' if h == -2 or abs(x) < 2 else 'crimson_planks',
             'crimson_planks', gaps={(0, -7), (1, -7)})
    y.bow_gun(0, -4)
    for x in (-1, 1):
        y.put(x, 0, -7, *slab('dark_oak'))
        y.put(x, 0, -4, 'stripped_spruce_log', axis='z')
    for z in range(-6, 0):
        y.both(2, 1, z, *(slab('dark_oak') if z > -5 else ('dark_oak_planks',)))
    # Remos nos dois bordos.
    for z in (0, 2):
        y.both(3, 0, z, 'spruce_fence')
        y.both(4, 0, z, 'spruce_fence')
        y.both(5, -1, z, *door('spruce', 'east', 'top'))
        y.both(4, -1, z, 'spruce_fence')
    y.mast(-1, 7, [dict(y=6, w=5, h=4, winch=(1, 0, 0), brace=(2, 1, 1), sheet=(2, 1, 2), color=0x8C2B2B)])
    y.flag(0, 8, -1, 'black', [('stripe_bottom', 'red')])
    y.chest(1, 0, -2, 'gunboat_locker', kind='barrel')
    y.put(-1, 0, -2, 'createbigcannons:powder_charge', axis='y', waterlogged=False, damp=False)
    y.both(2, 1, 4, *lamp())
    y.keel(-4, -3, -1)
    y.ballast(floor(y, -2), gm=1)
    y.post('captain', 1, 0, 1)
    return y


# ================================================================ brulote
@ship
def fireship():
    """Um casco velho cheio de breu. Já vem pegando fogo."""
    y = boat('fireship', -8, '0112222222222221', {-1: 0, -2: 0, -3: 0}, lambda x, h, z: 'dark_oak_planks' if (x * 5 + z * 3 + h) % 4 else 'crimson_planks',
             lambda x, z: 'dark_oak_planks' if (x + z * 3) % 5 else 'dark_oak_fence')
    for h in (0, 1):
        y.put(0, h, -8, 'dark_oak_log', axis='y')
    y.put(0, 1, -9, 'pointed_dripstone', thickness='tip', vertical_direction='up', waterlogged=False)
    y.put(0, 0, -9, 'dark_oak_log', axis='z')
    for x, z in ((1, -5), (-1, -3), (1, 0), (-1, 1)):
        fire(y, x, z, 0)
    for x, z in ((-1, -5), (1, -3), (-1, -1), (1, 1)):
        y.chest(x, 0, z, None, kind='barrel')
        y.put(x, 1, z, 'red_candle', candles=1 + (z & 1), lit=True, waterlogged=False)
    y.mast(-4, 8, [dict(y=7, w=5, h=5, winch=(1, 0, -3), brace=(2, 1, -1), sheet=(2, 1, 0), color=0x5A2A1C)])
    y.put(0, 9, -4, *lamp())
    y.keel(-4, -4, -2, 0)
    y.ballast(floor(y, -2), gm=1)
    y.post('captain', 0, 0, -6)
    y.post('marine', 0, 0, 0)
    y.post('marine', 0, 0, -1)
    y.post('marine', 0, 0, 2)
    return y


# ================================================================ caça-monstros
@ship
def hunter():
    """Baleeira reforçada. Mandíbula na proa, troféus no mastro, quatro canhões e um só assunto."""
    def skin(x, h, z):
        return 'dark_oak_planks' if h in (-2, -4) else 'spruce_planks' if h < -1 or abs(x) > 3 or (x + z) % 7 else 'oak_planks'
    guns = {(4, -4), (4, 1)}
    y = boat('hunter', -13, '0122334444444444444444433', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'spruce_planks', gaps=guns)
    for x, z in y.rim():
        if (abs(x), z) not in guns and abs(z + 4) != 1 and abs(z - 1) != 1:
            y.put(x, 1, z, *(('spruce_planks',) if z < -8 else ('dark_oak_fence',)))
    for z in (-5, -3, 0, 2):
        y.both(4, 0, z, 'stripped_dark_oak_log', axis='y')
        y.both(4, 1, z, 'stripped_dark_oak_log', axis='y')
    for s in (1, -1):
        for z in (-4, 1):
            y.gun(s * 3, z, s)
    # A mandíbula.
    for z, h, x in ((-13, 2, 1), (-14, 2, 1), (-15, 3, 1), (-16, 4, 1), (-13, 0, 1), (-14, -1, 1), (-15, -1, 1), (-16, 0, 1)):
        y.both(x, h, z, 'bone_block', axis='z')
    for z, h in ((-15, 2), (-16, 3)):
        y.both(1, h, z, 'pointed_dripstone', thickness='tip', vertical_direction='down', waterlogged=False)
    for z, h in ((-14, 0), (-16, 1)):
        y.both(1, h, z, 'pointed_dripstone', thickness='tip', vertical_direction='up', waterlogged=False)
    for h in range(-1, 4):
        y.put(0, h, -13, 'dark_oak_log', axis='y')
    y.put(0, 2, -14, 'dark_oak_log', axis='z')
    y.put(0, -1, -14, 'dark_oak_log', axis='z')
    y.put(0, 0, -14, 'dark_oak_log', axis='y')
    y.put(0, 1, -14, 'dark_oak_log', axis='y')
    y.mast(-7, 16, [dict(y=8, w=9, h=5, winch=(2, 0, -6), brace=(4, 2, -9), sheet=(4, 2, -8)),
                    dict(y=13, w=7, h=4, winch=(-2, 0, -6), brace=(3, 2, -10), sheet=(4, 2, -9))], color=0x8A8F76)
    y.both(4, 2, -9, *slab('dark_oak')) if (4, 2, -9) not in y.blocks else None
    y.mast(5, 13, [dict(y=9, w=9, h=6, winch=(2, 0, 6), brace=(4, 2, 8), sheet=(4, 2, 9))], color=0x8A8F76)
    for h in range(14):
        y.put(0, h, -6, RIG + 'ratlines', facing='north')
    # Troféus: costelas presas nas laterais e um olho em cima do mastro.
    for z in (-1, -2):
        y.both(5, 0, z, 'bone_block', axis='y')
        y.both(5, -1, z, 'bone_block', axis='y')
    y.put(0, 17, -7, 'sea_lantern')
    y.put(0, 18, -7, 'dragon_head', {'id': MC + 'skull'}, rotation=0, powered=False)
    y.flag(0, 14, 5, 'gray', [('skull', 'white'), ('border', 'red')])
    # Suporte de arpões e a caldeira.
    for z in (3, 4):
        y.both(3, 0, z, 'fletching_table')
        y.both(3, 1, z, 'lightning_rod', facing='up', powered=False, waterlogged=False)
    y.put(1, 0, -1, 'cauldron')
    fire(y, -1, -1, 0)
    y.chest(1, 0, 8, 'hunter_trophies', 'west')
    y.chest(-1, 0, 8, 'hunter_trophies', 'east')
    y.both(3, 2, 11, *lamp())
    y.both(1, 1, 8, 'gray_candle', candles=3, lit=False, waterlogged=False)
    y.put(0, 0, 8, 'dark_oak_log', axis='y')
    y.bell(0, 1, 8)
    y.keel(-5, -5, -2, 1, 3)
    y.ballast(floor(y, -3), gm=1.4, most=120)
    y.post('captain', 1, 0, 9)
    y.post('lookout', 0, 0, -11)
    y.post('marine', 2, 0, -10)
    y.post('marine', -2, 0, -10)
    y.post('marine', 2, 0, -1)
    y.post('marine', -2, 0, -2)
    return y


# ================================================================ barca da festa
@ship
def bards():
    """Listras de madeira colorida, palco no meio, varal de lanternas e música que se ouve de longe."""
    stripe = ('cherry_planks', 'bamboo_planks', 'warped_planks', 'mangrove_planks')

    def skin(x, h, z):
        return stripe[(z // 2) % 4] if h == -1 and abs(x) > 2 or h == -2 else 'cherry_planks' if h < -2 else 'bamboo_mosaic' if (x + z) % 2 else 'cherry_planks'
    y = boat('bards', -9, '01223333333333333322', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, lambda x, z: stripe[(z // 2 + 1) % 4])
    for x, z in y.rim():
        if z <= -6 or z >= 7:
            y.put(x, 1, z, *slab(('cherry', 'bamboo', 'warped', 'mangrove')[z % 4]))
    # Palco de um degrau, com os instrumentos em volta.
    for x in range(-1, 2):
        for z in range(-1, 3):
            y.put(x, 0, z, *slab('bamboo'))
    for x, z in ((2, -1), (-2, -1), (2, 2), (-2, 2)):
        y.put(x, 0, z, 'note_block', instrument='harp', note=0, powered=False)
    y.put(2, 1, 2, 'flower_pot')
    y.put(2, 0, 0, 'jukebox', has_record=False)
    y.put(-2, 0, 0, 'hay_block', axis='x')
    y.put(-2, 0, 1, 'target', power=0)
    y.chest(2, 0, 4, 'bards_trunk', 'west')
    y.chest(-2, 0, 4, 'bards_trunk', kind='barrel')
    y.mast(-5, 12, [dict(y=10, w=9, h=6, winch=(2, 0, -4), brace=(3, 1, -3), sheet=(3, 1, -2), color=0xF08CC0)])
    y.flag(0, 13, -5, 'magenta', [('gradient_up', 'yellow'), ('circle', 'white')])
    # Varal: dois postes na popa e a corda de correntes com lanternas.
    for z in (6,):
        for h in range(5):
            y.both(3, h + (1 if (3, h, z) in y.blocks else 0), z, 'bamboo_fence') if (3, h, z) not in y.blocks else None
    y.box(-3, 3, 5, 5, 6, 6, 'chain', axis='x', waterlogged=False)
    for x, c in ((-2, 'soul_lantern'), (0, 'lantern'), (2, 'soul_lantern')):
        y.put(x, 4, 6, *lamp(c, True))
    for x, c in ((-3, 'pink'), (3, 'light_blue')):
        y.put(x, 6, 6, c + '_carpet')
    for i, z in enumerate((-4, -1, 1, 3)):
        y.both(3, 1, z, *lamp(('lantern', 'soul_lantern')[i % 2])) if (3, 1, z) not in y.blocks else None
    for h in (1, 2):
        y.put(0, h, -9, 'stripped_cherry_log', axis='y')
    y.anchor(-7, -9)
    for x, z, c in ((2, -1, 'magenta'), (-2, -1, 'lime'), (-2, 2, 'light_blue'), (-2, 0, 'yellow')):
        y.candle(x, 1, z, c)
    y.put(0, 3, -9, 'jack_o_lantern', facing='north')
    y.keel(-5, -3, 0, 2)
    y.ballast(floor(y, -3), gm=1.2)
    y.post('captain', 0, 0, 1)
    y.post('marine', 1, 0, 0)
    y.post('marine', -1, 0, 0)
    y.post('marine', 0, 0, -1)
    y.post('sailor', 1, 0, 4)
    return y


# ================================================================ barca de Natal
@ship
def noel():
    """Trenó que nada: patins dourados, saco de presentes, pinheiro aceso no meio e duas renas na proa."""
    def skin(x, h, z):
        return 'crimson_planks' if h < -1 or abs(x) > 2 else 'spruce_planks'
    y = boat('noel', -8, '233333333333333322', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'red_wool')
    for x, z in y.rim():
        y.put(x, 1, z, 'white_wool')
    # Patins que sobem em voluta na frente.
    for z in range(-7, 6):
        y.both(4, -1, z, 'stripped_bamboo_block', axis='z')
    for z, h in ((-8, -1), (-9, 0), (-10, 1), (-10, 2), (-9, 3), (-8, 3)):
        y.both(4, h, z, 'stripped_bamboo_block', axis='z' if h in (-1, 3) else 'y')
    y.both(3, 3, -8, *lamp())
    for z in (-5, 0, 4):
        y.both(4, 0, z, *slab('bamboo'))
    y.both(4, 0, -8, *slab('bamboo'))
    # O pinheiro, com estrela e lanternas.
    y.put(0, 0, 0, 'spruce_log', axis='y')
    y.put(0, 1, 0, 'spruce_log', axis='y')
    for h, r in ((2, 2), (3, 1), (4, 1), (5, 0), (6, 0)):
        for x in range(-r, r + 1):
            for z in range(-r, r + 1):
                if abs(x) + abs(z) <= r + (1 if h == 3 else 0):
                    y.put(x, h, z, 'spruce_leaves', distance=1, persistent=True, waterlogged=False)
    y.put(0, 2, 0, 'spruce_log', axis='y')
    y.put(0, 7, 0, 'glowstone')
    for x, h, z in ((2, 1, 0), (-2, 1, 0), (0, 1, 2), (0, 1, -2)):
        y.put(x, h, z, *lamp(hanging=True))
    for x, z, c in ((1, 1, 'red_candle'), (-1, -1, 'yellow_candle'), (1, -1, 'light_blue_candle'), (-1, 1, 'lime_candle')):
        y.put(x, 4, z, c, candles=1, lit=True, waterlogged=False)
    # Presentes: caixas com laço.
    for x, h, z, c, r in ((2, 0, 2, 'lime', 'red'), (2, 0, 3, 'blue', 'yellow'), (-2, 0, 2, 'yellow', 'green'), (-2, 0, 3, 'magenta', 'white'), (-2, 1, 3, 'orange', 'blue'),
                          (2, 0, -2, 'cyan', 'white'), (-2, 0, -2, 'red', 'white')):
        y.put(x, h, z, c + '_wool')
        if (x, h + 1, z) not in y.blocks:
            y.put(x, h + 1, z, r + '_carpet')
    y.put(-2, 2, 3, 'blue_carpet')
    y.put(-2, 1, 3, 'orange_wool')
    y.chest(1, 0, 4, 'noel_sack', 'north')
    y.chest(-1, 0, 4, 'noel_sack', 'north')
    y.mast(-4, 11, [dict(y=10, w=7, h=5, winch=(1, 0, -3), brace=(3, 2, -3), sheet=(3, 2, -2), color=0xC62828)])
    y.flag(0, 12, -4, 'green', [('stripe_center', 'red'), ('flower', 'white')])
    y.both(3, 2, 7, *lamp())
    y.keel(-5, -2, 1)
    y.ballast(floor(y, -3), gm=1.2)
    y.post('lookout', 1, 0, -6)
    y.post('lookout', -1, 0, -6)
    y.post('captain', 0, 0, 4)
    y.post('marine', 2, 0, 1)
    y.post('marine', -2, 0, 1)
    return y


def report(y):
    s = y.survey()
    lo = y.corner()
    return s, '%-9s %4d blocos %s massa %.0f linha %.2f calado %.1f borda %.2f GM %.2f caimento %.1f banda %.2f reserva %.1f braços %s' % (
        y.name, len(y.blocks), 'x'.join(str(max(c[i] for c in y.blocks) - lo[i] + 1) for i in range(3)), s['massa'], s['linha'], s['linha'] - lo[1], s['borda'], s['gm'], s['caimento'],
        s['banda'], s['reserva'], ' '.join('%d:%.2f' % a for a in s['braços']))


def main(fleet):
    args = sys.argv[1:]
    out = args.pop(args.index('--preview') + 1) if '--preview' in args else None
    args = [a for a in args if not a.startswith('--')] or list(fleet)
    data = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'sableseas')
    for name in args:
        y = fleet[name]()
        s, text = report(y)
        print(text)
        for kind, found in y.clash().items():
            print('   ', kind, 'encosta em', len(found), found[:6])
        for found in y.adrift():
            print('    lanterna solta em', *found)
        if out:
            import vista
            vista.draw(y, os.path.join(out, name + '.png'), s['linha'])
            continue
        y.finish(os.path.join(data, 'structure', 'ships', name + '.nbt'))
        for path in sorted(os.listdir(os.path.join(data, 'sableseas_ships'))):
            path = os.path.join(data, 'sableseas_ships', path)
            with open(path, encoding='utf-8') as f:
                spec = json.load(f)
            if spec['model']['structure'] != 'sableseas:ships/' + name:
                continue
            spec['model']['waterline'] = round(s['linha'] - y.corner()[1], 2)
            spec['model']['glue'] = [[y.local(p) for p in pair] for pair in y.glue]
            spec['posts'] = [{'role': r, 'pos': y.local(p)} for r, p in y.posts]
            with open(path, 'w', encoding='utf-8') as f:
                f.write(json.dumps(spec, ensure_ascii=False, indent=2) + '\n')


if __name__ == '__main__':
    main(FLEET)
