# Respaldo de La Choza: la base de datos (ventas, clientes, facturas...) y la llave maestra.
# Ejecutar con el sistema encendido (Docker Desktop abierto):   .\docker\respaldo.ps1
# Para programarlo cada dia: Programador de tareas de Windows -> ejecutar este script.
param(
    [string]$Destino = "C:\LaChoza\respaldos",   # carpeta donde se guardan (mejor en otro disco o en la nube)
    [int]$Conservar = 30                          # cuantos respaldos conservar
)

$ErrorActionPreference = "Stop"
$fecha = Get-Date -Format "yyyy-MM-dd_HH-mm"
$carpeta = Join-Path $Destino $fecha
New-Item -ItemType Directory -Force $carpeta | Out-Null

# 1) Base de datos (formato comprimido de PostgreSQL)
docker exec lachoza-db sh -c "pg_dump -U lachoza -d lachoza -Fc -f /tmp/respaldo.dump"
if ($LASTEXITCODE -ne 0) { throw "No se pudo respaldar la base de datos. Esta encendido el sistema?" }
docker cp lachoza-db:/tmp/respaldo.dump (Join-Path $carpeta "base-de-datos.dump") | Out-Null
docker exec lachoza-db rm -f /tmp/respaldo.dump

# 2) Llave maestra (sin ella no se pueden leer la firma electronica ni la clave del correo guardadas)
docker cp lachoza-api:/datos/clave-maestra.key (Join-Path $carpeta "clave-maestra.key") | Out-Null

# 3) Se borran los respaldos mas viejos
Get-ChildItem $Destino -Directory | Sort-Object Name -Descending | Select-Object -Skip $Conservar | Remove-Item -Recurse -Force

$tam = (Get-ChildItem $carpeta -Recurse -File | Measure-Object Length -Sum).Sum / 1KB
Write-Host ("Respaldo listo: {0} ({1:N0} KB)" -f $carpeta, $tam)
Write-Host "Guarda una copia de esa carpeta FUERA de este computador (memoria USB o nube): contiene la llave maestra."
