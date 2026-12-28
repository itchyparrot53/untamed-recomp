"""Lets the app be built without the game: writes stand-ins for the recompiled game into port/generated.

The app holds none of the game's code, but its build needs something to compile our hooks and the build kit against. This
writes the same headers that the recompiler would, from the engine's own template, with only the functions that port/src
names, each of them empty. The build kit that comes out is the same to the byte as one made with the disc
(docs/how-it-works.md). It takes the recompiler's place in the build, and so its arguments:
    make-standin.py codegen <manifest> [--depfile <file>]"""
import argparse, re, sys, tomllib
from pathlib import Path

root = Path(__file__).resolve().parent.parent
port = root / 'port'; out = port / 'generated/default'; templates = root / 'tools/rexglue-android/resources/templates'
ap = argparse.ArgumentParser(); ap.add_argument('command', choices=['codegen']); ap.add_argument('manifest', type=Path); ap.add_argument('--depfile', type=Path)
opt = ap.parse_args()

if (out / 'untamed_recomp.1.cpp').exists():
    sys.exit(f'{out} has the real recompiled game. Move it away before building without the disc.')

manifest = tomllib.loads(opt.manifest.read_text(encoding='utf-8'))
# Where the game's program lies in the console's memory. The recompiler reads this from the program.
values = {'image_base': '0x82000000', 'image_size': '0xA00000', 'function_table_base': '0x82A00000', 'code_base': '0x82110000',
          'code_size': '0x71516C', 'thunk_reserve_size': '0x10000', 'shim_heap': False, 'has_variant': False}
truth = lambda name: bool(manifest.get(name.removeprefix('config_flags.'), values.get(name)))


def render(name):
    """The few things that the engine's header template asks of its language: include, if, else and values."""
    keep, result = [], []
    for part in re.split(r'({%.*?%}|{{.*?}})', (templates / name).read_text(encoding='utf-8')):
        word = part[2:-2].split() if part.startswith(('{%', '{{')) else None
        if word and word[0] == 'if': keep.append(truth(word[-1]) != (word[1] == 'not'))
        elif word and word[0] == 'else': keep[-1] = not keep[-1]
        elif word and word[0] == 'endif': keep.pop()
        elif not all(keep): pass
        elif word and word[0] == 'include': result.append(render(word[1].strip('"')))
        elif word and part.startswith('{{'): result.append(values[word[0]])
        elif word: sys.exit(f'{name} has something new in it: {part}')
        else: result.append(part)
    return ''.join(result)


sources = sorted((port / 'src').glob('*.*'))
names = sorted({n for f in sources for n in re.findall(r'\bsub_8[0-9A-F]{7}\b', f.read_text(encoding='utf-8').replace('__imp__', ''))})
if not names: sys.exit('port/src names no function of the game')
declared = ''.join(f'DECLARE_REX_FUNC({n});\n' for n in names)
NOTE = '// A stand-in without the game, by scripts/make-standin.py\n'
gap = '\n' * 7  # to line 12, where the recompiler puts it: the line's number is in the debug notes of what we compile
files = {
    'untamed_pch.h': render('codegen/pch_h.inja'),
    'untamed_funcs.h': f'{NOTE}#pragma once\n#include "untamed_pch.h"\n{declared}',
    'untamed_funcs.0.h': f'{NOTE}#pragma once\n#include "untamed_pch.h"\n{declared}',
    'untamed_init.h': f'{NOTE}#pragma once\n#include "untamed_pch.h"\n#include "untamed_funcs.h"\n#include <rex/kernel/recompiled_module.h>{gap}rex::kernel::RecompiledModule& GetRecompiledModule();\n',
    'untamed_recomp.0.cpp': f'{NOTE}#include "untamed_funcs.0.h"\n' + ''.join(f'DEFINE_REX_FUNC({n}) {{}}\n' for n in names),
    'untamed_init.cpp': f'''{NOTE}#include "untamed_init.h"
const rex::ppc::PPCImage kPPCImageConfig = {{}};
const PPCFuncMapping kPPCFuncMappings[] = {{{{0, nullptr}}}};
const rex::ppc::PPCCallUsage kPPCCallUsage[] = {{{{0, 0, 0}}}};
rex::kernel::RecompiledModule& GetRecompiledModule() {{
  static rex::kernel::RecompiledModule module("untamed", kPPCImageConfig);
  return module;
}}
''',
    'untamed_register.cpp': f'{NOTE}#include "untamed_init.h"\n#include <rex/kernel/function_dispatcher.h>\n#include <rex/kernel/module.h>\nvoid untamed_RegisterFunctions(rex::kernel::IFunctionRegistrar*) {{}}\n',
    'rex_variants.h': f'{NOTE}#pragma once\n#define REX_VARIANT_COUNT 1\n',
    'sources.cmake': f'# {NOTE[3:]}set(GENERATED_SOURCES\n' + ''.join(f'    ${{CMAKE_CURRENT_LIST_DIR}}/untamed_{n}.cpp\n' for n in ('init', 'register', 'recomp.0')) + ')\nset(GENERATED_PREFIX "untamed")\n',
    'shaders.cmake': 'set(REXGLUE_SHADER_CACHE_SOURCE)\nset(_rexglue_shader_cache_files)\n',
}
out.mkdir(parents=True, exist_ok=True)
for name, text in files.items():
    f = out / name
    if not f.exists() or f.read_text(encoding='utf-8') != text: f.write_text(text, encoding='utf-8', newline='\n')
stamp = out / 'codegen.build.stamp'; stamp.write_text('stand-in\n')
if opt.depfile:
    slashes = lambda p: str(p).replace('\\', '/').replace(' ', '\\ ')
    opt.depfile.write_text(f'{slashes(stamp)}: ' + ' '.join(map(slashes, [opt.manifest.resolve(), Path(__file__).resolve(), *sources])) + '\n')
print(f'stand-ins for {len(names)} functions, no game code')
