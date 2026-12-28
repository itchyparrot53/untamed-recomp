# Dot-source this to get the x64 build shell of Visual Studio 2022 or newer:  . .\scripts\dev-env.ps1
$root = Split-Path $PSScriptRoot -Parent
$installer = "${env:ProgramFiles(x86)}\Microsoft Visual Studio\Installer"
$env:PATH = "$installer;$env:PATH"
$vs = & "$installer\vswhere.exe" -latest -products * -requires Microsoft.VisualStudio.Component.VC.Llvm.Clang -property installationPath | Select-Object -First 1
if (-not $vs) { throw 'Visual Studio with "C++ Clang tools for Windows" and "C++ CMake tools for Windows" is needed' }
& "$vs\Common7\Tools\Launch-VsDevShell.ps1" -Arch amd64 -HostArch amd64 -SkipAutomaticLocation | Out-Null
$cm = "$vs\Common7\IDE\CommonExtensions\Microsoft\CMake"
$sdk = "$root\tools\rexglue-sdk\out\install\win-amd64"
$env:PATH = "$vs\VC\Tools\Llvm\x64\bin;$cm\CMake\bin;$cm\Ninja;$sdk\bin;$env:PATH"
$env:CMAKE_PREFIX_PATH = $sdk
