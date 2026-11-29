$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $projectRoot
try {
    npm.cmd run build:android
    if ($LASTEXITCODE -ne 0) { throw 'Android build failed' }
    Write-Output 'APK: android\app\build\outputs\apk\release\app-release.apk'
} finally { Pop-Location }
