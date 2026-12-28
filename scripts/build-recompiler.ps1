# Builds the recompiler for this PC from tools/rexglue-android, and translates the game's program (port/assets/default.xex)
# to C++ in port/generated with it. build-android.ps1 needs that. Without the program it writes stand-ins (make-standin.py).
param([int]$Jobs = [Math]::Max(2, [int]([Environment]::ProcessorCount / 2)))
. "$PSScriptRoot\dev-env.ps1"
$env:CMAKE_PREFIX_PATH = $null
if (-not (Test-Path "$root\port\assets\default.xex")) {
  python "$PSScriptRoot\make-standin.py" codegen "$root\port\untamed_manifest.toml"
  exit $LASTEXITCODE
}
(Get-Process -Id $PID).PriorityClass = 'BelowNormal'
$engine = "$root\tools\rexglue-android"; $tool = "$engine\out\win-amd64\Release\rexglue.exe"
if (Test-Path "$sdk\bin\rexglue.exe") { $tool = "$sdk\bin\rexglue.exe" }
else {
  Push-Location $engine
  if (-not (Test-Path 'out\build\win-amd64\CMakeCache.txt')) {
    cmake --preset win-amd64 -DREXGLUE_BUILD_TESTS=OFF -DCMAKE_BUILD_WITH_INSTALL_RPATH=ON
    if ($LASTEXITCODE) { throw 'configure failed' }
  }
  cmake --build out/build/win-amd64 --config Release --target rexglue --parallel $Jobs
  if ($LASTEXITCODE) { throw 'build failed' }
  Pop-Location
}
Set-Location "$root\port"
& $tool codegen untamed_manifest.toml --force
if ($LASTEXITCODE -or -not (Test-Path 'generated\default\sources.cmake')) { throw 'the translation failed' }
exit 0
