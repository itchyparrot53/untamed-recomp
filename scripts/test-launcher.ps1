# Tests the launcher's disc checker on this PC against the real disc image, which it only reads, and the speed test's advice.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$bin = "$root\tools\android\jdk21\bin"
$out = "$root\logs\launcher-test"
New-Item -ItemType Directory -Force "$out\classes" | Out-Null
$iso = (Get-ChildItem -LiteralPath $root -Filter '*.iso' | Select-Object -First 1).FullName
& "$bin\javac.exe" -encoding UTF-8 -d "$out\classes" "$root\android\java\com\untamed\recomp\Disc.java" "$root\android\java\com\untamed\recomp\DiscSearch.java" "$root\android\tests\DiscTest.java"
if ($LASTEXITCODE) { exit 1 }
& "$bin\java.exe" '-Djava.awt.headless=true' -cp "$out\classes" com.untamed.recomp.DiscTest $iso $out
if ($LASTEXITCODE) { exit 1 }
# What the speed test suggests. It needs Android's own classes only to compile.
$jar = "$root\tools\android\sdk\platforms\android-33\android.jar"
& "$bin\javac.exe" -encoding UTF-8 -nowarn -XDsuppressNotes -classpath $jar -sourcepath "$root\android\java;$root\port\out\apk\gen;$root\tools\rexglue-android\cmake\android\java;$root\tools\rexglue-android\thirdparty\sdl3\android-project\app\src\main\java" -d "$out\classes" "$root\android\tests\QualityTest.java"
if ($LASTEXITCODE) { exit 1 }
& "$bin\java.exe" -cp "$out\classes;$jar" com.untamed.recomp.QualityTest
if ($LASTEXITCODE) { exit 1 }
# The save backup and the time of play, on copies of a real save where there is one here.
$user = "$root\port\run-ch-a\user"
if (-not (Test-Path $user)) { 'no save here, so the backup was not tested'; exit 0 }
& "$bin\javac.exe" -encoding UTF-8 --release 17 -d "$out\classes" "$root\android\java\com\untamed\recomp\Saves.java" "$root\android\java\com\untamed\recomp\SaveList.java" "$root\android\java\com\untamed\recomp\Played.java" "$root\android\tests\SavesTest.java" "$root\android\tests\SaveListTest.java"
if ($LASTEXITCODE) { exit 1 }
& "$bin\java.exe" -cp "$out\classes" com.untamed.recomp.SavesTest $user "$out\scratch"
if ($LASTEXITCODE) { exit 1 }
& "$bin\java.exe" -cp "$out\classes" com.untamed.recomp.SaveListTest "$out\scratch"
exit $LASTEXITCODE
