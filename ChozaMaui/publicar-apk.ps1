# Genera la APK firmada de produccion de Choza POS (ver docs\apk-produccion.md).
#
# Uso:
#   .\publicar-apk.ps1                          primera version
#   .\publicar-apk.ps1 -Codigo 2 -Version 1.0.1 actualizacion (el codigo debe subir SIEMPRE)
param(
    [int]$Codigo = 0,        # numero interno de version (Android exige que suba en cada actualizacion)
    [string]$Version = ""    # version que se muestra en la app, por ejemplo 1.0.1
)

$ErrorActionPreference = "Stop"

# La llave de firma y su clave viven FUERA del repositorio, en la carpeta del usuario.
$carpeta = Join-Path $env:USERPROFILE ".lachoza\apk"
$llave   = Join-Path $carpeta "lachoza-release.keystore"
$claves  = Join-Path $carpeta "firma.env"
if (-not (Test-Path $llave) -or -not (Test-Path $claves)) {
    throw "Falta la llave de firma en $carpeta. Mira docs\apk-produccion.md."
}
foreach ($linea in Get-Content $claves) {
    if ($linea -match '^\s*([A-Z_]+)\s*=\s*(.+?)\s*$') { Set-Item -Path ("env:" + $Matches[1]) -Value $Matches[2] }
}

$sdk = $env:ANDROID_HOME
if (-not $sdk -and (Test-Path "C:\Android\sdk")) { $sdk = "C:\Android\sdk" }

$parametros = @(
    "publish", (Join-Path $PSScriptRoot "ChozaMaui.csproj"),
    "-c", "Release", "-f", "net10.0-android",
    "-p:AndroidPackageFormat=apk",
    "-p:AndroidKeyStore=true",
    "-p:AndroidSigningKeyStore=$llave",
    "-p:AndroidSigningKeyAlias=lachoza",
    "-p:AndroidSigningKeyPass=env:LACHOZA_FIRMA_CLAVE",
    "-p:AndroidSigningStorePass=env:LACHOZA_FIRMA_CLAVE",
    "-nologo", "-v", "q"
)
if ($sdk)          { $parametros += "-p:AndroidSdkDirectory=$sdk" }
if ($Codigo -gt 0) { $parametros += "-p:ApplicationVersion=$Codigo" }
if ($Version)      { $parametros += "-p:ApplicationDisplayVersion=$Version" }

& dotnet @parametros
if ($LASTEXITCODE -ne 0) { throw "La compilacion fallo." }

$apk = Get-ChildItem (Join-Path $PSScriptRoot "bin\Release") -Recurse -Filter "*-Signed.apk" |
       Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $apk) { throw "No se encontro la APK firmada." }

$destino = Join-Path ([Environment]::GetFolderPath("Desktop")) "Choza POS.apk"
Copy-Item $apk.FullName $destino -Force
Write-Host ("APK lista: {0} ({1:N1} MB)" -f $destino, ($apk.Length / 1MB))
