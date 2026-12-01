# Restaura un respaldo de La Choza (base de datos y llave maestra).
# ATENCION: reemplaza TODOS los datos actuales por los del respaldo.
#   .\docker\restaurar.ps1 -Carpeta "C:\LaChoza\respaldos\2026-11-30_08-00"
param(
    [Parameter(Mandatory = $true)][string]$Carpeta,
    [switch]$SinPreguntar   # solo para automatizar: no pide confirmacion
)

$ErrorActionPreference = "Stop"
$dump  = Join-Path $Carpeta "base-de-datos.dump"
$llave = Join-Path $Carpeta "clave-maestra.key"
if (-not (Test-Path $dump)) { throw "No se encontro base-de-datos.dump en $Carpeta" }

if (-not $SinPreguntar) {
    $r = Read-Host "Esto REEMPLAZA los datos actuales por los del respaldo. Escribe SI para continuar"
    if ($r -ne "SI") { Write-Host "Cancelado."; exit 0 }
}

docker compose stop web api
docker cp $dump lachoza-db:/tmp/respaldo.dump | Out-Null
docker exec lachoza-db pg_restore -U lachoza -d lachoza --clean --if-exists --no-owner /tmp/respaldo.dump
docker exec lachoza-db rm -f /tmp/respaldo.dump

if (Test-Path $llave) {
    docker cp $llave lachoza-api:/datos/clave-maestra.key | Out-Null
}
docker compose start api web
Write-Host "Restauracion terminada. Espera un minuto a que el sistema vuelva a estar disponible."
