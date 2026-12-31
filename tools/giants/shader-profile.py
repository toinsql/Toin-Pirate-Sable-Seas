#!/usr/bin/env python3
"""Baixa um pacote de shaders do Modrinth e liga no perfil mais leve dele.  shader-profile.py <slug> <pasta do jogo>"""
import hashlib, json, re, sys, urllib.request, zipfile
from pathlib import Path

def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'sable-seas-tests'}), timeout=60) as r: return r.read()

slug, game = sys.argv[1], Path(sys.argv[2])
versions = json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version?game_versions=%5B%221.21.1%22%5D'))
file = next(f for v in versions if 'iris' in v['loaders'] for f in v['files'] if f['primary'])
pack = game / 'shaderpacks' / (slug + '.zip')
pack.parent.mkdir(parents=True, exist_ok=True)
pack.write_bytes(get(file['url']))
assert hashlib.sha512(pack.read_bytes()).hexdigest() == file['hashes']['sha512'], 'pacote veio diferente'
with zipfile.ZipFile(pack) as z:
    name = next(n for n in z.namelist() if re.search(r'(^|/)shaders/shaders\.properties$', n))
    text = re.sub(r'\\\r?\n\s*', ' ', z.read(name).decode('utf-8', 'replace'))
profiles = {m[1]: m[2].split() for m in re.finditer(r'^\s*profile\.([\w-]+)\s*=(.*)$', text, re.M)}

def options(which, seen=()):
    out = {}
    for token in profiles.get(which, ()):
        if token.startswith('profile.') and token[8:] not in seen: out.update(options(token[8:], (*seen, which)))
        elif 'program.' in token or token.startswith('profile.'): continue
        elif m := re.fullmatch(r'([\w.]+)[=:](.+)', token): out[m[1]] = m[2]
        elif token.startswith('!'): out[token[1:]] = 'false'
        else: out[token] = 'true'
    return out

first = next(iter(profiles), None)
config = game / 'config'
config.mkdir(parents=True, exist_ok=True)
chosen = options(first) if first else {}
if slug == 'lLqFfGNs': chosen['SH_SKYLIGHT'] = 'false'  # Mesa shared-memory limit
if slug == 'kappa-shader': chosen['ResolutionScale'] = '1.0'  # Depth-tested overlays need a full-size depth buffer.
(pack.parent / f'{pack.name}.txt').write_text(''.join(f'{k}={v}\n' for k, v in chosen.items()))
(config / 'iris.properties').write_text(f'enableShaders=true\nshaderPack={pack.name}\ndisableUpdateMessage=true\n')
print(f'pacote {pack.name}: perfil {first}, {len(chosen)} opcoes, perfis {list(profiles)}')
