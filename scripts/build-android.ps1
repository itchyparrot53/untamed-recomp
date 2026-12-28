# Compiles the engine and the game for the phone (arm64, Android 13). Output: port/out/android.
# It uses half the processor's threads at low priority, so the PC stays cool and usable.
# -Abi x86_64 is a test build for Android's emulator on this PC. Output: port/out/android-x86_64.
param([string]$Target = 'untamed', [string]$Abi = 'arm64-v8a', [int]$Jobs = [Math]::Max(2, [int]([Environment]::ProcessorCount / 2)), [switch]$Fresh)
. "$PSScriptRoot\dev-env.ps1"
$and = "$root\tools\android"
$env:JAVA_HOME = "$and\jdk21"; $env:ANDROID_HOME = "$and\sdk"; $env:ANDROID_NDK_HOME = "$and\sdk\ndk\29.0.14206865"
# The PC package must not be found by the phone build.
$env:CMAKE_PREFIX_PATH = $null
$fwd = { param($p) $p -replace '\\', '/' }
$out = if ($Abi -eq 'arm64-v8a') { "$root\port\out\android" } else { "$root\port\out\android-$Abi" }
if (-not (Test-Path "$root\port\generated\default\sources.cmake")) { throw 'run build-recompiler.ps1 first' }
(Get-Process -Id $PID).PriorityClass = 'BelowNormal'
$tool = if (-not (Test-Path "$root\port\assets\default.xex")) { "$PSScriptRoot\standin.cmd" }
        else { "$sdk\bin\rexglue.exe", "$root\tools\rexglue-android\out\win-amd64\Release\rexglue.exe" | Where-Object { Test-Path $_ } | Select-Object -First 1 }
if ($Fresh -or -not (Test-Path "$out\build.ninja")) {
  # The prefix map keeps this PC's folder names, and with them the user's name, out of what is packed.
  cmake -S "$root\port" -B $out -G Ninja `
    "-DCMAKE_TOOLCHAIN_FILE=$(& $fwd $env:ANDROID_NDK_HOME)/build/cmake/android.toolchain.cmake" `
    "-DANDROID_ABI=$Abi" -DANDROID_PLATFORM=android-33 -DANDROID_STL=c++_shared -DCMAKE_BUILD_TYPE=Release `
    "-DREXSDK_DIR=$(& $fwd "$root\tools\rexglue-android")" `
    "-DREXGLUE_HOST_TOOL=$(& $fwd $tool)" `
    "-DREXGLUE_ADRENOTOOLS_DIR=$(if ($Abi -eq 'arm64-v8a') { & $fwd "$root\tools\libadrenotools" })" `
    "-DCMAKE_C_FLAGS=-ffile-prefix-map=$(& $fwd $root)/=" "-DCMAKE_CXX_FLAGS=-ffile-prefix-map=$(& $fwd $root)/=" `
    -DREXGLUE_BUILD_TESTS=OFF -DREXGLUE_ENABLE_TRACY=OFF
  if ($LASTEXITCODE -ne 0) { throw 'configure failed' }
}
cmake --build $out --target $Target --parallel $Jobs -- -k 30
exit $LASTEXITCODE
