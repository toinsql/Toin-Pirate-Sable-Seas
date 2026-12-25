"""A segunda leva: dez navios, um para cada vela e cada peça nova.

    python3 tools/ships/armada.py                    grava as estruturas e acerta linha d'água, cola e postos nos JSON
    python3 tools/ships/armada.py junk --preview .   desenha rascunhos em vez de gravar
"""
from estaleiro import MC, RIG, Yard
from frota import boat, door, floor, lamp, log, main, slab, stair

FLEET = {}


def ship(f):
    FLEET[f.__name__] = f
    return f


def prow(y, *cells):
    """Talha-mar: cantos de madeira na frente da roda de proa."""
    for h, z in cells:
        y.fit(0, h, z, 'cutwater')


# ================================================================ junco das especiarias
@ship
def junk():
    """Três velas de junco, pavilhão de telhado curvo na popa e o convés cheio de caixas de chá."""
    def skin(x, h, z):
        return 'mangrove_planks' if h == -1 and abs(x) > 3 or h == -2 else 'dark_oak_planks' if h < -2 else 'jungle_planks'
    y = boat('junk', -13, '233444444444444444444444433', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'mangrove_planks')
    for x, z in y.rim():
        if z <= -10:
            y.put(x, 1, z, 'mangrove_planks')
        elif z >= 6:
            y.put(x, 1, z, 'mangrove_planks')
            y.put(x, 2, z, *slab('dark_oak'))
        else:
            y.put(x, 1, z, *slab('dark_oak'))
    # Os olhos, para o navio enxergar o caminho.
    y.both(3, 0, -12, 'ochre_froglight', axis='y')
    y.both(2, 2, -13, *stair('mangrove', 'south'))
    y.both(3, 2, -12, *stair('mangrove', 'south'))
    y.anchor(-11, -13)
    # O pavilhão: colunas, telhado de duas águas com os beirais virados para cima.
    for z in (7, 12):
        for h in range(0, 3):
            if h or (3, h, z) not in y.blocks:
                y.both(3, h, z, 'stripped_mangrove_log', axis='y')
    for x in range(-5, 6):
        for z in range(6, 14):
            edge = abs(x) == 5 or z in (6, 13)
            if edge:
                face = ('west' if x > 0 else 'east') if abs(x) == 5 else 'south' if z == 6 else 'north'
                y.put(x, 3, z, *stair('warped', face))
            else:
                y.put(x, 3, z, *slab('warped', 'top'))
    for x in range(-3, 4):
        for z in range(8, 12):
            edge = abs(x) == 3 or z in (8, 11)
            face = ('west' if x > 0 else 'east') if abs(x) == 3 else 'south' if z == 8 else 'north'
            y.put(x, 4, z, *(stair('warped', face) if edge else slab('warped')))
    for z in (6, 13):
        y.both(5, 4, z, *slab('dark_oak'))
        y.both(5, 2, z, *lamp('lantern', True))
    for x in (-2, 0, 2):
        y.put(x, 5, 9 if x else 10, *slab('dark_oak'))
    # Mastros. As talas do pano deixam a vela dura e fácil de rizar.
    red = 0xB5402C
    y.pole(-8, 12, [dict(kind='junk', y=10, w=6, h=7, winch=(1, 0, -7), sheets=[(2, 0, -3)], color=red)], shrouds=[(3, 1, -7)])
    y.pole(-1, 15, [dict(kind='junk', y=13, w=8, h=10, winch=(1, 0, 0), sheets=[(-2, 0, 4)], color=red)], shrouds=[(4, 2, 1)])
    y.pole(6, 14, [dict(kind='junk', y=12, w=5, h=6, winch=(1, 0, 5), color=red)])
    y.flag(0, 16, -1, 'yellow', [('circle', 'red'), ('border', 'red')])
    # Carga: chá, seda, porcelana e bambu.
    y.chest(-3, 0, -5, 'junk_spices', kind='barrel')
    y.chest(-3, 0, -4, 'junk_spices', kind='barrel')
    y.chest(-3, 1, -4, 'junk_spices', kind='barrel')
    y.chest(3, 0, -5, 'junk_spices', 'west')
    y.put(3, 0, -4, 'red_wool')
    y.put(3, 1, -4, 'yellow_carpet')
    y.put(3, 0, 2, 'bamboo_block', axis='z')
    y.put(3, 0, 3, 'bamboo_block', axis='z')
    y.put(3, 1, 2, 'potted_bamboo')
    y.put(-3, 0, 2, 'decorated_pot', {'id': MC + 'decorated_pot'}, facing='east', cracked=False, waterlogged=False)
    y.put(-3, 0, 3, 'decorated_pot', {'id': MC + 'decorated_pot'}, facing='east', cracked=False, waterlogged=False)
    y.chest(-2, 0, 12, 'junk_spices', 'east')
    y.put(2, 0, 12, 'potted_azalea_bush')
    # Peças de convés.
    y.fit(1, 0, 10, 'binnacle')
    y.fit(-3, 0, -1, 'bilge_pump', 'west')
    y.both(3, 0, -7, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.both(3, 0, 6, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    for z in (-6, 0, 4):
        y.abreast(5, -1, z, 'fender')
    y.lantern(4, 2, -3, 1, 'east')
    y.lantern(-4, 2, -3, 1, 'west')
    y.lantern(0, 5, 11, 1, 'south')
    y.keel(-5, -5, -2, 1, 4)
    y.ballast(floor(y, -3), gm=1.3, most=110)
    y.post('captain', 1, 0, 2)
    y.post('marine', -1, 0, -4)
    y.post('marine', 1, 0, -4)
    return y


# ================================================================ galé do esporão
@ship
def galley():
    """Longa e baixa, dez remos, uma ponta de ferro na linha d'água e a serpente em cima dela."""
    def skin(x, h, z):
        return 'crimson_planks' if h == -1 and (abs(x) > 2 or z < -12) else 'dark_oak_planks' if h < -1 else 'spruce_planks'
    y = boat('galley', -15, '011223333333333333333333333322', {-1: 0, -2: 0, -3: 1}, skin, 'dark_oak_planks')
    for x, z in y.rim():
        if z <= -9:
            y.put(x, 1, z, 'crimson_planks')
        elif z >= 7:
            y.put(x, 1, z, *(log('stripped_bamboo_block') if z < 13 else ('crimson_planks',)))
    # A roda de proa sobe e a serpente olha por cima do esporão.
    for h in (0, 1, 2, 3):
        y.put(0, h, -15, 'stripped_dark_oak_log', axis='y')
    y.fit(0, 3, -16, 'figurehead', style=3)
    y.put(0, 2, -16, *stair('dark_oak', 'south', 'top'))
    # A ponta passa dois blocos da figura, senão é a serpente que bate primeiro.
    for z in (-16, -17):
        y.put(0, -1, z, 'stripped_dark_oak_log', axis='z')
    y.fit(0, -1, -18, 'ram')
    y.fit(0, 0, -16, 'cutwater')
    y.fit(0, -2, -15, 'cutwater')
    y.both(1, 0, -13, 'ochre_froglight', axis='y')
    # Popa em leque e o toldo do capitão.
    for h in (1, 2, 3):
        y.put(0, h, 14, 'stripped_dark_oak_log', axis='y')
        y.both(1, h, 14, *(('crimson_planks',) if h < 3 else slab('crimson')))
    y.both(2, 2, 14, *slab('crimson'))
    y.put(0, 4, 14, *stair('dark_oak', 'south'))
    y.put(0, 4, 15, *stair('dark_oak', 'north', 'top'))
    y.put(0, 5, 15, *slab('dark_oak'))
    for z in (8, 12):
        for h in (2, 3):
            y.both(3, h, z, 'dark_oak_fence')
    for z in range(8, 13):
        for x in range(-3, 4):
            y.put(x, 4, z, ('purple' if (x + 3) % 2 == 0 else 'yellow') + '_wool')
    # Bancos corridos e cinco remos de cada lado.
    for z in (-6, -4, -2, 0, 2):
        y.abreast(3, 1, z, 'sweep')
    black = 0x3A1420
    y.pole(-9, 14, [dict(kind='lateen', y=12, w=9, h=8, winch=(1, 0, -8), sheets=[(2, 0, -5)], color=black)], shrouds=[(2, 0, -7)])
    y.pole(5, 14, [dict(kind='lateen', y=12, w=7, h=7, winch=(1, 0, 6), sheets=[(2, 0, 11)], color=black)], shrouds=[(3, 1, 4)])
    y.flag(0, 15, -9, 'black', [('skull', 'red'), ('border', 'red')])
    y.flag(0, 15, 5, 'red', [('stripe_center', 'black')])
    y.chest(-1, 0, 13, 'galley_plunder', 'north')
    y.chest(1, 0, 13, 'galley_plunder', 'north')
    y.chest(-2, 0, 8, 'galley_plunder', kind='barrel')
    y.put(2, 0, 8, 'red_carpet')
    y.fit(-2, 0, -11, 'bilge_pump', 'west')
    y.lantern(0, 5, 10, 0, 'south')
    y.keel(-4, -8, -4, 0, 4)
    y.ballast(floor(y, -2), gm=1.1, most=90)
    y.post('captain', 1, 0, 11)
    y.post('lookout', 0, 0, -13)
    y.post('marine', 1, 0, -11)
    y.post('marine', -1, 0, -11)
    return y


# ================================================================ drakkar
@ship
def longship():
    """Proa e popa iguais, escudos na borda, um pano só e a carranca que manda os monstros embora."""
    def skin(x, h, z):
        return 'dark_oak_planks' if h % 2 else 'spruce_planks' if h < -1 or abs(x) > 2 else 'oak_planks'

    def deck(x, h, z):
        return 'oak_planks' if h == -1 and abs(x) < 3 and abs(z) < 11 else skin(x, h, z)
    run = {-1: 0, -2: 5, -3: 6}
    y = boat('longship', -13, '011223333333333333333322110', {-1: 0, -2: 0, -3: 1}, deck, 'spruce_planks', wheel=False, run=run)
    y.helm(9)
    for x, z in y.rim():
        if abs(z) >= 8:
            y.put(x, 1, z, *(('spruce_planks',) if abs(z) >= 10 else slab('dark_oak')))
        if abs(z) >= 11:
            y.put(x, 2, z, *slab('dark_oak'))
    for s in (-1, 1):
        for h in (0, 1, 2, 3):
            y.put(0, h, s * 13, 'dark_oak_log', axis='y')
        for h in (3, 4, 5):
            y.put(0, h, s * 14, 'dark_oak_log', axis='y')
        y.put(0, 2, s * 14, *stair('dark_oak', 'south' if s < 0 else 'north', 'top'))
    y.fit(0, 5, -15, 'figurehead', style=0)
    y.put(0, 6, -14, *stair('dark_oak', 'south'))
    y.put(0, 6, 14, *stair('dark_oak', 'south'))
    y.put(0, 6, 13, *slab('dark_oak'))
    # Escudos de quatro cores, um sim e um não entre os remos.
    paint = ('crimson', 'bamboo', 'warped', 'birch')
    for i, z in enumerate(range(-7, 8)):
        y.both(4, 0, z, paint[i % 4] + '_trapdoor', facing='east', half='bottom', open=True, powered=False, waterlogged=False)
    for z in (-7, -5, -3, 1, 3, 5):
        y.abreast(3, 1, z, 'sweep')
    y.mast(-1, 12, [dict(y=11, w=9, h=8, winch=(1, 0, 0), brace=(3, 1, 0), sheet=(3, 1, 2), color=0xB3322B)])
    y.flag(0, 13, -1, 'red', [('small_stripes', 'white'), ('triangle_bottom', 'black')])
    y.chest(-1, 0, -9, 'longship_hoard', 'south')
    y.chest(1, 0, -9, 'longship_hoard', kind='barrel')
    y.chest(-2, 0, 7, 'longship_hoard', kind='barrel')
    y.put(2, 0, 7, 'hay_block', axis='z')
    y.put(2, 1, 7, 'brown_carpet')
    y.fit(1, 0, 8, 'ship_bell')
    y.lantern(0, 7, 13, 0, 'south')
    y.keel(-4, -6, -2, 2)
    y.ballast(floor(y, -2), gm=1.1, most=90)
    y.post('captain', 0, 0, -10)
    y.post('marine', 1, 0, -6)
    y.post('marine', -1, 0, -6)
    y.post('marine', 1, 0, 6)
    y.post('marine', -1, 0, 6)
    return y


# ================================================================ escuna corsária
@ship
def schooner():
    """Duas caranguejas, estai e bujarrona num gurupés comprido. Anda contra o vento onde o corsário grande não anda."""
    guns = {(3, -4), (3, 4)}

    def skin(x, h, z):
        return 'dark_oak_planks' if h == -1 and abs(x) > 2 or h < -2 else 'crimson_planks' if h == -2 else 'spruce_planks'
    y = boat('schooner', -14, '0112233333333333333333333322', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, 'dark_oak_planks', gaps=guns)
    for x, z in y.rim():
        if (abs(x), z) not in guns and abs(z + 4) != 1 and abs(z - 4) != 1:
            y.put(x, 1, z, *(('dark_oak_planks',) if z <= -10 or z >= 9 else slab('crimson')))
    for z in (-5, -3, 3, 5):
        y.both(3, 0, z, 'stripped_dark_oak_log', axis='y')
        y.both(3, 1, z, *slab('crimson'))
    for s in (1, -1):
        for z in (-4, 4):
            y.gun(s * 2, z, s)
    # Proa: roda, talha-mar, leão e o gurupés.
    for h in (0, 1):
        y.put(0, h, -14, 'stripped_dark_oak_log', axis='y')
    y.anchor(-12, -15)
    prow(y, (-1, -15), (-2, -14), (-3, -13), (-4, -12))
    y.fit(0, 1, -15, 'figurehead', style=2)
    y.both(1, 2, -13, *slab('dark_oak'))
    tip = y.bowsprit(2, -14, 6)
    y.put(0, 2, -13, 'stripped_dark_oak_log', axis='z')
    tan = 0xE9D9B8
    y.pole(-7, 15, [dict(kind='gaff', y=11, w=5, h=8, winch=(1, 0, -6), sheets=[(2, 0, -1)], color=tan)], shrouds=[(3, 2, -7)])
    y.pole(0, 17, [dict(kind='gaff', y=12, w=9, h=9, winch=(1, 0, 1), sheets=[(-2, 0, 10)], color=tan)], shrouds=[(3, 2, 1)])
    y.put(0, 0, -10, 'stripped_dark_oak_log', axis='y')
    y.put(0, 1, -10, RIG + 'stay', {'id': RIG + 'rig'}, facing='north')
    y.jib(*tip, 'jib', 6, 9, color=0xC43A31, winch=(1, 0, -9))
    y.jib(0, 1, -10, 'staysail', 3, 9, color=tan, winch=(-1, 0, -9))
    y.flag(0, 18, 0, 'black', [('skull', 'white'), ('stripe_bottom', 'red')])
    y.chest(1, 0, 8, 'schooner_booty', 'west')
    y.chest(-1, 0, 8, 'schooner_booty', 'east')
    y.put(-2, 0, 2, 'createbigcannons:powder_charge', axis='y', waterlogged=False, damp=False)
    y.fit(1, 0, 10, 'binnacle')
    y.fit(-2, 0, -2, 'bilge_pump', 'west')
    y.fit(0, 0, 6, 'ship_bell')
    y.both(2, 0, 7, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.lantern(0, 2, 13, 3, 'south')
    y.lantern(3, 2, -9, 2, 'east')
    y.lantern(-3, 2, -9, 1, 'west')
    y.keel(-5, -5, -2, 1, 4)
    y.ballast(floor(y, -3), gm=1.3, most=110)
    y.post('captain', 1, 0, 12)
    y.post('lookout', 0, 0, -11)
    y.post('marine', 2, 0, -10)
    y.post('marine', -2, 0, -10)
    return y


# ================================================================ dhow dos mergulhadores
@ship
def dhow():
    """Duas latinas, popa alta e uma porta na borda por onde os mergulhadores pulam atrás de pérola."""
    def skin(x, h, z):
        return 'acacia_planks' if h == -1 and abs(x) > 2 or h == -3 else 'jungle_planks' if h < -1 else 'birch_planks'
    y = boat('dhow', -10, '012233333333333333332', {-1: 0, -2: 0, -3: 1}, skin, 'acacia_planks', gaps={(3, -1), (3, 1)})
    for x, z in y.rim():
        if z >= 5:
            y.put(x, 1, z, 'jungle_planks')
            y.put(x, 2, z, *slab('acacia'))
        elif z <= -7:
            y.put(x, 1, z, *slab('acacia'))
    y.both(3, 0, -1, *door('jungle', 'west'))
    y.both(3, 0, 1, *door('jungle', 'west'))
    # Bico comprido que avança por cima da água.
    y.put(0, 0, -10, 'stripped_acacia_log', axis='y')
    y.put(0, 1, -10, 'stripped_acacia_log', axis='y')
    y.put(0, 1, -11, 'stripped_acacia_log', axis='z')
    y.put(0, 1, -12, *stair('acacia', 'south', 'top'))
    for z in (-12, -13):
        y.put(0, 2, z, *slab('acacia'))
    y.anchor(-8, -10)
    # Entalhes azuis no espelho da popa.
    y.both(1, 1, 10, 'warped_planks')
    y.put(0, 1, 10, 'blue_stained_glass')
    cream = 0xF2E3BC
    y.pole(-4, 14, [dict(kind='lateen', y=12, w=10, h=9, winch=(1, 0, -3), sheets=[(-2, 0, 3)], color=cream)], shrouds=[(2, 0, -5)])
    y.pole(4, 12, [dict(kind='lateen', y=10, w=6, h=6, winch=(1, 0, 5), sheets=[(1, 0, 9)], color=cream)])
    y.flag(0, 15, -4, 'cyan', [('circle', 'white'), ('stripe_bottom', 'white')])
    # Cestos, esponjas secando e a mesa de abrir ostra.
    y.chest(2, 0, 3, 'pearl_hold', kind='barrel')
    y.chest(2, 0, 4, 'pearl_hold', 'west')
    y.put(-2, 0, 4, 'sponge')
    y.put(2, 0, 5, 'hay_block', axis='z')
    y.put(2, 0, -3, 'crafting_table')
    y.put(2, 1, -3, 'cyan_candle', candles=2, lit=False, waterlogged=False)
    y.put(-2, 0, -3, 'decorated_pot', {'id': MC + 'decorated_pot'}, facing='east', cracked=False, waterlogged=False)
    y.fit(1, 0, 7, 'binnacle')
    y.fit(-2, 0, -6, 'bilge_pump', 'west')
    y.fit(0, 0, 2, 'ship_bell')
    y.lantern(0, 3, 10, 0, 'south')
    y.keel(-4, -3, 0, 3)
    y.ballast(floor(y, -2), gm=1.2, most=80)
    y.post('captain', 1, 0, 2)
    y.post('sailor', 2, 0, -1)
    y.post('sailor', -2, 0, -1)
    y.post('sailor', 2, 0, 1)
    y.post('sailor', -2, 0, 1)
    return y


# ================================================================ galeão do tesouro
@ship
def galleon():
    """O maior de todos: castelos na proa e na popa, três mastros, oito canhões, quatro botes e o ouro na câmara do capitão."""
    guns = {(5, -9), (5, -5), (5, 1), (5, 5)}

    def skin(x, h, z):
        if h == -1:
            return log('stripped_dark_oak_log') if abs(x) > 4 or z < -15 else 'spruce_planks'
        return {-2: 'spruce_planks', -3: 'mangrove_planks'}.get(h, 'dark_oak_planks')
    y = boat('galleon', -20, '01233445555555555555555555555555555554443', {-1: 0, -2: 0, -3: 0, -4: 1, -5: 2, -6: 3}, skin, 'mangrove_planks', gaps=guns, wheel=False,
             run={-1: 0, -2: 0, -3: 3, -4: 4, -5: 5, -6: 6})
    rim = y.rim()
    for x, z in rim:
        if z <= -13:
            y.put(x, 1, z, 'mangrove_planks')
            y.put(x, 3, z, *slab('dark_oak'))
        elif z >= 10:
            y.put(x, 1, z, 'mangrove_planks')
            y.put(x, 2, z, 'stripped_bamboo_block', axis='x' if z == 20 else 'z')
            y.put(x, 4, z, 'dark_oak_planks')
            y.put(x, 5, z, *slab('bamboo'))
        elif (abs(x), z) not in guns:
            y.put(x, 1, z, *slab('dark_oak'))
    for z in (-10, -8, -6, -4, 0, 2, 4, 6):
        y.both(5, 0, z, 'stripped_dark_oak_log', axis='y')
    # Castelo de proa: piso alto, duas portas e uma escada de cada lado.
    for x, z in y.deck:
        if z <= -13:
            y.put(x, 2, z, 'spruce_planks')
        if z >= 10:
            y.put(x, 3, z, 'spruce_planks')
    for x in range(-4, 5):
        for h in (0, 1):
            if abs(x) != 2:
                y.put(x, h, -13, 'mangrove_planks')
        for h in (0, 1, 2):
            if x or h == 2:
                y.put(x, h, 10, 'mangrove_planks')
    y.both(2, 1, 10, 'glass_pane')
    for h in range(0, 3):
        y.both(3, h, -12, 'ladder', facing='south', waterlogged=False)
    for h in range(0, 4):
        y.both(3, h, 9, 'ladder', facing='north', waterlogged=False)
    y.box(-4, 4, 4, 4, 10, 10, 'dark_oak_fence')
    y.clear(3, 4, 10)
    y.clear(-3, 4, 10)
    # Espelho da popa: duas fileiras de janelas, moldura dourada e três lanternas.
    for x in (-2, -1, 0, 1, 2):
        y.put(x, 0, 20, 'orange_stained_glass_pane' if x % 2 else 'stripped_bamboo_block', **({} if x % 2 else {'axis': 'y'}))
        y.put(x, 1, 20, 'orange_stained_glass_pane' if x % 2 else 'stripped_bamboo_block', **({} if x % 2 else {'axis': 'y'}))
        y.put(x, 5, 20, 'dark_oak_planks')
        y.put(x, 6, 20, *slab('bamboo'))
    y.put(0, 5, 20, 'gold_block')
    y.lantern(0, 7, 20, 0, 'south')
    y.put(0, 6, 20, 'dark_oak_planks')
    y.both(3, 5, 20, 'dark_oak_planks')
    for x in (3, -3):
        y.lantern(x, 5, 20, 0, 'south')
    for z in (13, 16):
        y.both(5, 1, z, 'orange_stained_glass_pane')
    # Proa: roda, talha-mar, sereia, beque dos dois lados e o gurupés.
    y.anchor(-11, -21)
    prow(y, (-1, -21), (-2, -20), (-3, -19), (-4, -18))
    for h in (1, 2):
        y.put(0, h, -20, 'stripped_dark_oak_log', axis='y')
    y.put(0, 1, -21, 'stripped_bamboo_block', axis='z')
    y.fit(0, 2, -21, 'figurehead', style=1)
    y.both(1, 2, -20, RIG + 'beakhead', {'id': RIG + 'rig'}, facing='north')
    y.both(1, 2, -21, RIG + 'beakhead', {'id': RIG + 'rig'}, facing='north')
    y.clear(1, 3, -19)
    y.clear(-1, 3, -19)
    tip = y.bowsprit(3, -20, 6)
    y.both(3, 1, -16, RIG + 'hawsehole', axis='x')
    # Três mastros. O do meio tem varredouras, o cesto da gávea e a enxárcia até lá.
    gold, cream = 0xD9A93A, 0xF1E6CC
    y.mast(-16, 20, [dict(y=12, w=9, h=6, winch=(1, 3, -15), brace=(3, 3, -14), sheet=(3, 3, -15), color=gold, stud=2),
                     dict(y=18, w=7, h=5, winch=(-1, 3, -15), brace=(2, 3, -14), sheet=(2, 3, -15), color=cream)], foot=3)
    y.mast(-2, 21, [dict(y=12, w=11, h=8, winch=(1, 0, -1), brace=(5, 1, -3), sheet=(5, 1, -1), color=gold, stud=3),
                    dict(y=19, w=9, h=6, winch=(-1, 0, -1), brace=(4, 0, -3), sheet=(4, 0, -1), color=cream)])
    for h in range(22):
        y.put(0, h, -1, RIG + 'ratlines', facing='north')
    y.fit(0, 22, -2, 'crows_nest')
    y.pole(13, 19, [dict(kind='lateen', y=17, w=9, h=8, winch=(1, 4, 14), sheets=[(-1, 4, 16)], color=cream)], foot=4, shrouds=[(3, 4, 13)])
    y.jib(*tip, 'jib', 7, 11, color=cream)
    y.flag(0, 21, -16, 'yellow', [('cross', 'red'), ('border', 'red')])
    y.flag(0, 20, 13, 'yellow', [('gradient', 'orange'), ('flower', 'red')])
    # Canhões, embornais, defensas, botes e cabeços.
    for s in (1, -1):
        for z in (-9, -5, 1, 5):
            y.gun(s * 4, z, s)
    for z in (-7, 3, 7):
        y.abreast(5, 0, z, 'scupper')
    for z in (-8, 0, 8):
        y.abreast(6, -2, z, 'fender')
    y.davit(5, 1, 3)
    y.davit(5, 1, 8, 'spruce_boat')
    y.both(4, 0, -11, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.both(4, 0, 7, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.fit(-4, 0, -7, 'bilge_pump', 'west')
    y.put(4, 0, -7, 'createbigcannons:powder_charge', axis='y', waterlogged=False, damp=False)
    y.fit(1, 3, -13, 'ship_bell')
    # O timão no castelo de popa, com o eixo descendo pela câmara até o leme.
    y.helm(18, y=4, under=-2, blades=3)
    y.fit(1, 4, 17, 'binnacle')
    # A câmara do capitão.
    y.chest(-3, 0, 17, 'galleon_treasure', 'east')
    y.chest(3, 0, 17, 'galleon_treasure', 'west')
    y.chest(-3, 0, 16, 'galleon_treasure', 'east')
    y.chest(3, 0, 16, 'galleon_treasure', 'west')
    y.both(2, 0, 18, 'gold_block')
    y.both(2, 1, 18, 'yellow_carpet')
    y.put(-2, 0, 13, 'cartography_table')
    y.put(-2, 1, 13, 'yellow_candle', candles=3, lit=False, waterlogged=False)
    for z in (12, 13, 14, 15):
        y.put(0, 0, z, 'red_carpet')
    for x, z in ((-2, -15), (2, -15), (-2, -16), (2, -16)):
        y.chest(x, 0, z, 'galleon_hold', kind='barrel')
    y.chest(3, 0, -14, 'galleon_hold', 'west')
    y.chest(-3, 0, -14, 'galleon_hold', 'east')
    # Duas anteparas no porão: um rombo não alaga o navio inteiro, e o casco comprido continua fechado para o mod.
    for c in y.hold:
        if c[2] in (-7, 7):
            y.put(*c, 'spruce_planks')
    y.keel(-7, -10, -6, -2, 2, 6)
    y.ballast(floor(y, -5), gm=1.6, most=220, deepest=-1.6)
    y.post('captain', -1, 4, 17)
    y.post('marine', 3, 3, -17)
    y.post('marine', -3, 3, -17)
    y.post('marine', 3, 4, 12)
    y.post('marine', -3, 4, 12)
    return y


# ================================================================ rebocador
@ship
def tug():
    """Curto, largo e teimoso: bomba, defensas em volta toda e dois cabeços na popa para puxar quem não anda sozinho."""
    def skin(x, h, z):
        return 'dark_oak_planks' if h < -2 else 'mangrove_planks' if h == -2 else 'spruce_planks' if abs(x) < 3 else 'dark_oak_planks'
    y = boat('tug', -8, '1223333333333333', {-1: 0, -2: 0, -3: 0, -4: 1}, skin, 'mangrove_planks', run={-1: 0, -2: 3, -3: 3, -4: 3})
    for x, z in y.rim():
        y.put(x, 1, z, *(('mangrove_planks',) if z <= -6 else slab('bamboo')))
    y.put(0, 2, -8, *slab('bamboo'))
    # Casa do leme amarela com janelas em volta.
    for z in (3, 7):
        for h in (0, 1, 2):
            y.both(2, h, z, 'stripped_birch_log', axis='y')
    for z in (4, 5, 6):
        y.both(2, 0, z, 'bamboo_planks')
        y.both(2, 1, z, 'glass_pane')
        y.both(2, 2, z, 'bamboo_planks')
    for x in range(-2, 3):
        for z in range(3, 8):
            y.put(x, 3, z, *slab('mangrove'))
    y.both(1, 2, 3, 'bamboo_planks')
    y.put(0, 2, 3, *slab('bamboo', 'top'))
    y.put(0, 3, 5, 'mangrove_planks')
    y.put(0, 4, 5, 'mangrove_planks')
    y.lantern(0, 4, 5, 0, 'south')
    y.both(2, 4, 4, *lamp('soul_lantern'))
    y.pole(-3, 10, [dict(kind='lug', y=8, w=5, h=5, winch=(1, 0, -2), sheets=[(2, 0, 1)], color=0xD98A2B)])
    y.flag(0, 11, -3, 'orange', [('stripe_middle', 'black'), ('stripe_top', 'white')])
    for z in (-1, 1):
        y.abreast(3, 1, z, 'sweep')
    # Cabos, cabeços, bomba e as defensas de corda.
    y.fit(2, 0, 1, 'bilge_pump', 'east')
    y.both(1, 0, -6, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.put(0, 1, 7, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    for z in (-4, -1, 2, 5):
        y.abreast(4, -1, z, 'fender')
    for x in (-1, 0, 1):
        y.fit(x, 0, -9, 'fender')
    y.chest(-2, 0, 1, 'tug_locker', kind='barrel')
    y.put(-2, 0, -1, 'crafting_table')
    y.put(2, 0, -5, 'hay_block', axis='z')
    y.fit(-1, 0, -4, 'ship_bell')
    y.keel(-5, -4, -2, 0)
    y.ballast(floor(y, -3), gm=1.2, most=70)
    y.post('captain', 1, 0, -3)
    y.post('sailor', -1, 0, 0)
    return y


# ================================================================ proa da regata
@ship
def racer():
    """Dois cascos finos, um estrado no meio e a garra de caranguejo. Quando o vento vem de lado, ninguém pega."""
    y = Yard('racer')
    for s in (1, -1):
        for z in range(-8, 9):
            end = abs(z) == 8
            y.put(s * 4, -1, z, *(stair('bamboo', 'south' if z < 0 else 'north', 'top') if end else ('bamboo_planks',)))
            if abs(z) < 7:
                y.put(s * 4, -2, z, *(stair('mangrove', 'south' if z < 0 else 'north', 'top') if abs(z) == 6 else log('stripped_mangrove_log')))
            y.put(s * 4, 0, z, *(('mangrove_planks',) if abs(z) > 6 else slab('mangrove')))
        for z, h in ((-9, 0), (-9, 1), (9, 0), (9, 1)):
            y.put(s * 4, h, z, *(stair('mangrove', 'south' if z < 0 else 'north', 'top') if h == 0 else slab('mangrove')))
    # O estrado e as travessas.
    for z in range(-4, 7):
        for x in range(-3, 4):
            y.put(x, -1, z, *slab('bamboo' if (x + z) % 2 else 'birch', 'top'))
    for z in (-6,):
        for x in range(-3, 4):
            y.put(x, -1, z, 'stripped_mangrove_log', axis='x')
    for z in (-5,):
        y.put(0, -1, z, 'stripped_mangrove_log', axis='z')
    y.pole(-3, 12, [dict(kind='claw', y=9, w=9, h=7, winch=(1, 0, -2), sheets=[(3, 0, 5)], color=0xFF7A2F)], shrouds=[(3, 0, -4)])
    y.flag(0, 13, -3, 'white', [('small_stripes', 'orange'), ('triangle_bottom', 'black')])
    y.helm(5, under=-1, blades=2)
    y.chest(2, 0, 2, 'racer_bag', kind='barrel')
    y.put(-2, 0, 2, 'orange_carpet')
    y.lantern(4, 1, -8, 2, 'east')
    y.lantern(-4, 1, -8, 1, 'west')
    y.fit(1, 0, 4, 'binnacle')
    y.post('captain', 1, 0, 1)
    y.post('marine', 2, 0, 0)
    y.post('marine', -2, 0, 0)
    return y


# ================================================================ veleiro do lobo do mar
@ship
def solo():
    """Um mastro alto, uma bermuda, uma bujarrona e uma pessoa só, que deixa a bitácula no leme e vai mexer no pano."""
    def skin(x, h, z):
        return 'birch_planks' if h == -2 else 'warped_planks' if h == -1 and abs(x) > 2 or h < -2 else 'jungle_planks'
    y = boat('solo', -8, '01122233333333322', {-1: 0, -2: 0, -3: 1}, skin, 'birch_planks')
    for x, z in y.rim():
        if z <= -6:
            y.put(x, 1, z, *slab('warped'))
    prow(y, (-1, -9), (0, -9))
    tip = y.bowsprit(1, -8, 4)
    # Gaiúta baixa com vigias.
    for z in (0, 1):
        for x in (-1, 0, 1):
            y.put(x, 0, z, 'warped_planks' if x or z == 0 else 'barrel', None if x or z == 0 else {'id': MC + 'barrel', 'LootTable': RIG + 'chests/solo_locker'},
                  **({} if x or z == 0 else {'facing': 'south', 'open': False}))
            y.put(x, 1, z, *slab('birch'))
    y.pole(-2, 14, [dict(kind='bermuda', y=12, w=7, h=9, winch=(1, 0, -1), sheets=[(-1, 0, 5)], color=0xFBFBF6)], shrouds=[(1, 0, -3)])
    y.jib(*tip, 'jib', 7, 10, color=0x2C6FA8, winch=(1, 0, -4))
    y.put(0, 15, -2, RIG + 'wind_chicken', {'id': RIG + 'rig'}, facing='north')
    y.flag(0, 1, 8, 'light_blue', [('stripe_bottom', 'blue'), ('circle', 'yellow')])
    y.fit(1, 0, 6, 'binnacle')
    y.fit(-2, 0, 2, 'bilge_pump', 'west')
    y.put(2, 0, 2, 'red_carpet')
    y.put(-1, 0, -5, 'potted_cactus')
    y.lantern(3, 1, -2, 2, 'east')
    y.lantern(-3, 1, -2, 1, 'west')
    y.lantern(1, 1, 8, 3, 'south')
    y.keel(-4, -3, 0, 2)
    y.ballast(floor(y, -2), gm=1.2, most=60)
    y.post('lookout', 2, 0, 2)
    return y


# ================================================================ barca-farol
@ship
def lightship():
    """Vermelha e branca, ancorada onde o mar engana. Uma torre com a luz, o sino e sopa quente para quem chega."""
    def skin(x, h, z):
        return 'mangrove_planks' if h != -1 or abs(x) > 3 and z % 8 not in (0, 1, 2) else 'birch_planks' if abs(x) > 3 else 'spruce_planks'
    y = boat('lightship', -10, '0123344444444444444433', {-1: 0, -2: 0, -3: 1, -4: 2}, skin, lambda x, z: 'birch_planks' if z % 8 in (0, 1, 2) else 'mangrove_planks')
    for x, z in y.rim():
        y.put(x, 1, z, *(('mangrove_planks',) if z <= -7 else slab('birch')))
    y.put(0, 2, -10, *slab('birch'))
    y.anchor(-8, -10)
    # A torre: quatro pernas, a gaiola da luz e um telhado pequeno.
    for z in (-4, -2):
        for h in range(0, 11):
            y.both(1, h, z, *(log('stripped_mangrove_log', 'y') if h % 4 == 0 else ('spruce_fence',)))
    for h in (3, 7):
        y.put(0, h, -4, 'spruce_fence')
        y.put(0, h, -2, 'spruce_fence')
        y.both(1, h, -3, 'spruce_fence')
    for x in range(-2, 3):
        for z in range(-5, 0):
            if (x, 10, z) not in y.blocks:
                y.put(x, 10, z, *slab('birch'))
    y.put(0, 11, -3, 'stripped_birch_log', axis='y')
    y.put(0, 11, -2, 'birch_fence')
    y.put(0, 12, -2, 'birch_fence')
    y.fit(0, 12, -3, 'ship_lantern', 'north', style=3, on=False)
    for x, z in ((1, -4), (1, -2)):
        for h in (11, 12):
            y.both(x, h, z, 'birch_fence')
    for x in range(-1, 2):
        for z in range(-4, -1):
            y.put(x, 13, z, *slab('mangrove'))
    y.put(0, 14, -3, 'lightning_rod', facing='up', powered=False, waterlogged=False)
    # Mastro da popa com a espicha, que se recolhe inteira quando ela fica parada.
    y.pole(3, 11, [dict(kind='sprit', y=9, w=6, h=6, winch=(1, 0, 4), sheets=[(-2, 0, 9)], color=0xF4F0E4)], shrouds=[(3, 0, 3)])
    y.flag(0, 12, 3, 'red', [('stripe_center', 'white'), ('border', 'white')])
    # Cozinha a bordo.
    y.put(3, 0, 6, 'smoker', {'id': MC + 'smoker'}, facing='west', lit=False)
    y.chest(3, 0, 7, 'lightship_store', kind='barrel')
    y.put(3, 1, 7, 'potted_red_mushroom')
    y.put(-3, 0, 6, 'crafting_table')
    y.put(-3, 1, 6, 'white_candle', candles=3, lit=False, waterlogged=False)
    y.put(-3, 0, 7, 'cauldron')
    y.chest(-3, 0, 0, 'lightship_store', 'east')
    y.fit(2, 0, 0, 'ship_bell')
    y.fit(1, 0, 8, 'binnacle')
    y.fit(3, 0, -1, 'bilge_pump', 'east')
    y.both(3, 0, -6, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    y.both(3, 0, 9, RIG + 'bollard', {'id': RIG + 'rig'}, facing='north')
    for z in (-5, 0, 5):
        y.abreast(5, -1, z, 'fender')
    y.keel(-5, -4, -1, 2, 4)
    y.ballast(floor(y, -3), gm=1.4, most=130)
    y.post('captain', 1, 0, 5)
    y.post('lookout', 0, 0, -6)
    return y


if __name__ == '__main__':
    main(FLEET)
