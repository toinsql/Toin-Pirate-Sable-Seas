"""Estaleiro dos navios pequenos: ajuda a desenhar um casco, armar o mastro, ligar o leme e conferir se ele boia.

Cada navio é um arquivo desta pasta que monta um Yard e chama finish(). Coordenadas iguais às do corsário:
x para boreste, z para a popa (a proa olha para o norte) e y=0 é onde se pisa.
    python3 tools/ships/frota.py                 grava todos e mostra massa, calado, GM e caimento
    python3 tools/ships/frota.py skiff --preview x.png
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbt  # noqa: E402

DATA_VERSION = 3955
MC, RIG, CBC, CREATE = 'minecraft:', 'sableseas:', 'createbigcannons:', 'create:'
SWAP = {'east': 'west', 'west': 'east', 'left': 'right', 'right': 'left'}
PROFILE = nbt.Bytes([16] * 17)

# Massas do Sable, com as peças do mod. O resto pesa 1.
KNOWN = {'mast': .28, 'mast_base': .28, 'mast_band': .35, 'yard': .24, 'cleat': .15, 'pulley': .18, 'sail_winch': .45, 'keel': 1.5,
         'ratlines': .09, 'wind_chicken': .2, 'rudder': .4, 'campfire': 1, 'soul_campfire': 1, 'mast_hoop': .18, 'stay': .2, 'bowsprit': .35, 'beakhead': .3,
         'cutwater': .5, 'figurehead': .5, 'ram': 1.5, 'bilge_pump': .5, 'fender': .15, 'ship_bell': .4, 'crows_nest': .3, 'binnacle': .3, 'bollard': .3, 'davit': .5,
         'ship_lantern': .2, 'sweep': .3, 'scupper': 1, 'hawsehole': 1}
FAINT = ('slab', 'stairs', 'fence', 'door', 'pane', 'lantern', 'ladder', 'wool', 'carpet', 'leaves', 'candle', 'chain', 'iron_bars', 'flower_pot',
         'end_rod', 'lightning_rod', 'sail')
LIGHT = ('planks', 'log', '_wood', 'stem', 'hyphae', 'chest', 'barrel', 'shaft', 'bamboo_block', 'mosaic', 'seat', 'note_block', 'jukebox', 'lectern', 'loom',
         'crafting_table', 'cartography_table', 'fletching_table', 'bookshelf', 'composter', 'smithing_table', 'beehive', 'hyphae')
STONE = ('stone', 'andesite', 'cobble', 'blackstone', 'basalt', 'deepslate')
METAL = ('iron_block', 'gold_block', 'coal_block', 'lapis_block', 'emerald_block')
NOTHING = ('banner', 'cobweb', 'tripwire', 'torch', 'potted', 'button', 'sign', 'head', 'skull', 'rail', 'azalea')
THIN = ('fence', 'pane', 'lantern', 'cleat', 'mast', 'yard', 'pulley', 'ratlines', 'ladder', 'chain', 'bars', 'carpet', 'candle', 'trapdoor', 'door', 'rod',
        'pot', 'rudder', 'keel', 'wheel', 'winch', 'campfire', 'bell', 'chicken', 'stay', 'bowsprit', 'beakhead', 'pump', 'fender', 'crows_nest', 'binnacle',
        'bollard', 'davit', 'sweep', 'figurehead') + NOTHING

# Velas de proa a popa: o corte que a bancada grava e os quatro cantos, com as mesmas contas de ForeAft.java. s corre para a popa, y sobe.
FORE = ('gaff', 'bermuda', 'lateen', 'lug', 'junk', 'sprit', 'claw', 'jib', 'staysail')


def corners(kind, w, h, rake=0):
    return {
        'gaff': ((.32, -.1), (.32 + .52 * w, .56 * w), (.32, .35 - h), (w, .35 - h)),
        'bermuda': ((.3, -.05), (.55, 0), (.3, .35 - h), (w, .4 - h)),
        'lateen': ((-.42 * w, -.62 * h), (.42 * w, .62 * h), (-.42 * w, -.62 * h), (.58 * w, .45 - h)),
        'lug': ((-.24 * w, -.09 * w), (.66 * w, .25 * w), (-.2 * w, .4 - h), (.8 * w, .4 - h)),
        'junk': ((-.2 * w, -.02 * w), (.62 * w, .32 * w), (-.2 * w, .4 - h), (.8 * w, .45 - h)),
        'sprit': ((.3, -.1), (.86 * w, .34 * w), (.3, .5 - h), (w, .8 - h)),
        'claw': ((-.12 * w, .5 - h), (.3 * w, .32 * h), (-.12 * w, .5 - h), (.88 * w, -.42 * h)),
        'jib': ((rake * h, h), (rake * h, h), (.25 * rake + .1, .25), (w, .65)),
        'staysail': ((rake * h * .62, h * .62), (rake * h + .12 * w, h * .94), (.25 * rake + .1, .3), (w, .45)),
    }[kind]


def cloth(kind, w, h, rake=0, angle=0, n=12):
    """Pontos do pano no mundo do navio, contados do meio do bloco que segura a vela. angle leva a retranca para bombordo."""
    a, b, c, d = corners(kind, w, h, rake)
    t = math.radians(angle)
    for j in range(n + 1):
        for i in range(n + 1):
            u, v = i / n, j / n
            ls, ly = a[0] + (c[0] - a[0]) * v, a[1] + (c[1] - a[1]) * v
            rs, ry = b[0] + (d[0] - b[0]) * v, b[1] + (d[1] - b[1]) * v
            s, y = ls + (rs - ls) * u, ly + (ry - ly) * u
            if kind in ('jib', 'staysail'):
                # Gira em volta do estai, que se inclina para a popa.
                foot = rake * y
                yield -(s - foot) * math.sin(t), y, foot + (s - foot) * math.cos(t)
            else:
                yield -s * math.sin(t), y, s * math.cos(t)


def mass_of(name):
    s = name.split(':')[1]
    if s in KNOWN:
        return KNOWN[s]
    if s.endswith('_wool') or any(k in s for k in NOTHING):
        return .25 if s.endswith('_wool') else 0
    for keys, m in ((FAINT, .25), (LIGHT, .5), (METAL, 4), (STONE, 2)):
        if any(k in s for k in keys):
            return m
    return 1


def bulk_of(name):
    """Quanto de um bloco de água a peça desloca."""
    s = name.split(':')[1]
    if any(k in s for k in THIN):
        return .25 if 'fence' in s or 'trapdoor' in s else 0
    return .5 if 'slab' in s else .75 if 'stairs' in s else 1


def as_long(x, y, z):
    return nbt.Long(((x & 0x3FFFFFF) << 38) | ((z & 0x3FFFFFF) << 12) | (y & 0xFFF))


class State(dict):
    """Propriedades de um bloco, para vir junto do nome sem se passar por NBT."""


class Yard:
    def __init__(self, name):
        self.name, self.blocks, self.data, self.glue, self.posts, self.marks = name, {}, {}, [], [], {}
        self.hull, self.hold, self.deck = set(), set(), set()
        self.sails, self.order = [], 0

    # ------------------------------------------------------------ peças
    def put(self, x, y, z, name, tag=None, **props):
        if ':' not in name:
            name = MC + name
        if isinstance(tag, State):
            props, tag = {**tag, **props}, None
        self.blocks[x, y, z] = (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))
        self.data.pop((x, y, z), None)
        if tag is not None:
            self.data[x, y, z] = tag

    def both(self, x, y, z, name, tag=None, **props):
        """O mesmo nos dois bordos, espelhado."""
        if isinstance(tag, State):
            props, tag = {**tag, **props}, None
        self.put(x, y, z, name, tag, **props)
        if x:
            self.put(-x, y, z, name, tag, **{k: SWAP.get(v, v) for k, v in props.items()})

    def clear(self, x, y, z):
        self.blocks.pop((x, y, z), None)
        self.data.pop((x, y, z), None)

    @staticmethod
    def plan(z, digits):
        """Meia boca de cada baliza, da proa para a popa, um algarismo por bloco."""
        return {z + i: int(d) for i, d in enumerate(digits)}

    def box(self, x0, x1, y0, y1, z0, z1, name, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.put(x, y, z, name, **props)

    def art(self, y, z, rows, **legend):
        """Uma camada desenhada em texto: linhas da proa para a popa, coluna do meio em x=0. Ponto e espaço ficam vazios."""
        rows = [r.strip() for r in rows.strip().split('\n')]
        for i, row in enumerate(rows):
            mid = len(row) // 2
            for j, c in enumerate(row):
                if c in '. ':
                    continue
                spec = legend[c]
                name, props = (spec, {}) if isinstance(spec, str) else (spec[0], spec[1])
                # O lado de bombordo se escreve como o de boreste.
                if j < mid:
                    props = {k: SWAP.get(v, v) for k, v in props.items()}
                self.put(j - mid, y, z + i, name, **props)

    # ------------------------------------------------------------ casco decidido por números
    def loft(self, breadth, tuck, rake=None, run=None, skin=None):
        """breadth: {z: meia boca no convés}. tuck: {y: quanto cada fiada afina}. rake e run afinam proa e popa por fiada."""
        rake, run = rake or {}, run or {}
        zs = sorted(breadth)
        bow, stern = zs[0], zs[-1]

        def half(y, z):
            if z < bow + rake.get(y, 0) or z > stern - run.get(y, 0):
                return -1
            # Fiadas de baixo repetem a entrada da proa, deslocada.
            ahead = z - rake.get(y, 0)
            return min(breadth[z], breadth.get(ahead, breadth[z])) - tuck[y]
        hull = {(x, y, z) for y in tuck for z in zs for x in range(-half(y, z), half(y, z) + 1)}
        sides = ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0))
        top = max(tuck)
        hold = {c for c in hull if c[1] < top and all((c[0] + a, c[1] + b, c[2] + d) in hull for a, b, d in sides)}
        for x, y, z in hull - hold:
            name = skin(x, y, z) if callable(skin) else skin[y]
            if isinstance(name, str):
                self.put(x, y, z, name)
            else:
                self.put(x, y, z, name[0], **name[1])
        self.hull, self.hold = hull, hold
        self.deck = {(x, z) for x, y, z in hull if y == top}
        return hull

    def edge(self, x, z, cells=None):
        cells = cells or self.deck
        return any((x + a, z + b) not in cells for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))

    def rim(self, cells=None):
        cells = cells or self.deck
        return sorted(c for c in cells if self.edge(c[0], c[1], cells))

    # ------------------------------------------------------------ governo
    def helm(self, z, y=0, blades=2, under=None, x=0):
        """Timão no convés, eixo até o rolamento e as pás do leme embaixo dele."""
        under = -1 if under is None else under
        self.put(x, y, z, RIG + 'deck_wheel', facing='south', on_floor=True)
        for h in range(under + 1, y):
            solid = any((x + a, h, z + b) in self.blocks for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            self.put(x, h, z, CREATE + ('andesite_encased_shaft' if solid else 'shaft'), axis='y', **({} if solid else {'waterlogged': False}))
        self.put(x, under, z, CREATE + 'mechanical_bearing', {'ScrollValue': 1}, facing='down')
        for h in range(under - blades, under):
            self.put(x, h, z, RIG + 'rudder', {}, facing='north')
        self.glue.append([[x, under - blades, z], [x, under - 1, z]])
        self.marks['helm'] = (x, y, z)

    def anchor(self, z, bow, y=0):
        """Cabrestante em cima do cotovelo e o cabo saindo pela proa, acima da linha d'água para não furar o casco."""
        self.put(0, y + 1, z, RIG + 'anchor', {'id': RIG + 'anchor'})
        self.put(0, y, z, RIG + 'cable_guide_elbow', facing='north', half='top', axis='y', connected_first=False, connected_second=True)
        # A última guia fica um bloco pra fora, senão o cabo e a âncora encostam no casco.
        for at in range(bow - 1, z):
            self.put(0, y, at, RIG + 'cable_guide', axis='z', facing='north', half='top', connected_first=at >= bow, connected_second=True)

    def bell(self, x, y, z, facing='north'):
        self.put(x, y, z, 'bell', {'id': MC + 'bell'}, attachment='floor', facing=facing, powered=False)

    def candle(self, x, y, z, color='', n=3):
        """Apagada: quem acende é a tripulação, quando escurece."""
        self.put(x, y, z, (color + '_' if color else '') + 'candle', candles=n, lit=False, waterlogged=False)

    def keel(self, y, *zs):
        for z in zs:
            self.rig(0, y, z, 'keel')

    # ------------------------------------------------------------ mastros
    def rig(self, x, y, z, kind, **tag):
        self.put(x, y, z, RIG + kind, tag, facing='north')
        return x, y, z

    def line(self, at, kind, end, arm=1, sheet=False, guides=()):
        x, y, z = at
        self.rig(x, y, z, kind, RouteFacing=2, Line=as_long(end[0] - x, end[1] - y, end[2] - z),
                 Fairleads=nbt.Longs([as_long(g[0] - x, g[1] - y, g[2] - z) for g in guides]),
                 Paid=0., Tension=nbt.Float(0), Strain=0, Arm=arm, Clew=nbt.Byte(sheet), Haul=2)

    def mast(self, z, high, yards, foot=0, x=0, color=0xF3E7CE, fabric=1):
        """yards: de baixo para cima, dicionários com y, w, h, winch, brace e sheet. brace e sheet são espelhados."""
        bands = [s['y'] for s in yards]
        for y in range(foot, high + 1):
            self.put(x, y, z, RIG + ('mast_base' if y == foot else 'mast_band' if y in bands else 'mast'), {} if y in bands else None, facing='north')
        for i, s in enumerate(yards):
            y, w, h = s['y'], s['w'], s['h']
            for c in range(-(w // 2), w // 2 + 1):
                self.rig(x + c, y, z - 1, 'yard')
            self.rig(x, y, z - 1, 'yard', Hung=nbt.Byte(1), ReverseMount=nbt.Byte(0), HungAt=nbt.Long(1 + i), Measured=nbt.Byte(1), Cut=0, Profile=PROFILE,
                     Width=w, Height=h, Color=s.get('color', color), Fabric=fabric, Damage=0, Tear=0x8080, Angle=0, TrimTarget=0, Opening=60, Target=60,
                     Pressure=nbt.Float(0), Stud=s.get('stud', 0), StudOpen=0)
            side = s.get('side', 1 if i == 0 else -1)
            block = self.rig(x + side, y, z, 'pulley')
            hub = (x, y, z - 1)
            self.line(s['winch'], 'sail_winch', hub, guides=[block])
            for d in (-1, 1):
                bx, by, bz = s['brace']
                self.line((x + d * bx, by, bz), 'cleat', hub, arm=-d)
                lead = []
                if i and s.get('lead', True):
                    lead = [self.rig(x + d * (yards[i - 1]['w'] // 2 + 1), bands[i - 1], z - 1, 'pulley')]
                sx, sy, sz = s['sheet']
                self.line((x + d * sx, sy, sz), 'cleat', hub, arm=-d, sheet=True, guides=lead)
        return bands

    # ------------------------------------------------------------ velas de proa a popa
    def _sail(self, x, y, z, block, kind, w, h, color, fabric, rake, order, **props):
        self.put(x, y, z, RIG + block, {'id': RIG + 'rig', 'Hung': nbt.Byte(1), 'ReverseMount': nbt.Byte(0), 'HungAt': nbt.Long(order), 'Measured': nbt.Byte(0),
                 'Cut': 5 + FORE.index(kind), 'Profile': PROFILE, 'Width': w, 'Height': h, 'Color': color, 'Fabric': fabric, 'Damage': 0, 'Tear': 0x8080, 'Angle': 12,
                 'TrimTarget': 45, 'Sheeted': nbt.Byte(0), 'Rake': nbt.Float(rake), 'Opening': 60, 'Target': 60, 'Pressure': nbt.Float(0)}, facing='north', **props)
        self.sails.append(((x, y, z), kind, w, h, rake, color))

    def pole(self, z, high, sails=(), foot=0, x=0, color=0xF3E7CE, fabric=1, shrouds=()):
        """Mastro com aros. sails: kind, y do aro, w, h, winch e sheets, que são os cunhos das escotas. shrouds: cunhos dos brandais."""
        hoops = {s['y'] for s in sails}
        band = max(hoops) + 1 if hoops and max(hoops) < high else high
        for y in range(foot, high + 1):
            kind = 'mast_base' if y == foot else 'mast_band' if y == band and shrouds else 'mast'
            self.put(x, y, z, RIG + kind, {'id': RIG + 'rig'} if kind == 'mast_band' else None, facing='north')
        for s in sails:
            self.order += 1
            self._sail(x, s['y'], z, 'mast_hoop', s['kind'], s['w'], s['h'], s.get('color', color), fabric, 0, self.order)
            hub = (x, s['y'], z)
            self.line(s['winch'], 'sail_winch', hub)
            for at in s.get('sheets', ()):
                self.line(at, 'cleat', hub)
        for bx, by, bz in shrouds:
            for d in (-1, 1):
                self.line((x + d * bx, by, bz), 'cleat', (x, band, z))
        return band

    def rake(self, x, y, z):
        """Quanto o estai que sai daqui se inclina até o topo do primeiro mastro atrás, como em RigFit.stay."""
        for i in range(1, 21):
            for top in range(28, 2, -1):
                if self.blocks.get((x, y + top, z + i), ('',))[0] in (RIG + 'mast', RIG + 'mast_base', RIG + 'mast_band', RIG + 'mast_hoop'):
                    return i / top, i, top
        raise ValueError('sem mastro atrás do estai em %s' % self.name)

    def jib(self, x, y, z, kind, w, h, color=0xF3E7CE, winch=None, fabric=1):
        """Vela num estai ou na ponta do gurupés. Chame depois de levantar os mastros. Sem guincho, quem comanda é o beque."""
        rake, run, rise = self.rake(x, y, z)
        assert h <= rise - 1 and w <= (run * 4 // 3 if kind == 'jib' else run), (self.name, 'a vela de proa pede no máximo', run * 4 // 3, rise - 1)
        self.order += 1
        name, props = self.blocks.get((x, y, z), (RIG + 'stay', ()))
        self._sail(x, y, z, name.split(':')[1], kind, w, h, color, fabric, rake, self.order, **{k: v for k, v in props if k != 'facing'})
        if winch:
            self.line(winch, 'sail_winch', (x, y, z))

    def bowsprit(self, y, z, length, x=0):
        """Do convés para a frente. Devolve a ponta, onde vai a bujarrona."""
        for i in range(length):
            self.put(x, y, z - i, RIG + 'bowsprit', {'id': RIG + 'rig'}, facing='north', on=i == length - 1)
        return x, y, z - length + 1

    # ------------------------------------------------------------ peças de proa e de convés
    def fit(self, x, y, z, kind, facing='north', **props):
        quiet = ('cutwater', 'ram', 'fender')
        self.put(x, y, z, RIG + kind, None if kind in quiet else {'id': RIG + 'rig'}, facing=facing, **props)

    def lantern(self, x, y, z, glass=0, facing='north'):
        """Pendurada pelo suporte na face de fora do casco, na altura desse ponto ou logo embaixo."""
        dx, dz = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}[facing]
        for h in range(y, y - 7, -1):
            ends = [k for k in range(16) if (x + dx * k, h, z + dz * k) in self.blocks]
            k = ends[-1] if ends else 0
            wall = self.blocks.get((x + dx * k, h, z + dz * k), ('',))[0]
            if wall.endswith(('planks', '_log', '_wood', '_wool', 'gold_block', 'bamboo_block', 'stained_glass')):
                self.fit(x + dx * (k + 1), h, z + dz * (k + 1), 'ship_lantern', facing, style=glass, on=False)
                return
        raise ValueError(f'{self.name}: sem parede para a lanterna em {x} {y} {z}')

    def abreast(self, x, y, z, kind, **props):
        """Nos dois bordos, virado para fora."""
        self.fit(x, y, z, kind, 'east', **props)
        self.fit(-x, y, z, kind, 'west', **props)

    def davit(self, x, y, z, boat='oak_boat'):
        for s in (1, -1):
            self.put(s * x, y, z, RIG + 'davit', {'id': RIG + 'rig', 'Stowed': {'id': MC + boat, 'count': 1}}, facing='east' if s > 0 else 'west')

    def adrift(self):
        """Lanternas de navio sem madeira atrás do suporte."""
        back = {'north': (0, 1), 'south': (0, -1), 'east': (-1, 0), 'west': (1, 0)}
        out = []
        for (x, y, z), block in self.blocks.items():
            if block[0].endswith('ship_lantern'):
                facing = dict(block[1])['facing']
                dx, dz = back[facing]
                name = self.blocks.get((x + dx, y, z + dz), ('',))[0]
                if not name or any(k in name for k in NOTHING + ('slab', 'sail', 'cleat', 'winch', 'rope')):
                    out.append(((x, y, z), facing, name))
        return out

    def clash(self):
        """Blocos sólidos no caminho das velas de proa a popa, com a retranca no meio e aberta para os dois lados."""
        hit = {}
        for (x, y, z), kind, w, h, rake, _ in self.sails:
            for angle in (0, 25, -25, 50, -50):
                for a, b, c in cloth(kind, w, h, rake, angle):
                    p = math.floor(x + .5 + a), math.floor(y + .5 + b), math.floor(z + .5 + c)
                    name = self.blocks.get(p, ('',))[0]
                    if name and p != (x, y, z) and not any(k in name for k in NOTHING + ('mast', 'yard', 'ratlines', 'lantern', 'candle', 'pot', 'pulley', 'cleat', 'winch', 'bowsprit', 'crows_nest')):
                        hit.setdefault(kind, set()).add((p, angle))
        return {k: sorted(v) for k, v in hit.items()}

    def flag(self, x, y, z, color, patterns=(), rotation=8):
        self.put(x, y, z, color + '_banner', {'id': MC + 'banner', 'patterns': [{'pattern': MC + p, 'color': c} for p, c in patterns]}, rotation=rotation)

    def chest(self, x, y, z, loot, facing='north', kind='chest'):
        tag = {'id': MC + kind}
        if loot:
            tag['LootTable'] = RIG + 'chests/' + loot
        if kind == 'chest':
            self.put(x, y, z, 'chest', tag, facing=facing, type='single', waterlogged=False)
        else:
            self.put(x, y, z, 'barrel', tag, facing=facing if facing in ('up', 'down') else 'up', open=False)

    def gun(self, x, z, side, y=0, barrels=2):
        """Canhão de través. x é a carreta, side 1 para boreste e -1 para bombordo."""
        face, back = ('east', 'west') if side > 0 else ('west', 'east')
        tag = {'Facing': face, 'Welds': []}
        self.put(x, y, z, CBC + 'cannon_carriage', facing=face, saddled=False)
        self.put(x - side, y + 1, z, CBC + 'cast_iron_cannon_end', {**tag, 'Facing': back, 'Connections': [face]}, facing=back)
        self.put(x, y + 1, z, CBC + 'cast_iron_cannon_chamber', {**tag, 'Connections': [back, face]}, facing=face)
        for i in range(1, barrels + 1):
            self.put(x + side * i, y + 1, z, CBC + 'cast_iron_cannon_barrel', {**tag, 'Connections': [back, face] if i < barrels else [back]}, facing=face)

    def bow_gun(self, x, z, y=0, barrels=2):
        tag = {'Facing': 'north', 'Welds': []}
        self.put(x, y, z, CBC + 'cannon_carriage', facing='north', saddled=False)
        self.put(x, y + 1, z + 1, CBC + 'cast_iron_cannon_end', {**tag, 'Facing': 'south', 'Connections': ['north']}, facing='south')
        self.put(x, y + 1, z, CBC + 'cast_iron_cannon_chamber', {**tag, 'Connections': ['south', 'north']}, facing='north')
        for i in range(1, barrels + 1):
            self.put(x, y + 1, z - i, CBC + 'cast_iron_cannon_barrel', {**tag, 'Connections': ['south', 'north'] if i < barrels else ['south']}, facing='north')

    def post(self, role, x, y, z):
        self.posts.append((role, (x, y, z)))

    # ------------------------------------------------------------ flutuação
    def inside(self):
        """O mesmo critério do HullInteriorMap: chão embaixo e parede em pelo menos seis das oito direções."""
        solid = {c for c, (n, _) in self.blocks.items() if bulk_of(n) >= .5}
        lo = [min(c[i] for c in self.blocks) for i in range(3)]
        hi = [max(c[i] for c in self.blocks) for i in range(3)]
        found = set()
        for x in range(lo[0], hi[0] + 1):
            for z in range(lo[2], hi[2] + 1):
                floor = False
                for y in range(lo[1], hi[1] + 1):
                    if (x, y, z) in solid:
                        floor = True
                        continue
                    if not floor:
                        continue
                    hits = 0
                    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                        for s in range(1, 33):
                            c = (x + a * s, y, z + b * s)
                            if not (lo[0] <= c[0] <= hi[0] and lo[2] <= c[2] <= hi[2]):
                                break
                            if c in solid:
                                hits += 1
                                break
                    if hits >= 6:
                        found.add((x, y, z))
        return found

    def afloat(self, air):
        """Conta rápida, sem inclinar: massa, centro de massa, linha d'água, centro de carena e GM pelos planos de flutuação."""
        return self.settle(*self.weigh(), self.layers(air))

    def weigh(self):
        m, g = 0, [0, 0, 0]
        for c, (n, _) in self.blocks.items():
            w = mass_of(n)
            m += w
            for i in range(3):
                g[i] += w * (c[i] + .5)
        return m, g

    def layers(self, air):
        """Volume, momentos e inércia de cada fiada, de baixo para cima."""
        cells = {(x, y, z): bulk_of(n) for (x, y, z), (n, _) in self.blocks.items() if bulk_of(n) > 0}
        for c in air:
            cells.setdefault(c, 1)
        rows = {}
        for (x, y, z), v in cells.items():
            r = rows.setdefault(y, [0] * 5)
            for i, k in enumerate((1, x + .5, z + .5, (x + .5) ** 2 + 1 / 12, (z + .5) ** 2 + 1 / 12)):
                r[i] += v * k
        return sorted(rows.items())

    @staticmethod
    def settle(m, moment, layers):
        g = [v / m for v in moment]
        left, b, kb = m, [0, 0], 0
        for y, (v, sx, sz, xx, zz) in layers:
            share = min(1, left / v)
            b[0] += sx * share
            b[1] += sz * share
            kb += v * share * (y + share / 2)
            left -= v * share
            if left <= 1e-9:
                gm = kb / m + (xx - sx * sx / v) / m - g[1]
                gml = kb / m + (zz - sz * sz / v) / m - g[1]
                return m, g, y + share, [k / m for k in b], kb / m, gm, gml
        return m, g, 99, [g[0], g[2]], g[1], -9, 0

    def ballast(self, cells, gm=1.1, most=60, deepest=-.35, stones=('cobblestone', 'andesite', 'cobblestone', 'stone', 'mossy_cobblestone')):
        """Põe pedra no fundo, uma de cada lado, até o casco ficar firme e nivelado. deepest é a linha d'água que não pode passar."""
        air = self.inside()
        free = [c for c in cells if c in self.blocks and self.blocks[c][0].endswith('planks') or c in self.hold and c not in self.blocks]
        used = 0

        def score(state):
            m, g, line, b, kb, now, gml = state
            return abs(math.degrees((g[2] - b[1]) / max(.1, gml))) + 14 * max(0, gm - now) + 30 * max(0, line - deepest) + .4 * abs(g[0] - b[0])
        # Trocar tábua por pedra não muda a forma: só a massa e onde ela está.
        layers, (m, moment) = self.layers(air | set(free)), self.weigh()

        def swap(pair):
            weight, at = m, list(moment)
            for p in pair:
                w = mass_of(MC + 'cobblestone') - (mass_of(self.blocks[p][0]) if p in self.blocks else 0)
                weight += w
                for i in range(3):
                    at[i] += w * (p[i] + .5)
            return weight, at
        best = score(self.settle(m, moment, layers))
        while used < most and best > .25:
            pick = None
            for c in free:
                if c[0] < 0:
                    continue
                pair = {c, (-c[0], c[1], c[2])}
                now = score(self.settle(*swap(pair), layers))
                if now < best - .01 and (pick is None or now < pick[0]):
                    pick = now, pair
            if not pick:
                break
            best = pick[0]
            m, moment = swap(pick[1])
            for p in pick[1]:
                self.put(*p, stones[(p[0] * 7 + p[1] * 2 + p[2] * 3) % len(stones)])
                free.remove(p) if p in free else None
                used += 1
        return used

    def survey(self):
        """Massa, linha d'água, GM, caimento e borda livre em água parada, e o braço que endireita o casco adernado."""
        air = self.inside()
        m, g, line, b, kb, gm, gml = self.afloat(air)
        wet = [(x + .5, y + .5, bulk_of(n)) for (x, y, z), (n, _) in self.blocks.items() if bulk_of(n) > 0] + [(x + .5, y + .5, 1) for x, y, z in air if (x, y, z) not in self.blocks]
        arms = []
        for deg in (10, 20, 30, 45, 60, 80):
            s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
            tilted = [(w[0] * s + w[1] * c, w[0] * c - w[1] * s, w[2]) for w in wet]
            lo, hi = -40., 40.
            for _ in range(40):
                mid = (lo + hi) / 2
                if sum(w[2] * min(1, max(0, mid - w[0] + .5)) for w in tilted) < m:
                    lo = mid
                else:
                    hi = mid
            share = [(w[2] * min(1, max(0, mid - w[0] + .5)), w[1]) for w in tilted]
            arms.append((deg, round(g[0] * c - g[1] * s - sum(a * x for a, x in share) / max(.1, sum(a for a, _ in share)), 2)))
        opening = [y + 1 for x, y, z in air if (x, y + 1, z) not in air and (x, y + 1, z) not in self.blocks]
        return {'massa': m, 'g': g, 'linha': line, 'reserva': sum(w[2] for w in wet) / m, 'gm': gm, 'caimento': math.degrees((g[2] - b[1]) / max(.1, gml)), 'banda': math.degrees((g[0] - b[0]) / max(.1, gm)),
                'braços': arms, 'borda': (min(opening) if opening else max(c[1] for c in self.blocks)) - line, 'ar': len(air)}

    # ------------------------------------------------------------ entrega
    def corner(self):
        return [min(c[i] for c in self.blocks) for i in range(3)]

    def finish(self, path):
        lo = self.corner()
        size = [max(c[i] for c in self.blocks) - lo[i] + 1 for i in range(3)]
        ids = {RIG + k: RIG + 'rig' for k in ('yard', 'cleat', 'sail_winch', 'pulley', 'mast_band', 'wind_chicken', 'keel', 'rudder')}
        ids.update({CBC + 'cast_iron_cannon_end': CBC + 'cannon_end', CREATE + 'mechanical_bearing': CREATE + 'mechanical_bearing'})
        palette, index, cells = [], {}, []
        for pos in sorted(self.blocks, key=lambda c: (c[1], c[2], c[0])):
            state = self.blocks[pos]
            if state not in index:
                index[state] = len(palette)
                palette.append({'Name': state[0], **({'Properties': dict(state[1])} if state[1] else {})})
            cell = {'state': index[state], 'pos': [pos[i] - lo[i] for i in range(3)]}
            if pos in self.data:
                tag = dict(self.data[pos])
                if 'id' not in tag and state[0] in ids:
                    tag['id'] = ids[state[0]]
                cell['nbt'] = tag
            cells.append(cell)
        nbt.write(path, {'DataVersion': DATA_VERSION, 'size': size, 'palette': palette, 'blocks': cells, 'entities': []})
        return size

    def local(self, p):
        lo = self.corner()
        return [p[i] - lo[i] for i in range(3)]
