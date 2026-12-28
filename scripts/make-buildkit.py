"""Makes the build kit: what the app needs besides the player's disc to build the game's code on the device.

    python scripts/make-buildkit.py [--abi arm64-v8a] [--check]        after build-android.ps1, from the build shell

The kit (port/out/buildkit-<abi>/kit.zip and kit.json) has the headers that the recompiled code includes, the objects of
our own sources, the start files and libraries of the link, the recompiler's settings, and the command lines of the PC
build with other paths. It holds nothing of the game. --check plays the device: it builds the game with nothing but the
kit and default.xex, with the NDK's compiler, and compares the result with the PC build's.
"""
import argparse, concurrent.futures as cf, hashlib, json, os, re, shutil, subprocess, sys, time, zipfile
from pathlib import Path

ap = argparse.ArgumentParser(); ap.add_argument('--abi', default='arm64-v8a'); ap.add_argument('--check', action='store_true')
opt = ap.parse_args()
root = Path(__file__).resolve().parent.parent
port = root / 'port'
build = port / 'out' / ('android' if opt.abi == 'arm64-v8a' else f'android-{opt.abi}')
out = port / 'out' / f'buildkit-{opt.abi}'; kit = out / 'kit'
ndk = root / 'tools/android/sdk/ndk/29.0.14206865/toolchains/llvm/prebuilt/windows-x86_64'
llvm = root / 'tools/llvm' / opt.abi
cpu = {'arm64-v8a': 'aarch64', 'x86_64': 'x86_64'}[opt.abi]
clang = str(ndk / 'bin/clang++.exe')
host_tool = str(next((p for p in (root / 'tools/rexglue-sdk/out/install/win-amd64/bin/rexglue.exe', root / 'tools/rexglue-android/out/win-amd64/Release/rexglue.exe') if p.exists()), ''))
norm = lambda p: str(p).replace('\\', '/')
ninja = shutil.which('ninja') or sys.exit('run this from the build shell (scripts/dev-env.ps1)')


def split(command):
    """The words of a command line by Windows' own rules."""
    import ctypes
    from ctypes import wintypes
    f = ctypes.windll.shell32.CommandLineToArgvW; f.restype = ctypes.POINTER(wintypes.LPWSTR); f.argtypes = [wintypes.LPCWSTR, ctypes.POINTER(ctypes.c_int)]
    n = ctypes.c_int(); words = f('x ' + command, ctypes.byref(n))
    return [words[k] for k in range(1, n.value)]


def commands(target):
    text = subprocess.run([ninja, '-t', 'commands', '-s', target], cwd=build, capture_output=True, text=True, check=True).stdout
    lines = text.strip().split('\n')
    # A link runs inside cmd.exe, between other commands.
    wrapped = [re.search(r'/C "(.*)"\s*$', line) for line in lines]
    return [split(next(c for c in w[1].split(' && ') if 'clang' in c) if w else line) for line, w in zip(lines, wrapped)]


# The compile of one file of the game, less what names this PC's files.
first = commands('CMakeFiles/untamed_recompiled.dir/generated/default/untamed_recomp.0.cpp.o')[-1]
flags, includes, i = [], [], 1
while i < len(first):
    a = first[i]
    if a == '-Xclang' and first[i + 1] in ('-include-pch', '-include'):
        i += 4; continue
    if a in ('-o', '-c', '-MT', '-MF'):
        i += 2; continue
    if a.startswith('-I') or a == '-isystem':
        includes.append(norm(a[2:] if a.startswith('-I') else first[i + 1])); i += 1 if a.startswith('-I') else 2; continue
    if a in ('-MD', '-Winvalid-pch') or a.startswith(('--sysroot', '-ffile-prefix-map')) or a == '-g':
        i += 1; continue
    flags.append(a); i += 1
target = next(f for f in flags if f.startswith('--target='))

shutil.rmtree(out, ignore_errors=True); kit.mkdir(parents=True)
work = {norm(port): '{W}', norm(port / 'src'): '{W}/src', norm(port / 'generated/default'): '{W}/generated/default'}
folders = {}
for n, d in enumerate(includes):
    # A folder inside another one stays inside it.
    over = next((o for o in includes if d.startswith(o + '/') and o not in work), None)
    folders[d] = work.get(d) or (f'{{K}}/include/{includes.index(over)}' + d[len(over):] if over else f'{{K}}/include/{n}')

# The headers in use, as the compiler names them.
probe = out / 'probe.cpp'
probe.write_text(''.join(f'#include "{norm(port)}/generated/default/{n}"\n' for n in
                         ('untamed_pch.h', 'untamed_recomp.0.cpp', 'untamed_init.cpp', 'untamed_register.cpp')))
sysroot, resource = norm(ndk / 'sysroot'), norm(next((ndk / 'lib/clang').iterdir()))
text = subprocess.run([clang, *flags, *(f'-I{d}' for d in includes), '-M', '-MG', str(probe)], capture_output=True, text=True, check=True).stdout
headers = {norm(os.path.normpath(h.replace('\\ ', ' '))) for h in re.findall(r'(?:[^\s\\]|\\ |\\(?=[^\s]))+', text.split(':', 1)[1])}
copied = 0
for h in sorted(headers):
    if h.startswith(norm(port / 'generated')) or h == norm(probe):
        continue
    if h.startswith(resource + '/'):
        continue
    if h.startswith(sysroot + '/'):
        to = kit / 'sysroot' / h[len(sysroot) + 1:]
    else:
        d = max((d for d in folders if h.startswith(d + '/')), key=len, default=None)
        if d is None: sys.exit(f'a header from nowhere: {h}')
        if folders[d].startswith('{W}'): continue  # our sources, below
        to = kit / folders[d][4:] / h[len(d) + 1:]
    to.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(h, to); copied += 1
# The compiler's own headers belong to the compiler that runs on the device.
own = next((llvm / 'lib/clang').iterdir(), None) if (llvm / 'lib/clang').exists() else Path(resource)
other = re.compile(r'^(amx|avx|sse|altivec|hlsl|cuda|opencl|riscv|wasm|hexagon|hvx|vec|s390|ppc|nvptx|msa|lasx|lsx|larch|amdgpu|openmp|ptrauth_|xmm|x86|__clang_cuda|__clang_hip|gpu|nvptx|spirv|arm_mve|arm_cde|arm_cmse)' if cpu == 'aarch64' else
                   r'^(altivec|hlsl|cuda|opencl|riscv|wasm|hexagon|hvx|s390|ppc|nvptx|msa|lasx|lsx|larch|amdgpu|openmp|arm|__clang_cuda|__clang_hip|gpu|spirv)')
for h in (own / 'include').rglob('*'):
    rel = h.relative_to(own / 'include')
    if h.is_file() and not other.match(norm(rel)):
        to = kit / 'clang/include' / rel; to.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(h, to)

# The recompiler reads our sources to see which functions they replace.
shutil.copytree(port / 'src', kit / 'port/src'); shutil.copyfile(port / 'untamed_manifest.toml', kit / 'port/untamed_manifest.toml')

# The link, as the NDK's compiler would start the linker.
link = commands('libuntamed.so')[-1]
rsp = next((a[1:] for a in link if a.startswith('@')), None)
if rsp:  # ninja writes it only while it links
    text = (build / 'build.ninja').read_text(encoding='utf-8'); at = text.index('\nbuild libuntamed.so:'); block = text[at:text.index('\n\n', at)]
    inputs = [a.replace('$:', ':') for a in re.split(r'\s+', block.split('\n')[1].split('Release ', 1)[1].split(' | ')[0]) if a]
    libs = split(re.search(r'LINK_LIBRARIES = (.*)', block)[1])
    k = link.index('@' + rsp); link[k:k + 1] = inputs + [a for a in libs if a not in inputs]
link = [a for a in link if not a.startswith('--dependency-file') and a != '-Xlinker' and not a.startswith('--sysroot')]
objects = [a for a in link if a.endswith('.o')]
(out / 'PLACE.o').write_bytes(b'')  # the compiler leaves out a file that is not there
text = subprocess.run([clang, '-###', *[a for a in link[1:] if a not in objects], str(out / 'PLACE.o')], cwd=build, capture_output=True, text=True).stderr
line = [l for l in text.split('\n') if 'ld.lld' in l or 'ld.exe' in l][-1]
args = [a.replace('\\\\', '/').replace('\\"', '"') for a in re.findall(r'"((?:[^"\\]|\\.)*)"', line)][1:]
(kit / 'host').mkdir(); (kit / 'lib').mkdir()
ours = [o for o in objects if 'untamed_recompiled' not in o]
for o in ours: shutil.copyfile(build / o, kit / 'host' / Path(o).name)
search = [a[2:] for a in args if a.startswith('-L')]
final, seen, skip = [], set(), False
for n, a in enumerate(args):
    if skip: skip = False; continue
    name = a.rsplit('/', 1)[-1]
    if a == '-o': skip = True; continue
    if a.startswith('-L') or a.startswith('--sysroot') or a.startswith('--dependency-file'): continue
    if a.endswith('PLACE.o'): final += ['{OBJECTS}']; continue
    if name.startswith('librex') and name.endswith('.so') or name == 'libSDL3.so':
        # What the PC's linker leaves out as not needed is not asked for.
        if name not in seen and 'null' not in name: final.append('{N}/' + name)
        seen.add(name); continue
    if re.search(r'\.(o|a)$', a) and '/' in a:
        if name not in seen: shutil.copyfile(a, kit / 'lib' / name); final.append('{K}/lib/' + name)
        seen.add(name); continue
    if a.startswith('-l') and a != '-lc++':
        names = [a[3:]] if a.startswith('-l:') else [f'lib{a[2:]}.so', f'lib{a[2:]}.a']
        hit = next((p for d in search for p in (Path(d) / n for n in names) if p.exists()), None) or sys.exit(f'no library for {a}')
        shutil.copyfile(hit, kit / 'lib' / hit.name)
    if a == '-lc++': a = '{N}/libc++_shared.so'
    final.append(a)

(out / 'PLACE.o').unlink()
if final.count('{OBJECTS}') != 1: sys.exit('the link has no place for the objects')

info = {
    'abi': opt.abi, 'sources': 'generated/default', 'library': 'libuntamed.so',
    'compile': [*flags, '--sysroot={K}/sysroot', '-resource-dir', '{K}/clang', *(x for d in includes for x in ('-I', folders[d])), '-w'],
    'link': ['-L{K}/lib', *final, '-o', '{OUT}'],
    'host': ['{K}/host/' + Path(o).name for o in ours],
}
for p in kit.rglob('*'):
    if p.is_file() and 'KIT_TEST' not in os.environ and (os.environ['USERNAME'].encode() in p.read_bytes()): sys.exit(f"this PC's folder names are in {p}")
files = sorted(p for p in kit.rglob('*') if p.is_file())
digest = hashlib.sha256(json.dumps(info, sort_keys=True).encode())
for p in files: digest.update(norm(p.relative_to(kit)).encode()); digest.update(p.read_bytes())
info['id'] = digest.hexdigest()[:16]
(out / 'kit.json').write_text(json.dumps(info, indent=1))
with zipfile.ZipFile(out / 'kit.zip', 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for p in files:
        e = zipfile.ZipInfo(norm(p.relative_to(kit)), (2026, 1, 1, 0, 0, 0)); e.compress_type = zipfile.ZIP_DEFLATED; z.writestr(e, p.read_bytes())
print(f"kit {info['id']}: {len(files)} files, {copied} headers, zip {(out / 'kit.zip').stat().st_size / 1e6:.1f} MB")
print('link:', ' '.join(info['link']))
probe.unlink()

if opt.check:
    w = out / 'check'; shutil.rmtree(w, ignore_errors=True); shutil.copytree(kit / 'port', w); (w / 'assets').mkdir()
    shutil.copyfile(port / 'assets/default.xex', w / 'assets/default.xex')
    fill = lambda a: a.replace('{K}', norm(kit)).replace('{W}', norm(w)).replace('{N}', norm(root / 'tools/rexglue-android/out' / f"android-{'arm64' if cpu == 'aarch64' else 'amd64'}"))
    t = time.time()
    subprocess.run([host_tool, 'codegen', 'untamed_manifest.toml', '--force'], cwd=w, check=True, capture_output=True)
    print(f'recompiled in {time.time() - t:.0f} s'); t = time.time()
    shutil.copyfile(ndk / 'sysroot/usr/lib' / f'{cpu}-linux-android/libc++_shared.so', w / 'libc++_shared.so')
    base = [clang, *map(fill, info['compile'])]; base[base.index('-resource-dir') + 1] = resource  # this PC's compiler has its own
    (w / 'pch.h').write_text('#include "untamed_pch.h"\n')
    subprocess.run([*base, '-x', 'c++-header', norm(w / 'pch.h'), '-o', norm(w / 'pch.h.pch')], check=True)
    todo = sorted((w / info['sources']).glob('*.cpp'), key=lambda p: -p.stat().st_size)
    def one(p):
        return subprocess.run([*base, '-include-pch', norm(w / 'pch.h.pch'), '-c', norm(p), '-o', norm(p.with_suffix('.o'))], capture_output=True, text=True, creationflags=0x4000)
    with cf.ThreadPoolExecutor(os.cpu_count() // 2) as x:
        bad = [r.stderr[:2000] for r in x.map(one, todo) if r.returncode]
    if bad: sys.exit(bad[0])
    print(f'compiled {len(todo)} files in {time.time() - t:.0f} s'); t = time.time()
    (w / 'objects.rsp').write_text('\n'.join(f'"{norm(p.with_suffix(".o"))}"' for p in todo) + '\n' + '\n'.join(f'"{fill(h)}"' for h in info['host']))
    args = []
    for a in info['link']:
        a = fill(a).replace('{OUT}', norm(w / info['library']))
        if a.endswith('libc++_shared.so'): a = norm(w / 'libc++_shared.so')
        args.append('@' + norm(w / 'objects.rsp') if a == '{OBJECTS}' else a)
    r = subprocess.run([str(ndk / 'bin/ld.lld.exe'), *args], capture_output=True, text=True)
    if r.returncode: sys.exit(r.stderr[:3000])
    names = lambda p: set(subprocess.run([str(ndk / 'bin/llvm-nm.exe'), '-D', '--defined-only', '--format=just-symbols', str(p)], capture_output=True, text=True).stdout.split())
    a, b = names(w / info['library']), names(build / 'libuntamed.so')
    print(f'linked in {time.time() - t:.0f} s: {(w / info["library"]).stat().st_size / 1e6:.1f} MB; symbols {len(a)}, PC build {len(b)}, not in both {len(a ^ b)}', sorted(a ^ b)[:5])
    if a != b: sys.exit('the kit makes another library than the PC build')
