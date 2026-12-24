#!/usr/bin/env python3
"""Liga um pacote de shaders no perfil mais leve dele.  shader-profile.py <pacote.zip> <pasta do jogo>"""
import re, shutil, sys, zipfile
from pathlib import Path

pack, game = Path(sys.argv[1]), Path(sys.argv[2])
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
packs, config = game / 'shaderpacks', game / 'config'
packs.mkdir(parents=True, exist_ok=True); config.mkdir(parents=True, exist_ok=True)
shutil.copy(pack, packs / pack.name)
chosen = options(first) if first else {}
(packs / f'{pack.name}.txt').write_text(''.join(f'{k}={v}\n' for k, v in chosen.items()))
(config / 'iris.properties').write_text(f'enableShaders=true\nshaderPack={pack.name}\ndisableUpdateMessage=true\n')
print(f'pacote {pack.name}: perfil {first}, {len(chosen)} opcoes, perfis {list(profiles)}')
