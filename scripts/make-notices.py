"""Writes the licences of everything in the app: THIRD_PARTY.md (the list) and port/out/licences.txt (the list with all
texts), which build-apk.ps1 packs and the app shows. Run it after setup.ps1. It stops when a text is missing."""
import sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent
E = root / 'tools/rexglue-android'; T = E / 'thirdparty'; D = E / 'docs/licenses'; L = root / 'tools/llvm/src'
A = root / 'tools/libadrenotools'; N = next((root / 'tools/android/sdk/ndk').iterdir())
EASU = '''Copyright (c) 2021 Advanced Micro Devices, Inc. All rights reserved.

'''
MIT = '''Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
documentation files (the "Software"), to deal in the Software without restriction, including without limitation the
rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit
persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the
Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR
OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
'''
shift = lambda name: root / 'licences' / name
# name, licence, where from, what it is here, texts
PARTS = [
    ('ReXGlue SDK 0.16.1, with parts of Xenia', 'BSD-3-Clause', 'https://github.com/rexglue/rexglue-sdk', 'the engine, changed by the patch in port/patches', [E / 'LICENSE']),
    ('rexglue, the recompiler program', 'GPL-2.0-or-later', 'https://github.com/rexglue/rexglue-sdk', 'librexglue.so, a program of its own that the app starts; it has the PowerPC disassembler of GNU binutils in it', [D / 'disasm/COPYING']),
    ('Speed changes of ProjectShift, by Punit Ranjan', 'BSD-3-Clause (its patch), MIT (its repository)', 'https://github.com/punitr2007/ProjectShift', 'in the engine patch', [shift('ProjectShift-LICENSE.txt'), E / 'LICENSE']),
    ('FFmpeg', 'LGPL-2.1-or-later', 'https://github.com/wmarti/FFmpeg at 0604b464c7', 'sound decoding, inside librexkernel.so', [T / 'FFmpeg/COPYING.LGPLv2.1']),
    ('libmspack 1.11', 'LGPL-2.1-only', 'https://github.com/kyz/libmspack', 'unpacking, inside librexfilesystem.so', [T / 'libmspack/libmspack/COPYING.LIB']),
    ('LLVM 21.1.8: clang, lld, libc++, compiler-rt, libunwind', 'Apache-2.0 WITH LLVM-exception', 'https://github.com/llvm/llvm-project', 'the compiler that builds the game on the device', [L / 'llvm/LICENSE.TXT']),
    ('Android NDK r29: headers, start files and stubs of the C library', 'BSD, Apache-2.0 and others', 'https://android.googlesource.com/platform/bionic', 'in the build kit', [N / 'NOTICE']),
    ('libadrenotools', 'BSD-2-Clause', 'https://github.com/bylaws/libadrenotools', 'loads another graphics driver', [A / 'LICENSE']),
    ('linkernsbypass', 'BSD-2-Clause', 'https://github.com/bylaws/liblinkernsbypass', 'part of libadrenotools', [A / 'lib/linkernsbypass/LICENSE']),
    ('FidelityFX Super Resolution 1.0', 'MIT', 'https://github.com/GPUOpen-Effects/FidelityFX-FSR', 'the method of the upscaler', [EASU + MIT]),
    ('Saira, by Omnibus-Type', 'OFL-1.1', 'https://github.com/Omnibus-Type/Saira', 'the letters of the app', [shift('Saira-OFL.txt')]),
    ('SDL 3', 'Zlib', 'https://github.com/libsdl-org/SDL', 'window, sound and controllers', [T / 'sdl3/LICENSE.txt']),
    ('glslang', 'BSD-3-Clause and others', 'https://github.com/KhronosGroup/glslang', 'shaders', [T / 'glslang/LICENSE.txt']),
    ('Vulkan-Headers', 'Apache-2.0 OR MIT', 'https://github.com/KhronosGroup/Vulkan-Headers', 'graphics', [T / 'Vulkan-Headers/LICENSE.md', T / 'Vulkan-Headers/LICENSES/MIT.txt']),
    ('Vulkan Memory Allocator', 'MIT', 'https://github.com/GPUOpen-LibrariesAndSDKs/VulkanMemoryAllocator', 'graphics', [T / 'VulkanMemoryAllocator/LICENSE.txt']),
    ('FXAA 3.11', 'BSD-3-Clause', 'NVIDIA', 'edge smoothing', [D / 'fxaa/LICENSE']),
    ('XenosRecomp', 'MIT', 'https://github.com/hedge-dev/XenosRecomp', 'shaders', [D / 'XenosRecomp/LICENSE']),
    ('SIMDe', 'MIT', 'https://github.com/simd-everywhere/simde', 'vector instructions', [T / 'simde/COPYING']),
    ('Dear ImGui', 'MIT', 'https://github.com/ocornut/imgui', 'overlay', [T / 'imgui/LICENSE.txt']),
    ('spdlog, with {fmt}', 'MIT', 'https://github.com/gabime/spdlog', 'log', [T / 'spdlog/LICENSE']),
    ('toml++', 'MIT', 'https://github.com/marzer/tomlplusplus', 'settings files', [T / 'tomlplusplus/LICENSE']),
    ('xxHash', 'BSD-2-Clause', 'https://github.com/Cyan4973/xxHash', 'checksums', [T / 'xxHash/LICENSE']),
    ('Zstandard', 'BSD-3-Clause', 'https://github.com/facebook/zstd', 'compression', [T / 'zstd/LICENSE']),
    ('ExCrypt', 'BSD-3-Clause', 'https://github.com/emoose/ExCrypt', 'the console\'s checksums and ciphers', [T / 'excrypt/LICENSE']),
    ('TLSF', 'BSD-3-Clause', 'https://github.com/mattconte/tlsf', 'memory', [D / 'tlsf/LICENSE']),
    ('smol-v', 'MIT OR Unlicense', 'https://github.com/aras-p/smol-v', 'shaders', [T / 'smol-v/license.txt']),
    ('stb_image', 'MIT OR Unlicense', 'https://github.com/nothings/stb', 'pictures', [D / 'stb/LICENSE']),
    ('RenderDoc API header', 'MIT', 'https://github.com/baldurk/renderdoc', 'graphics debugging', [D / 'renderdoc/LICENSE']),
    ('ProggyTiny', 'MIT', 'https://github.com/bluescan/proggyfonts', 'font', [D / 'ProggyFonts/LICENSE']),
    ('CLI11', 'BSD-3-Clause', 'https://github.com/CLIUtils/CLI11', 'in the recompiler', [T / 'cli11/LICENSE']),
    ('inja', 'MIT', 'https://github.com/pantor/inja', 'in the recompiler', [T / 'inja/LICENSE']),
    ('JSON for Modern C++, by Niels Lohmann', 'MIT', 'https://github.com/nlohmann/json', 'in the recompiler', ['Copyright (c) 2013-2023 Niels Lohmann\n\n' + MIT]),
]
NOTE = '''The app's own code is under the MIT licence. The parts below are other people's work and stay under their own licences.

- The app runs the recompiler and the compiler as separate programs. The recompiler is under the GPL. Its source is the
  ReXGlue SDK at tag v0.16.1 with the patch in `port/patches`, and both are public.
- FFmpeg and libmspack are under the LGPL. They are in `librexkernel.so` and `librexfilesystem.so`, and you may change
  them: the source is public, `scripts/setup.ps1` downloads the versions used, and the build scripts rebuild those libraries.
- Graphics drivers are not part of the app. It downloads one from its maker's own page when you ask for it.
- The game itself is not part of the app or of its source. Nothing here gives you a right to it.
'''
texts, seen = [], {}
for name, licence, source, use, files in PARTS:
    body = []
    for f in files:
        t = f if isinstance(f, str) else f.read_text(encoding='utf-8', errors='replace') if f.is_file() else sys.exit(f'no licence text for {name}: {f}')
        if len(t) < 200: sys.exit(f'too short for a licence text: {name}')
        body.append(f'(the same text as for {seen[t]})' if t in seen else t.strip()); seen.setdefault(t, name)
    texts.append(f'{"=" * 78}\n{name}\n{licence}\n{source}\n{"=" * 78}\n\n' + '\n\n'.join(body))
rows = '\n'.join(f'| {n} | {l} | {u} | {s} |' for n, l, s, u, _ in PARTS)
THANKS = '''## Thanks

Untamed Recompiled is built on [ReXGlue](https://github.com/rexglue/rexglue-sdk) and [Xenia](https://xenia.jp). Most of what
makes it fast on a phone comes from [ProjectShift](https://github.com/punitr2007/ProjectShift) by Punit Ranjan.
[yassinsolim](https://github.com/yassinsolim) and [XDroid360](https://github.com/udarmolota/XDroid360) showed how to build a
game on the device; no code was taken from either. [libadrenotools](https://github.com/bylaws/libadrenotools) loads the Turnip
drivers.
'''
(root / 'THIRD_PARTY.md').write_text(f'# Third party software\n\n{NOTE}\nThe app shows all licence texts under **Licences**. `scripts/make-notices.py` writes this file.\n\n| Part | Licence | Used for | From |\n|---|---|---|---|\n{rows}\n\n{THANKS}', encoding='utf-8', newline='\n')
out = root / 'port/out/licences.txt'; out.parent.mkdir(parents=True, exist_ok=True)
own = (root / 'LICENSE').read_text(encoding='utf-8')
out.write_text(NOTE.replace('`', '').replace('\n  ', ' ') + '\n' + '\n'.join(f'- {n}: {l}' for n, l, *_ in PARTS) + f'\n\n{"=" * 78}\nThis app\n{"=" * 78}\n\n{own}\n' + '\n\n'.join(texts) + '\n', encoding='utf-8', newline='\n')
print(f'{len(PARTS)} parts, {out.stat().st_size // 1024} KB of texts')
