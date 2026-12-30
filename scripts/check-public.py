"""Stops at what must never be in the public repository: game files, code made from the game, keys and passwords, and
anything large or unreadable that nobody has looked at. GitHub runs it for every change."""
import hashlib, re, subprocess, sys
from pathlib import Path

# The font Saira, exactly as Google Fonts gives it out, and two small cuts of it for the website.
FONTS = {'android/res/font/saira.ttf': '9d050fc5a01c85f74c4257c207d50b55d1e40c37308c642f974a2c5003231dde',
         'android/res/font/saira_italic.ttf': '965972c2543b72948aedb55fae36e23175661d0f9d2d8d7f14a1009e466912f8',
         'site/assets/fonts/saira.woff2': '94cd9e4c85964bfd6b8eab30871f8b5b8cd063771feae72f4d8b8485bfc56488',
         'site/assets/fonts/saira-heavy.woff2': '02adfe5ea0130b299bfc47ebc2f2ab80baf97c8503a212b05e71fd7dbb481eca'}
PICTURES = {'.webp': b'RIFF', '.png': b'\x89PNG', '.gif': b'GIF8'}
# The launcher's own pictures and clicks, made by us. By name, so that nothing else can slip in beside them.
LAUNCHER = {*(f'android/res/drawable-nodpi/{n}.webp' for n in ('dusk', 'dusk_off', 'dusk_full', 'dusk_bare', 'dusk_page', 'dust', 'grit', 'loading_1', 'loading_2', 'loading_3', 'loading_4')),
            'android/res/raw/tick.wav', 'android/res/raw/press.wav'}
GAME = {'.iso', '.xex', '.xexp', '.xiso', '.god', '.pe', '.so', '.apk', '.o', '.dll', '.exe', '.keystore', '.jks', '.p12'}


def problems(folder):
    files = [f for f in subprocess.run(['git', '-C', str(folder), 'ls-files'], check=True, capture_output=True, text=True).stdout.split('\n') if f]
    bad = []
    for f in files:
        data = (Path(folder) / f).read_bytes(); kind = Path(f).suffix.lower()
        if hashlib.sha256(data).hexdigest() == FONTS.get(f): continue
        if kind in GAME or data[:4] in (b'XEX1', b'XEX2'): bad.append(f'{f}: may not be here'); continue
        if f.startswith(('docs/', 'site/assets/')) and kind in PICTURES and data.startswith(PICTURES[kind]) and len(data) < 5_000_000: continue
        # The race on the website, recorded by us.
        if f == 'site/assets/race.mp4' and data[4:8] == b'ftyp' and len(data) < 20_000_000: continue
        if f in LAUNCHER and data[:4] == b'RIFF' and data[8:12] in (b'WEBP', b'WAVE') and len(data) < 400_000: continue
        if len(data) > 600_000 or b'\0' in data[:4096]: bad.append(f'{f}: large or not text')
        text = data.decode('utf-8', 'ignore')
        if re.search(r'^\s*(DEFINE_REX_FUNC|REX_FUNC)\(sub_8', text, re.M): bad.append(f'{f}: has game code')
        if re.search(r'[\w.]+@(gmail|outlook|hotmail|icloud)\.', text): bad.append(f'{f}: has a mail address')
        if re.search(r'(pass:(?!file)|storepass )\w', text): bad.append(f'{f}: has a password')
        if 'PRIVATE KEY-----' in text and f != 'scripts/check-public.py': bad.append(f'{f}: has a private key')
    return files, bad


if __name__ == '__main__':
    files, bad = problems(Path(__file__).resolve().parent.parent)
    if bad: sys.exit('\n'.join(bad))
    print(len(files), 'files, no game files, keys or passwords')
