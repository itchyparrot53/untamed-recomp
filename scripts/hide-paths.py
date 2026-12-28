"""Writes neutral text of the same length over this project's folder name in a program: hide-paths.py <file>"""
import sys
from pathlib import Path

root = str(Path(__file__).resolve().parent.parent)
file = Path(sys.argv[1])
data = file.read_bytes()
count = 0
for name in {root, root.replace('\\', '/'), root.replace('\\', '\\\\')}:
    old = name.encode()
    count += data.count(old)
    data = data.replace(old, b'/' + b'b' * (len(old) - 1))
file.write_bytes(data)
print(f'{count} folder names replaced')
