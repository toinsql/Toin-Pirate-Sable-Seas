"""Everything around the giants that is data: loot, item models, tags, recipes and both languages.
Run from the repository root: python3 tools/giants/assets.py"""
import json, os

RES = 'src/main/resources'
A = f'{RES}/assets/sableseas'
D = f'{RES}/data/sableseas'
# Own namespace for words and sounds: the game merges every namespace, so the mod's big files stay untouched.
OWN = f'{RES}/assets/sableseas_giants'


def put(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write('\n')


# name: (pt, en, loot) loot: extra meat drops, bone drops, prize drops as (item, min, max[, chance])
S = 'sableseas:'
BEASTS = {
    'boiuna': ('Boiúna', 'Boiúna', dict(meat=[('minecraft:slime_ball', 0, 1)], prize=[(S + 'boiuna_lantern', 1, 1), ('minecraft:emerald', 3, 8)], secret=[(S + 'norato_ring', 1, 1)])),
    'tamarutaca': ('Tamarutaca-Trovão', 'Thunder Mantis', dict(meat=[('minecraft:prismarine_shard', 0, 2)], prize=[(S + 'thunder_club', 1, 1), ('minecraft:prismarine_crystals', 6, 14)])),
    'baleia': ('Baleia-Catedral', 'Cathedral Whale', dict(meat=[(S + 'blubber', 0, 2)], prize=[(S + 'ambergris', 1, 3)])),
}

ITEMS = {
    'giant_meat': ('Carne de gigante', 'Giant meat'),
    'giant_steak': ('Bife de gigante', 'Giant steak'),
    'giant_bone': ('Osso de gigante', 'Giant bone'),
    'carving_knife': ('Facão de carnear', 'Carving knife'),
}

WORDS = {
    'commands.sableseas.giant.spawned': ('%s a %s blocos', '%s, %s blocks away'),
    'commands.sableseas.giant.unknown': ('Não existe gigante chamado %s', 'No giant is called %s'),
    'commands.sableseas.giant.no_water': ('Falta mar fundo por aqui', 'The sea is too shallow around here'),
    'commands.sableseas.giant.none': ('Nenhum gigante carregado', 'No giant is loaded'),
    'commands.sableseas.giant.act': ('%s agora faz o ato %s', '%s now does act %s'),
    'commands.sableseas.giant.fell': ('%s tombou', '%s was felled'),
    'commands.sableseas.giant.remove': ('%s sumiu', '%s is gone'),
    'commands.sableseas.giant.info': ('%s: vida %s de %s, ato %s, fase %s, a %s blocos, em %s', '%s: health %s of %s, act %s, phase %s, %s blocks away, at %s'),
    'commands.sableseas.giant.cost': ('%s corpos no mar, colisão e cascos custam %s µs por tick', '%s bodies at sea, footing and hulls cost %s µs per tick'),
    'message.sableseas.boiuna.free': ('O leite quebra o encanto. A pele de cobra fica no mar, e o que morava nela vai embora livre.', 'The milk breaks the spell. The snake\'s skin stays in the sea, and what lived in it leaves free.'),
}


def drops(rows):
    pools = []
    for r in rows:
        e = {'type': 'minecraft:item', 'name': r[0], 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': r[1], 'max': r[2]}}]}
        p = {'rolls': 1, 'entries': [e]}
        if len(r) > 3:
            p['conditions'] = [{'condition': 'minecraft:random_chance', 'chance': r[3]}]
        pools.append(p)
    return {'type': 'minecraft:chest', 'pools': pools}


def main():
    pt, en = {}, {}
    for name, (p, e, loot) in BEASTS.items():
        pt[f'entity.sableseas.{name}'], en[f'entity.sableseas.{name}'] = p, e
        put(f'{D}/loot_table/giants/{name}_meat.json', drops([(S + 'giant_meat', 1, 3)] + loot.get('meat', [])))
        put(f'{D}/loot_table/giants/{name}_bone.json', drops([(S + 'giant_bone', 1, 2), ('minecraft:bone', 1, 3)] + loot.get('bone', [])))
        for k in ('prize', 'secret'):
            if k in loot:
                put(f'{D}/loot_table/giants/{name}_{k}.json', drops(loot[k]))
    for k, (p, e) in ITEMS.items():
        pt[f'item.sableseas.{k}'], en[f'item.sableseas.{k}'] = p, e
        put(f'{A}/models/item/{k}.json', {'parent': 'minecraft:item/' + ('handheld' if k in ('carving_knife',) else 'generated'), 'textures': {'layer0': f'sableseas:item/{k}'}})
    for k, (p, e) in WORDS.items():
        pt[k], en[k] = p, e
    put(f'{OWN}/lang/pt_br.json', pt)
    put(f'{OWN}/lang/en_us.json', en)
    put(f'{D}/tags/item/carving_knives.json', {'values': [S + 'carving_knife']})


main()
