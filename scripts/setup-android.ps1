# Installs the Android build tools into tools/android. No admin rights, nothing outside this folder.
# Every download is pinned to a version and checked. Running it again skips what is there.
# Installing the SDK packages accepts Google's Android SDK licence: https://developer.android.com/studio/terms
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$root = Split-Path $PSScriptRoot -Parent
$base = Join-Path $root 'tools\android'
$dl   = Join-Path $base 'downloads'
$sdk  = Join-Path $base 'sdk'
$jdk  = Join-Path $base 'jdk21'
New-Item -ItemType Directory -Force $dl, $sdk | Out-Null

function Get-Pinned($Url, $File, $Algorithm, $Hash) {
    $path = Join-Path $dl $File
    if (-not (Test-Path $path)) {
        Write-Output "downloading $File"
        & curl.exe -sSL --fail --retry 3 -o "$path.part" $Url
        if ($LASTEXITCODE -ne 0) { throw "download failed: $Url" }
        Move-Item "$path.part" $path
    }
    $got = (Get-FileHash $path -Algorithm $Algorithm).Hash
    if ($got -ne $Hash) { throw "$File does not match its checksum: $got" }
    Write-Output "checked $File"
}

if (-not (Test-Path "$jdk\bin\javac.exe")) {
    Get-Pinned 'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip' `
        'jdk21.zip' SHA256 'bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2'
    $tmp = Join-Path $base 'jdk-unpack'
    New-Item -ItemType Directory -Force $tmp | Out-Null
    & "$env:SystemRoot\System32\tar.exe" -xf "$dl\jdk21.zip" -C $tmp
    if ($LASTEXITCODE -ne 0) { throw 'unpacking the JDK failed' }
    Move-Item (Get-ChildItem $tmp -Directory | Select-Object -First 1).FullName $jdk
    Remove-Item $tmp
}

if (-not (Test-Path "$sdk\cmdline-tools\latest\bin\sdkmanager.bat")) {
    Get-Pinned 'https://dl.google.com/android/repository/commandlinetools-win-17093898_latest.zip' `
        'cmdline-tools.zip' SHA1 '967ec3b35648fec8bb5720e2745b04073767a1ce'
    $tmp = Join-Path $base 'cmdline-unpack'
    New-Item -ItemType Directory -Force $tmp, "$sdk\cmdline-tools" | Out-Null
    & "$env:SystemRoot\System32\tar.exe" -xf "$dl\cmdline-tools.zip" -C $tmp
    if ($LASTEXITCODE -ne 0) { throw 'unpacking the command line tools failed' }
    Move-Item "$tmp\cmdline-tools" "$sdk\cmdline-tools\latest"
    Remove-Item $tmp
}

$env:JAVA_HOME = $jdk
# Google's new tool in place of sdkmanager.bat, which splits names at the semicolon. Usage reports off.
$cli = "$sdk\cmdline-tools\latest\bin\android.exe"
foreach ($package in 'platform-tools', 'platforms/android-33', 'build-tools/34.0.0', 'ndk/29.0.14206865') {
    if (Test-Path "$sdk\$package\source.properties") { continue }
    Write-Output "installing $package"
    (1..5 | ForEach-Object { 'y' }) | & $cli --no-metrics "--sdk=$sdk" sdk install $package | Select-Object -Last 3
    if ($LASTEXITCODE -ne 0) { throw "installing $package failed with $LASTEXITCODE" }
}

foreach ($f in 'platform-tools\adb.exe', 'platforms\android-33\android.jar', 'build-tools\34.0.0\aapt2.exe',
               'ndk\29.0.14206865\build\cmake\android.toolchain.cmake') {
    if (-not (Test-Path "$sdk\$f")) { throw "missing after install: $f" }
}
Write-Output 'Android tools ready'
