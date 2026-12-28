"""Takes the game's program out of your disc image, which is only read: get-program.py <image.iso>
Writes port/assets/default.xex, which the build translates. It is yours alone: git ignores it, do not share it."""
import hashlib, struct, sys
from pathlib import Path

SECTOR = 2048
RIGHT = '966cfb0ca25816b10f639db7695b1bf98d95434faab95c0c2c56ead4dc279327'
out = Path(__file__).resolve().parent.parent / 'port/assets/default.xex'
with open(sys.argv[1], 'rb') as disc:
    def read(at, size): disc.seek(at); return disc.read(size)
    base = next((b for b in (0, 0xFB20, 0x20600, 0x2080000, 0xFD90000) if read(b + 32 * SECTOR, 20) == b'MICROSOFT*XBOX*MEDIA'), None)
    if base is None: sys.exit('this is not an Xbox 360 disc image')
    sector, size = struct.unpack('<II', read(base + 32 * SECTOR + 20, 8)); table = read(base + sector * SECTOR, size)
    todo, seen, program = [0], set(), None
    while todo:
        at = todo.pop() * 4
        if at in seen or at + 14 > len(table): continue
        seen.add(at); left, right, start, length, _, n = struct.unpack_from('<HHIIBB', table, at)
        if left == 0xFFFF: continue
        if table[at + 14:at + 14 + n].lower() == b'default.xex': program = read(base + start * SECTOR, length)
        todo += [x for x in (left, right) if x]
if program is None: sys.exit('there is no default.xex on this disc')
if hashlib.sha256(program).hexdigest() != RIGHT: sys.exit('this is another game, or another version of MX vs. ATV Untamed than the one this project knows')
out.parent.mkdir(parents=True, exist_ok=True); out.write_bytes(program); print('the right disc: wrote', out.relative_to(out.parents[2]))
