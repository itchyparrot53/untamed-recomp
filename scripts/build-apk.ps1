# Packs the app into port/out/untamed.apk: the launcher, the engine, the recompiler, the compiler and the build kit. The
# game's code is not in it. The device makes that from the player's disc.
# Needs build-android.ps1 (targets untamed and rexglue), build-toolchain.ps1 and make-buildkit.py before it.
# -Abi x86_64 packs the test build for Android's emulator into port/out/untamed-x86_64.apk.
# -Unsigned leaves the signing to someone else (.github/workflows/release.yml) and writes port/out/untamed-unsigned.apk.
# -Dev packs a build for tests: it listens to scripts/thor.py and can be debugged. Never publish one.
# -Screens, with -Abi x86_64 and -Libraries (a folder of the engine's x86_64 libraries): the launcher alone, for the virtual device.
param([string]$Version = '0.1.0', [int]$Code = 1, [string]$Abi = 'arm64-v8a', [switch]$Dev, [switch]$Unsigned, [switch]$Screens, [string]$Libraries)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$and = "$root\tools\android"; $env:JAVA_HOME = "$and\jdk21"
$jdk = "$and\jdk21\bin"; $bt = "$and\sdk\build-tools\34.0.0"; $jar = "$and\sdk\platforms\android-33\android.jar"
$native = if ($Abi -eq 'arm64-v8a') { "$root\port\out\android" } else { "$root\port\out\android-$Abi" }
$apk = if ($Abi -eq 'arm64-v8a') { "$root\port\out\untamed.apk" } else { "$root\port\out\untamed-$Abi.apk" }
$triple = @{ 'arm64-v8a' = 'aarch64'; x86_64 = 'x86_64' }[$Abi]; $engine = "$root\tools\rexglue-android"
$ndk = "$and\sdk\ndk\29.0.14206865\toolchains\llvm\prebuilt\windows-x86_64"
$work = "$root\port\out\apk"
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
$null = New-Item -ItemType Directory -Force "$work\classes", "$work\stage\lib\$Abi"
function Run($What, [scriptblock]$Do) { & $Do; if ($LASTEXITCODE) { throw "$What failed" } }

Run 'aapt2 compile' { & "$bt\aapt2.exe" compile --dir "$root\android\res" -o "$work\res.zip" }
$kit = "$root\port\out\buildkit-$(if ($Screens) { 'arm64-v8a' } else { $Abi })"
$null = New-Item -ItemType Directory -Force "$work\assets", "$work\gen"
Run 'make-notices' { python "$root\scripts\make-notices.py" }
Copy-Item "$kit\kit.zip", "$kit\kit.json", "$root\port\out\licences.txt" "$work\assets"  # not in a folder: aapt2 on Windows writes a backslash, which Android does not find
# -Screens: for the virtual device only, with a screen that shows what lies over the game (android/tests/ScreensActivity.java).
if ($Screens -and $Abi -eq 'arm64-v8a') { throw 'the test screen is not for a real app' }
$manifest = "$root\android\AndroidManifest.xml"
if ($Screens) {
  $extra = '<activity android:name=".ScreensActivity" android:exported="true" android:screenOrientation="landscape" />'
  [IO.File]::WriteAllText("$work\AndroidManifest.xml", [IO.File]::ReadAllText($manifest).Replace('</application>', "$extra</application>")); $manifest = "$work\AndroidManifest.xml"
}
Run 'aapt2 link' { & "$bt\aapt2.exe" link -I $jar --manifest $manifest --java "$work\gen" -A "$work\assets" --min-sdk-version 33 --target-sdk-version 33 --version-code $Code --version-name $Version $(if ($Dev) { '--debug-mode' }) -o "$work\unaligned.apk" "$work\res.zip" }

$java = @(Get-ChildItem "$root\android\java", "$work\gen", "$engine\cmake\android\java", "$engine\thirdparty\sdl3\android-project\app\src\main\java" -Recurse -Filter *.java | ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' })
[IO.File]::WriteAllLines("$work\sources.txt", $java)
if ($Screens) { Add-Content "$work\sources.txt" "`"$("$root\android\tests\ScreensActivity.java" -replace '\\', '/')`"" }
Run 'javac' { & "$jdk\javac.exe" -encoding UTF-8 -nowarn --release 17 -Xlint:-options -classpath $jar -d "$work\classes" "@$work\sources.txt" }
Run 'jar' { & "$jdk\jar.exe" cf "$work\classes.jar" -C "$work\classes" . }
# Not the d8 of build-tools 34: it fails on classes from JDK 21.
Run 'd8' { & "$and\sdk\cmdline-tools\latest\bin\d8.bat" --release --min-api 33 --lib $jar --output "$work\stage" "$work\classes.jar" }

# rexgpu-xenos-null draws nothing and is only for tests on a PC.
# From where the engine is linked to: beside the game stand copies, which are older after a build of the engine alone.
$built = if ($Libraries) { $Libraries } else { "$engine\out\android-$(if ($Abi -eq 'arm64-v8a') { 'arm64' } else { 'amd64' })" }
$libs = @(Get-ChildItem "$built\*.so" | Where-Object { $_.Name -notin 'librexgpu-xenos-null.so', 'libuntamed.so' -and $_.Name -notlike '*hook*' }) + (Get-Item "$ndk\sysroot\usr\lib\$triple-linux-android\libc++_shared.so")
# The driver loader's hooks, where it is built (arm64).
$libs += @(Get-ChildItem "$built" -Recurse -Include libmain_hook.so, libhook_impl.so, libfile_redirect_hook.so, libgsl_alloc_hook.so)
foreach ($lib in $libs) { Run 'strip' { & "$ndk\bin\llvm-strip.exe" --strip-unneeded -o "$work\stage\lib\$Abi\$($lib.Name)" $lib.FullName } }
# Programs under a library's name: Android runs only what stands among an app's libraries.
if ($Screens) {
    # Nothing is built there, so any program does for these two.
    foreach ($name in 'librexglue.so', 'libllvm.so') { Copy-Item "$work\stage\lib\$Abi\libSDL3.so" "$work\stage\lib\$Abi\$name" }
} else {
    Run 'strip' { & "$ndk\bin\llvm-strip.exe" -o "$work\stage\lib\$Abi\librexglue.so" (Get-ChildItem "$native", "$engine\out" -Recurse -Filter rexglue -File | Where-Object { $_.FullName -match $(if ($Abi -eq 'arm64-v8a') { 'android-arm64|out.android\\' } else { 'android-amd64|android-x86_64' }) } | Sort-Object LastWriteTime | Select-Object -Last 1).FullName }
    Run 'strip' { & "$ndk\bin\llvm-strip.exe" -o "$work\stage\lib\$Abi\libllvm.so" "$root\tools\llvm\$Abi\bin\llvm" }
}
# The compiler was built with this PC's folder names in its messages. Other text of the same length takes their place.
python "$root\scripts\hide-paths.py" "$work\stage\lib\$Abi\libllvm.so"
if ($LASTEXITCODE) { throw 'hiding the folder names failed' }
# The game's functions are named by their address on the console. None may be defined in what is packed.
foreach ($file in (Get-ChildItem "$work\stage\lib\$Abi\*.so") + (Get-ChildItem "$kit\kit\host\*.o")) {
    $names = & "$ndk\bin\llvm-nm.exe" --defined-only $(if ($file.Extension -eq '.so') { '-D' }) $file.FullName 2>$null | Select-String '__imp__sub_8[0-9A-F]{7}$'
    if ($names) { throw "game code in $($file.Name)" }
    # Nor may this PC's folder names be, which have the user's name.
    if ([Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($file.FullName)).Contains("Users/$env:USERNAME")) { throw "this PC's folder names are in $($file.Name)" }
}
Run 'jar update' { & "$jdk\jar.exe" --update --no-manifest --file "$work\unaligned.apk" -C "$work\stage" classes.dex -C "$work\stage" lib }
Run 'zipalign' { & "$bt\zipalign.exe" -f -p 4 "$work\unaligned.apk" "$work\aligned.apk" }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead("$work\aligned.apk"); $inside = $zip.Entries.FullName; $zip.Dispose()
foreach ($name in @('assets/kit.zip', 'assets/kit.json', 'assets/licences.txt', "lib/$Abi/libllvm.so", "lib/$Abi/librexglue.so") + $(if ($Abi -eq 'arm64-v8a') { "lib/$Abi/libmain_hook.so", "lib/$Abi/libhook_impl.so" })) {
    if ($name -notin $inside) { throw "$name is not in the app" }
}

if ($Unsigned) {
    Copy-Item "$work\aligned.apk" "$root\port\out\untamed-unsigned.apk"
    "$root\port\out\untamed-unsigned.apk"
    exit 0
}

# The same key every time, or a device refuses the update and the saves are lost with an uninstall. The key and its
# password stay in tools/android/signing, which git ignores. Keep a copy of that folder somewhere safe.
$key = "$and\signing\untamed.keystore"; $password = "$and\signing\password.txt"
if (-not (Test-Path $key)) {
    $null = New-Item -ItemType Directory -Force "$and\signing"
    $bytes = New-Object byte[] 24; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    [IO.File]::WriteAllText($password, [Convert]::ToBase64String($bytes))
    Run 'keytool' { & "$jdk\keytool.exe" -genkeypair -keystore $key -storetype PKCS12 -storepass:file $password -alias untamed -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Untamed local build' }
}
Run 'apksigner' { & "$bt\apksigner.bat" sign --ks $key --ks-pass "file:$password" --ks-key-alias untamed --out $apk "$work\aligned.apk" }
Run 'verify' { & "$bt\apksigner.bat" verify $apk }
'{0} {1:N1} MB' -f $apk, ((Get-Item $apk).Length / 1MB)
