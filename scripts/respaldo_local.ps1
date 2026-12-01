$DB_NAME    = "roker_bd"
$SCRIPT_DIR = Split-Path -Parent $MyInvocation.MyCommand.Path
$PARENT_DIR = Split-Path -Parent (Split-Path -Parent $SCRIPT_DIR)
$BACKUP_DIR = Join-Path $PARENT_DIR "RespaldoBDRoker"
$PASS_FILE  = Join-Path $BACKUP_DIR "pg_pass.txt"
$FECHA      = Get-Date -Format "yyyy-MM-dd_HHmm"

# Autodetectar pg_dump.exe en cualquier version de PostgreSQL
$svc = Get-CimInstance Win32_Service | Where-Object Name -like "postgresql*" | Select-Object -First 1
if ($svc) { $PG_DUMP = Join-Path (Split-Path -Parent $svc.PathName.Split([char]34)[1]) "pg_dump.exe" }
if (-not $PG_DUMP -or -not (Test-Path $PG_DUMP)) { $PG_DUMP = (Get-Command pg_dump.exe -ErrorAction SilentlyContinue).Source }
if (-not $PG_DUMP) { Write-Error "No se encontro pg_dump.exe"; exit 1 }

New-Item -ItemType Directory -Path $BACKUP_DIR -Force | Out-Null
$sec = Get-Content $PASS_FILE | ConvertTo-SecureString
$env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))

$SQL = Join-Path $BACKUP_DIR "${DB_NAME}_$FECHA.sql"
$ZIP = Join-Path $BACKUP_DIR "${DB_NAME}_$FECHA.zip"

& $PG_DUMP -U postgres -d $DB_NAME -f $SQL

if ($LASTEXITCODE -eq 0) {
    Compress-Archive -Path $SQL -DestinationPath $ZIP -Force
    Remove-Item $SQL -Force
    (Get-FileHash $ZIP -Algorithm SHA256).Hash | Out-File "$ZIP.sha256"
    Write-Output "OK: Respaldo creado en $ZIP"
} else {
    Write-Error "Error al ejecutar pg_dump."
    exit 1
}
$env:PGPASSWORD = ""
