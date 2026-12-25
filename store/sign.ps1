# Builds the bundle for the store and signs it with your own key.
# keytool and jarsigner ask for the password themselves: it is never saved and never shown.
param([string]$Key = "$HOME\kalt-eh-keys\upload.jks")
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$alias = 'upload'

function Assert-Success($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed." } }

if (-not (Test-Path $Key)) {
    New-Item -ItemType Directory -Force (Split-Path $Key) | Out-Null
    Write-Host "No key yet. Choose a password for a new one and keep it somewhere safe."
    & keytool -genkeypair -keystore $Key -alias $alias -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=Kalt Eh'
    Assert-Success 'Making the key'
}

Push-Location $root
try {
    & .\gradlew.bat :app:bundleRelease -Pstore -q
    Assert-Success 'The build'
} finally { Pop-Location }

$version = [regex]::Match((Get-Content "$root\app\build.gradle.kts" -Raw), 'versionName = "([^"]+)"').Groups[1].Value
$signed = "$PSScriptRoot\kalt-eh-$version.aab"
$tries = 3
foreach ($try in 1..$tries) {
    Write-Host "Type the password of the key to sign (try $try of $tries)."
    & jarsigner -keystore $Key -signedjar $signed "$root\app\build\outputs\bundle\release\app-release.aab" $alias
    if ($LASTEXITCODE -eq 0) { break }
}
Assert-Success 'Signing'
& jarsigner -verify $signed | Out-Null
Assert-Success 'Checking the signature'
Write-Host "Ready to upload: $signed"
