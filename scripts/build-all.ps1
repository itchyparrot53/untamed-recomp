# Builds the app from source into port/out/untamed.apk, after setup.ps1 and build-toolchain.ps1.
#   .\scripts\build-all.ps1 [-Jobs n] [-Dev] [-Unsigned]
# The version is in the file VERSION. Android's own number comes from it: 1.2.3 is 10203.
param([string]$Version, [int]$Code, [int]$Jobs = [Math]::Max(2, [int]([Environment]::ProcessorCount / 2)), [switch]$Dev, [switch]$Unsigned)
if (-not $Version) { $Version = (Get-Content "$(Split-Path $PSScriptRoot -Parent)\VERSION" -TotalCount 1).Trim() }
if (-not $Code) { $n = $Version.Split('.'); $Code = [int]$n[0] * 10000 + [int]$n[1] * 100 + [int]$n[2] }
$logs = "$(Split-Path $PSScriptRoot -Parent)\logs"; New-Item -ItemType Directory -Force $logs | Out-Null
function Step($Name, [string[]]$Do) {
    "$(Get-Date -Format HH:mm:ss) $Name"
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File @Do *> "$logs\build-$Name.txt"
    if ($LASTEXITCODE) { Get-Content "$logs\build-$Name.txt" -Tail 25; "$Name failed, see logs\build-$Name.txt"; exit 1 }
}
Step 'translation' @("$PSScriptRoot\build-recompiler.ps1", '-Jobs', $Jobs)
Step 'game' @("$PSScriptRoot\build-android.ps1", '-Jobs', $Jobs)
Step 'recompiler' @("$PSScriptRoot\build-android.ps1", '-Jobs', $Jobs, '-Target', 'rexglue')
Step 'kit' @("$PSScriptRoot\shell.ps1", 'python', "$PSScriptRoot\make-buildkit.py")
$apk = @("$PSScriptRoot\build-apk.ps1", '-Version', $Version, '-Code', $Code)
if ($Dev) { $apk += '-Dev' }
if ($Unsigned) { $apk += '-Unsigned' }
Step 'apk' $apk
Get-Content "$logs\build-apk.txt" -Tail 1
