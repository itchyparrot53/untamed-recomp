# Third party software

The app's own code is under the MIT licence. The parts below are other people's work and stay under their own licences.

- The app runs the recompiler and the compiler as separate programs. The recompiler is under the GPL. Its source is the
  ReXGlue SDK at tag v0.16.1 with the patch in `port/patches`, and both are public.
- FFmpeg and libmspack are under the LGPL. They are in `librexkernel.so` and `librexfilesystem.so`, and you may change
  them: the source is public, `scripts/setup.ps1` downloads the versions used, and the build scripts rebuild those libraries.
- Graphics drivers are not part of the app. It downloads one from its maker's own page when you ask for it.
- The game itself is not part of the app or of its source. Nothing here gives you a right to it.

The app shows all licence texts under **Licences**. `scripts/make-notices.py` writes this file.

| Part | Licence | Used for | From |
|---|---|---|---|
| ReXGlue SDK 0.16.1, with parts of Xenia | BSD-3-Clause | the engine, changed by the patch in port/patches | https://github.com/rexglue/rexglue-sdk |
| rexglue, the recompiler program | GPL-2.0-or-later | librexglue.so, a program of its own that the app starts; it has the PowerPC disassembler of GNU binutils in it | https://github.com/rexglue/rexglue-sdk |
| Speed changes of ProjectShift, by Punit Ranjan | BSD-3-Clause (its patch), MIT (its repository) | in the engine patch | https://github.com/punitr2007/ProjectShift |
| FFmpeg | LGPL-2.1-or-later | sound decoding, inside librexkernel.so | https://github.com/wmarti/FFmpeg at 0604b464c7 |
| libmspack 1.11 | LGPL-2.1-only | unpacking, inside librexfilesystem.so | https://github.com/kyz/libmspack |
| LLVM 21.1.8: clang, lld, libc++, compiler-rt, libunwind | Apache-2.0 WITH LLVM-exception | the compiler that builds the game on the device | https://github.com/llvm/llvm-project |
| Android NDK r29: headers, start files and stubs of the C library | BSD, Apache-2.0 and others | in the build kit | https://android.googlesource.com/platform/bionic |
| libadrenotools | BSD-2-Clause | loads another graphics driver | https://github.com/bylaws/libadrenotools |
| linkernsbypass | BSD-2-Clause | part of libadrenotools | https://github.com/bylaws/liblinkernsbypass |
| FidelityFX Super Resolution 1.0 | MIT | the method of the upscaler | https://github.com/GPUOpen-Effects/FidelityFX-FSR |
| Saira, by Omnibus-Type | OFL-1.1 | the letters of the app | https://github.com/Omnibus-Type/Saira |
| SDL 3 | Zlib | window, sound and controllers | https://github.com/libsdl-org/SDL |
| glslang | BSD-3-Clause and others | shaders | https://github.com/KhronosGroup/glslang |
| Vulkan-Headers | Apache-2.0 OR MIT | graphics | https://github.com/KhronosGroup/Vulkan-Headers |
| Vulkan Memory Allocator | MIT | graphics | https://github.com/GPUOpen-LibrariesAndSDKs/VulkanMemoryAllocator |
| FXAA 3.11 | BSD-3-Clause | edge smoothing | NVIDIA |
| XenosRecomp | MIT | shaders | https://github.com/hedge-dev/XenosRecomp |
| SIMDe | MIT | vector instructions | https://github.com/simd-everywhere/simde |
| Dear ImGui | MIT | overlay | https://github.com/ocornut/imgui |
| spdlog, with {fmt} | MIT | log | https://github.com/gabime/spdlog |
| toml++ | MIT | settings files | https://github.com/marzer/tomlplusplus |
| xxHash | BSD-2-Clause | checksums | https://github.com/Cyan4973/xxHash |
| Zstandard | BSD-3-Clause | compression | https://github.com/facebook/zstd |
| ExCrypt | BSD-3-Clause | the console's checksums and ciphers | https://github.com/emoose/ExCrypt |
| TLSF | BSD-3-Clause | memory | https://github.com/mattconte/tlsf |
| smol-v | MIT OR Unlicense | shaders | https://github.com/aras-p/smol-v |
| stb_image | MIT OR Unlicense | pictures | https://github.com/nothings/stb |
| RenderDoc API header | MIT | graphics debugging | https://github.com/baldurk/renderdoc |
| ProggyTiny | MIT | font | https://github.com/bluescan/proggyfonts |
| CLI11 | BSD-3-Clause | in the recompiler | https://github.com/CLIUtils/CLI11 |
| inja | MIT | in the recompiler | https://github.com/pantor/inja |
| JSON for Modern C++, by Niels Lohmann | MIT | in the recompiler | https://github.com/nlohmann/json |

## Thanks

Untamed Recompiled is built on [ReXGlue](https://github.com/rexglue/rexglue-sdk) and [Xenia](https://xenia.jp). Most of what
makes it fast on a phone comes from [ProjectShift](https://github.com/punitr2007/ProjectShift) by Punit Ranjan.
[yassinsolim](https://github.com/yassinsolim) and [XDroid360](https://github.com/udarmolota/XDroid360) showed how to build a
game on the device; no code was taken from either. [libadrenotools](https://github.com/bylaws/libadrenotools) loads the Turnip
drivers.
