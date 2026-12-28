# Runs a command in the build shell:  .\scripts\shell.ps1 python scripts\make-buildkit.py --check
. "$PSScriptRoot\dev-env.ps1" 2>$null
$ErrorActionPreference = 'Continue'
$c = $args[0]; $rest = @($args | Select-Object -Skip 1)
& $c @rest
exit $LASTEXITCODE
