@echo off
title Instalador de Respaldo Local - Roker Peru S.A.
set "SCRIPT_DIR=%~dp0"
set "SCRIPT_FILE=%SCRIPT_DIR%respaldo_local.ps1"

:: Calcular la ruta "al lado del proyecto" llamada RespaldoBDRoker
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "Join-Path (Split-Path (Split-Path '%SCRIPT_DIR:~0,-1%' -Parent) -Parent) 'RespaldoBDRoker'"`) do set "BACKUP_DIR=%%i"

echo ========================================================
echo   INSTALADOR DE RESPALDO AUTOMATICO - ROKER PERU S.A.
echo ========================================================
echo Carpeta de respaldos: %BACKUP_DIR%
echo.

:: 1. Crear carpeta RespaldoBDRoker al lado del proyecto
mkdir "%BACKUP_DIR%" 2>nul

:: 2. Pedir y guardar contraseña cifrada de PostgreSQL
echo [1/3] Guardando credencial cifrada de PostgreSQL...
powershell -NoProfile -Command "Read-Host -AsSecureString 'Ingresa la contrasena del usuario postgres' | ConvertFrom-SecureString | Set-Content '%BACKUP_DIR%\pg_pass.txt'"

:: 3. Generar el script PowerShell portable
echo [2/3] Creando script en %SCRIPT_FILE%...
(
echo $DB_NAME    = "roker_bd"
echo $SCRIPT_DIR = Split-Path -Parent $MyInvocation.MyCommand.Path
echo $PARENT_DIR = Split-Path -Parent ^(Split-Path -Parent $SCRIPT_DIR^)
echo $BACKUP_DIR = Join-Path $PARENT_DIR "RespaldoBDRoker"
echo $PASS_FILE  = Join-Path $BACKUP_DIR "pg_pass.txt"
echo $FECHA      = Get-Date -Format "yyyy-MM-dd_HHmm"
echo.
echo # Autodetectar pg_dump.exe en cualquier version de PostgreSQL
echo $svc = Get-CimInstance Win32_Service ^| Where-Object Name -like "postgresql*" ^| Select-Object -First 1
echo if ^($svc^) { $PG_DUMP = Join-Path ^(Split-Path -Parent $svc.PathName.Split^([char]34^)[1]^) "pg_dump.exe" }
echo if ^(-not $PG_DUMP -or -not ^(Test-Path $PG_DUMP^)^) { $PG_DUMP = ^(Get-Command pg_dump.exe -ErrorAction SilentlyContinue^).Source }
echo if ^(-not $PG_DUMP^) { Write-Error "No se encontro pg_dump.exe"; exit 1 }

echo.
echo New-Item -ItemType Directory -Path $BACKUP_DIR -Force ^| Out-Null
echo $sec = Get-Content $PASS_FILE ^| ConvertTo-SecureString
echo $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto^([Runtime.InteropServices.Marshal]::SecureStringToBSTR^($sec^)^)
echo.
echo $SQL = Join-Path $BACKUP_DIR "${DB_NAME}_$FECHA.sql"
echo $ZIP = Join-Path $BACKUP_DIR "${DB_NAME}_$FECHA.zip"
echo.
echo ^& $PG_DUMP -U postgres -d $DB_NAME -f $SQL
echo.
echo if ^($LASTEXITCODE -eq 0^) {
echo     Compress-Archive -Path $SQL -DestinationPath $ZIP -Force
echo     Remove-Item $SQL -Force
echo     ^(Get-FileHash $ZIP -Algorithm SHA256^).Hash ^| Out-File "$ZIP.sha256"
echo     Write-Output "OK: Respaldo creado en $ZIP"
echo } else {
echo     Write-Error "Error al ejecutar pg_dump."
echo     exit 1
echo }
echo $env:PGPASSWORD = ""
) > "%SCRIPT_FILE%"

:: 4. Programar tarea diaria a las 23:50 y ejecutar primera prueba
echo [3/3] Programando tarea diaria (11:50 p. m.) y ejecutando prueba...
schtasks /create /tn "RespaldoDiarioRokerBD" /tr "powershell.exe -NoProfile -ExecutionPolicy Bypass -File \"%SCRIPT_FILE%\"" /sc daily /st 23:50 /f >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT_FILE%"

echo.
echo ========================================================
echo   LISTO. Revisa la carpeta: %BACKUP_DIR%
echo ========================================================
pause