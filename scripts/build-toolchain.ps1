# Builds the C++ compiler and linker that the app carries, from LLVM's source release (tools/llvm/src, pinned below), to
# run on the phone itself: arm64 code only, clang and lld in one program. Output: tools/llvm/<Abi>/bin/llvm.
#   .\scripts\build-toolchain.ps1 [-Abi arm64-v8a] [-Jobs n]        half the threads at low priority, about half an hour
param([string]$Abi = 'arm64-v8a', [int]$Jobs = [Math]::Max(2, [int]([Environment]::ProcessorCount / 2)), [switch]$Fresh)
. "$PSScriptRoot\dev-env.ps1"
$env:CMAKE_PREFIX_PATH = $null
$fwd = { param($p) $p -replace '\\', '/' }
$base = "$root\tools\llvm"; $src = "$base\src"; $ndk = "$root\tools\android\sdk\ndk\29.0.14206865"
(Get-Process -Id $PID).PriorityClass = 'BelowNormal'
if (-not (Test-Path "$src\llvm")) {
  # llvm-project-21.1.8.src.tar.xz, the release of the line that the NDK's compiler (21.0.0) comes from.
  New-Item -ItemType Directory -Force $base | Out-Null
  $tar = "$base\llvm.tar.xz"
  if (-not (Test-Path $tar)) { & curl.exe -sSL --fail --retry 3 -o $tar 'https://github.com/llvm/llvm-project/releases/download/llvmorg-21.1.8/llvm-project-21.1.8.src.tar.xz' }
  if ((Get-FileHash $tar -Algorithm SHA256).Hash -ne '4633a23617fa31a3ea51242586ea7fb1da7140e426bd62fc164261fe036aa142') { Remove-Item $tar; throw 'the source of LLVM does not match its checksum' }
  $p = 'llvm-project-21.1.8.src'
  & "$env:SystemRoot\System32\tar.exe" -xf $tar -C $base --exclude "*/test/*" --exclude "*/mlgo-utils/combine_training_corpus.py" --exclude "*/mlgo-utils/extract_ir.py" --exclude "*/mlgo-utils/make_corpus.py" "$p/llvm" "$p/clang" "$p/lld" "$p/cmake" "$p/third-party" "$p/libunwind/include"
  if ($LASTEXITCODE) { throw 'unpacking failed' }
  Rename-Item "$base\$p" src
}
$common = @('-G', 'Ninja', '-DCMAKE_BUILD_TYPE=Release', '-DLLVM_ENABLE_PROJECTS=clang;lld', '-DLLVM_TARGETS_TO_BUILD=AArch64',
  '-DLLVM_INCLUDE_TESTS=OFF', '-DLLVM_INCLUDE_EXAMPLES=OFF', '-DLLVM_INCLUDE_BENCHMARKS=OFF', '-DLLVM_INCLUDE_DOCS=OFF',
  '-DLLVM_ENABLE_ZLIB=OFF', '-DLLVM_ENABLE_ZSTD=OFF', '-DLLVM_ENABLE_LIBXML2=OFF', '-DLLVM_ENABLE_LIBEDIT=OFF',
  '-DLLVM_ENABLE_TERMINFO=OFF', '-DLLVM_ENABLE_BINDINGS=OFF', '-DCLANG_ENABLE_STATIC_ANALYZER=OFF', '-DCLANG_INCLUDE_TESTS=OFF')
# What makes tables out of LLVM's descriptions runs on this PC.
$native = "$base\native"
if (-not (Test-Path "$native\bin\clang-tblgen.exe")) {
  cmake -S "$src\llvm" -B $native @common -DCMAKE_C_COMPILER=clang-cl -DCMAKE_CXX_COMPILER=clang-cl
  if ($LASTEXITCODE) { throw 'configure failed' }
  cmake --build $native --target llvm-tblgen clang-tblgen --parallel $Jobs
  if ($LASTEXITCODE) { throw 'build failed' }
}
$out = "$base\$Abi"
if ($Fresh -or -not (Test-Path "$out\build.ninja")) {
  # x86_64 is for the test build in Android's emulator only (docs in PROGRESS.md).
  $cpu = if ($Abi -eq 'x86_64') { 'x86_64' } else { 'aarch64' }
  if ($Abi -eq 'x86_64') { $common = $common -replace 'TO_BUILD=AArch64', 'TO_BUILD=X86' }
  # Of LLVM's tools only clang and lld go into the one program.
  $off = Get-ChildItem "$src\llvm\tools" -Directory | Where-Object { Test-Path "$($_.FullName)\CMakeLists.txt" } | Where-Object { $_.Name -notin 'llvm-driver', 'llvm-config', 'lto', 'llvm-shlib' } |
    ForEach-Object { "-DLLVM_TOOL_$($_.Name.ToUpper() -replace '-', '_')_BUILD=OFF" }
  cmake -S "$src\llvm" -B $out @common @off "-DCMAKE_TOOLCHAIN_FILE=$(& $fwd $ndk)/build/cmake/android.toolchain.cmake" `
    "-DANDROID_ABI=$Abi" -DANDROID_PLATFORM=android-30 -DANDROID_STL=c++_static "-DLLVM_NATIVE_TOOL_DIR=$(& $fwd $native)/bin" `
    "-DLLVM_HOST_TRIPLE=$cpu-linux-android30" "-DLLVM_DEFAULT_TARGET_TRIPLE=$cpu-linux-android33" -DLLVM_TOOL_LLVM_DRIVER_BUILD=ON `
    -DLLVM_ENABLE_PIC=ON -DLLVM_ENABLE_THREADS=ON -DLLVM_ENABLE_CRASH_OVERRIDES=OFF -DLLVM_ENABLE_PLUGINS=OFF -DCLANG_PLUGIN_SUPPORT=OFF `
    "-DCMAKE_C_FLAGS=-g0 -ffile-prefix-map=$(& $fwd $root)/=" "-DCMAKE_CXX_FLAGS=-g0 -ffunction-sections -fdata-sections -ffile-prefix-map=$(& $fwd $root)/=" '-DCMAKE_EXE_LINKER_FLAGS=-Wl,--gc-sections -Wl,--icf=safe -Wl,-s'
  if ($LASTEXITCODE) { throw 'configure failed' }
}
cmake --build $out --target llvm-driver clang-resource-headers --parallel $Jobs
exit $LASTEXITCODE
