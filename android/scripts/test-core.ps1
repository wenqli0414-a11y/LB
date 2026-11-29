$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $projectRoot
try {
    npm.cmd run test:core
    if ($LASTEXITCODE -ne 0) { throw 'Core checks failed' }
} finally { Pop-Location }
