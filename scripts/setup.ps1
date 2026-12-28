# Gets everything that a build needs into tools/, at the versions this project was made with. No admin rights, nothing
# outside this folder. Running it again skips what is there.
#   .\scripts\setup.ps1
# No disc is needed: the app has none of the game in it. With -Disc 'D:\MX vs. ATV Untamed (World).iso' the build is made and
# checked against the real game instead of against stand-ins.
# Needs: Windows, Visual Studio 2022 or newer with "C++ Clang tools" and "C++ CMake tools", Git, Python 3.12, 60 GB free.
# It installs Google's Android SDK and NDK, whose licence you accept by running it: https://developer.android.com/studio/terms
param([string]$Disc)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent; $tools = "$root\tools"; $engine = "$tools\rexglue-android"
New-Item -ItemType Directory -Force $tools | Out-Null
function Git { & git.exe @args; if ($LASTEXITCODE) { throw "git $($args -join ' ') failed" } }

if ($Disc) {
    & python "$PSScriptRoot\get-program.py" $Disc
    if ($LASTEXITCODE) { throw 'the disc image cannot be used' }
}

if (-not (Test-Path "$engine\.patched")) {
    if (-not (Test-Path "$engine\.git")) {
        Git -c core.longpaths=true -c advice.detachedHead=false clone --branch v0.16.1 --depth 1 --recurse-submodules --shallow-submodules --jobs 8 https://github.com/rexglue/rexglue-sdk $engine
    }
    $is = (& git.exe -C $engine rev-parse HEAD)
    if (-not $is.StartsWith('62ca06cd')) { throw "the engine is at $is, not at v0.16.1 (62ca06cd)" }
    Git -C $engine config core.autocrlf false
    Git -C $engine apply --index "$root\port\patches\rexglue-v0.16.1.patch"
    New-Item -ItemType File "$engine\.patched" | Out-Null
}
if (-not (Test-Path "$tools\libadrenotools\CMakeLists.txt")) {
    Git clone --recurse-submodules https://github.com/bylaws/libadrenotools "$tools\libadrenotools"
    Git -C "$tools\libadrenotools" -c advice.detachedHead=false checkout 8fae8ce254dfc1344527e05301e43f37dea2df80
    Git -C "$tools\libadrenotools" submodule update --init --recursive
}
& "$PSScriptRoot\setup-android.ps1"
Write-Output 'Ready. Next: scripts\build-toolchain.ps1, which takes about an hour, then scripts\build-all.ps1'
