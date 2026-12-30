# Signs the release build with your own key and puts the result in dist/.
# Build it first:  .\gradlew.bat :app:assembleRelease
# The key's password is asked for here and is not stored anywhere.
param(
    [string]$Keystore = (Join-Path $HOME 'open300-release.jks'),
    [string]$OutDir = (Join-Path $PSScriptRoot '..\dist')
)
$ErrorActionPreference = 'Stop'

$build = Join-Path $PSScriptRoot '..\app\build\outputs\apk\release'
$unsigned = Join-Path $build 'app-release-unsigned.apk'
if (-not (Test-Path $unsigned)) { throw 'No release build found. Run .\gradlew.bat :app:assembleRelease first.' }
if (-not (Test-Path $Keystore)) { throw "No key found at $Keystore." }
$version = (Get-Content (Join-Path $build 'output-metadata.json') -Raw | ConvertFrom-Json).elements[0].versionName

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$tools = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object { [version]($_.Name -replace '-.*') } | Select-Object -Last 1
$apksigner = Join-Path $tools.FullName 'apksigner.bat'
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr' }

New-Item -ItemType Directory -Force $OutDir | Out-Null
$signed = Join-Path (Resolve-Path $OutDir) "open300-$version.apk"
& $apksigner sign --ks $Keystore --v4-signing-enabled false --out $signed $unsigned
if ($LASTEXITCODE -ne 0) { throw 'Signing failed.' }
& $apksigner verify --print-certs $signed
if ($LASTEXITCODE -ne 0) { throw 'The signed file did not pass its check.' }
Write-Host "`nReady: $signed"
Write-Host "SHA-256: $((Get-FileHash $signed -Algorithm SHA256).Hash.ToLower())"
