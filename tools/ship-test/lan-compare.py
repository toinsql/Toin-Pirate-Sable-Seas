#!/usr/bin/env python3
"""Compara o que o dono do mundo e o convidado viram no mesmo tick.  lan-compare.py <pasta com Host.log e Guest.log>"""
import re, statistics, sys
from pathlib import Path

line = re.compile(r'REDE (dono|convidado) t=(\d+) (\w{8}) pos (\S+) (\S+) (\S+) prumo (\S+) agua (\S+) onda (\S+)')
def read(name):
    out = {}
    for m in line.finditer(Path(sys.argv[1], name).read_text(errors='replace')): out[int(m[2]), m[3]] = tuple(map(float, m.groups()[3:]))
    return out
host, guest = read('Host.log'), read('Guest.log')
both = sorted(host.keys() & guest.keys())
print(f'{len(host)} leituras do dono, {len(guest)} do convidado, {len(both)} no mesmo tick')
for ship in sorted({k[1] for k in both}):
    rows = [(host[k], guest[k]) for k in both if k[1] == ship]
    flat = [((a[0]-b[0])**2+(a[2]-b[2])**2)**.5 for a, b in rows]
    show = lambda name, v: f'{name} {statistics.median(v):.2f} (pior {max(v):.2f})'
    print(ship, len(rows), show('distancia', flat), show('altura', [abs(a[1]-b[1]) for a, b in rows]), show('prumo', [abs(a[3]-b[3]) for a, b in rows]),
          show('agua', [abs(a[4]-b[4]) for a, b in rows]), show('onda', [abs(a[5]-b[5]) for a, b in rows]), f'agua do dono ate {max(a[4] for a, _ in rows):.1f}')
