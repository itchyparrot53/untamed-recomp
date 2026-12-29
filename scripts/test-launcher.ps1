# Tests the launcher's disc checker on this PC against the real disc image, which it only reads.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$bin = "$root\tools\android\jdk21\bin"
$out = "$root\logs\launcher-test"
New-Item -ItemType Directory -Force "$out\classes" | Out-Null
$iso = (Get-ChildItem -LiteralPath $root -Filter '*.iso' | Select-Object -First 1).FullName
& "$bin\javac.exe" -encoding UTF-8 -d "$out\classes" "$root\android\java\com\untamed\recomp\Disc.java" "$root\android\java\com\untamed\recomp\DiscSearch.java" "$root\android\tests\DiscTest.java"
if ($LASTEXITCODE) { exit 1 }
& "$bin\java.exe" '-Djava.awt.headless=true' -cp "$out\classes" com.untamed.recomp.DiscTest $iso $out
exit $LASTEXITCODE
