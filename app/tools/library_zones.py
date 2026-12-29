"""Refresh the offline library lighting reference points from a local IANA tzdb installation."""
from pathlib import Path
import re
import sys


def degrees(dms):
    digits = dms[1:]
    n = 2 if len(digits) in (4, 6) else 3
    value = int(digits[:n]) + int(digits[n:n+2]) / 60 + int(digits[n+2:] or 0) / 3600
    return -value if dms[0] == '-' else value


def generate(root):
    lines = (root / 'tzdata.zi').read_text().splitlines()
    print('# IANA tzdb', lines[0].split()[-1], 'zone.tab reference points and aliases (public domain)')
    print('# https://www.iana.org/time-zones | Regenerate with app/tools/library_zones.py')
    coords = {}
    for row in (root / 'zone.tab').read_text().splitlines():
        if row.startswith('#') or not row:
            continue
        _, point, name, *_ = row.split()
        lat, lon = re.fullmatch(r'([+-]\d+)([+-]\d+)', point).groups()
        coords[name] = f'{degrees(lat):.2f} {degrees(lon):.2f}'
    for line in lines:
        if line.startswith('L '):
            _, name, alias = line.split()
            if name in coords:
                coords.setdefault(alias, coords[name])
    for name in sorted(coords):
        print(name, coords[name])


if __name__ == '__main__':
    generate(Path(sys.argv[1] if len(sys.argv) > 1 else '/usr/share/zoneinfo'))
