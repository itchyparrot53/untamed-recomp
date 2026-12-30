"""Helpers for the release workflow.
    release.py version       print the version, which is written in VERSION and nowhere else
    release.py check <tag>   fail unless the tag and the changelog match it
    release.py notes         print the release notes"""
import re, sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent
version = (root / 'VERSION').read_text(encoding='utf-8').strip()
if not re.fullmatch(r'\d+\.\d\d?\.\d\d?', version): sys.exit(f'VERSION must look like 1.2.3, not {version}')
parts = re.split(r'^## ', (root / 'CHANGELOG.md').read_text(encoding='utf-8'), flags=re.M)
mine = next((p for p in parts if p.split()[:1] == [version]), None) or sys.exit(f'CHANGELOG.md has no "## {version}" section')
command = sys.argv[1] if len(sys.argv) > 1 else sys.exit(__doc__)
if command == 'version': print(version)
elif command == 'check':
    if sys.argv[2] != f'v{version}': sys.exit(f'the tag is {sys.argv[2]}, but VERSION says {version}')
    print(f'{version} it is')
elif command == 'notes':
    print(mine.split('\n', 1)[1].strip() + '''

## Which file do I need?

`Untamed.apk`. It needs Android 13 or newer and a Snapdragon with Adreno 7xx graphics. You can play with a controller or with buttons on the screen.

**There is no game in it.** You also need your own MX vs. ATV Untamed disc, as an `.iso` file. The app builds the game from it on your device.

`SHA256SUMS.txt` lets you check that a download is complete. `THIRD-PARTY-LICENSES.txt` lists the open source software inside.''')
else: sys.exit(__doc__)
