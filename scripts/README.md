# Scripts de respaldo – Roker Perú S.A.

Esta carpeta contiene lo necesario para respaldar la base de datos PostgreSQL (`roker_bd`) de forma automática.

| Archivo | Para qué sirve |
|---|---|
| `InstalarRespaldoRoker.bat` | Instalador. Se ejecuta **una sola vez por equipo**: guarda la contraseña cifrada y genera `respaldo_local.ps1`. |
| `respaldo_local.ps1` | Script que crea el respaldo. Lo genera el instalador; no se edita a mano. |

## Cómo funciona

```
Backend (Spring Boot, @Scheduled, 23:50 todos los días)
        └─> respaldo_local.ps1
                └─> pg_dump  ─>  .zip  +  .sha256
```

- La tarea programada está en la clase `RespaldoProgramado.java` del backend, que ejecuta el script de PowerShell todos los días a las **11:50 p. m.** (hora de Lima).
- El script exporta la base con `pg_dump`, comprime el `.sql` en `.zip`, elimina el `.sql` y guarda la huella SHA-256 en un archivo `.sha256`.
- El nombre lleva fecha y hora (`roker_bd_AAAA-MM-DD_HHMM.zip`), así que ningún respaldo sobrescribe a otro.
- Los respaldos se guardan en la carpeta **`RespaldoBDRoker`**, al lado de la carpeta del proyecto y fuera del repositorio Git.
- El backend debe estar encendido a las 11:50 p. m.; si está apagado, ese día no se respalda.

## Requisitos
- Windows con PowerShell.
- PostgreSQL instalado, con la base `roker_bd`.
- El script ubica `pg_dump.exe` a partir del servicio de PostgreSQL o del `PATH`.

## Instalación (una vez por equipo)
1. Ejecutar `InstalarRespaldoRoker.bat` con doble clic.
2. Escribir la contraseña del usuario `postgres`. Se guarda cifrada en `RespaldoBDRoker\pg_pass.txt`.
3. Verificar que aparezca `OK: Respaldo creado en ...`. Si falla, revisar la sección *Problemas frecuentes*.
4. En el archivo `.env` del backend (carpeta `backend`), agregar la ruta del script, usando `/` y no `\`:
   ```
   RESPALDO_SCRIPT=D:/RUTA/AL/PROYECTO/scripts/respaldo_local.ps1
   ```
   En Tomcat, definir la misma variable en `bin/setenv.bat`:
   ```
   set "RESPALDO_SCRIPT=D:/RUTA/AL/PROYECTO/scripts/respaldo_local.ps1"
   ```
5. Iniciar el backend.

> **Importante:** la contraseña cifrada solo puede leerla el mismo usuario de Windows y en el mismo equipo donde se ejecutó el instalador. Cada persona que despliegue el proyecto debe ejecutarlo en su equipo. El backend también debe iniciarse con ese mismo usuario.

> Si el instalador creó la tarea de Windows `RespaldoDiarioRokerBD`, elimínela para evitar dos respaldos por noche:
> `schtasks /delete /tn "RespaldoDiarioRokerBD" /f` (consola como administrador).

## Prueba manual
```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File ".\scripts\respaldo_local.ps1"
```
Debe mostrar `OK: Respaldo creado en ...` y aparecer un `.zip` y un `.sha256` en `RespaldoBDRoker`.

### Verificar la integridad
```powershell
(Get-FileHash .\RespaldoBDRoker\ARCHIVO.zip -Algorithm SHA256).Hash
Get-Content .\RespaldoBDRoker\ARCHIVO.zip.sha256
```
Los dos valores deben ser iguales.

## Restauración
Para probar el respaldo sin tocar la base real, se usa una base temporal. Ajustar `$PG` a la carpeta `bin` de PostgreSQL:

```powershell
$PG = "D:\ANDREA\PostgreSQL\bin"
Expand-Archive .\RespaldoBDRoker\ARCHIVO.zip -DestinationPath "$env:TEMP\restauracion" -Force
& "$PG\createdb.exe" -U postgres roker_bd_prueba
& "$PG\psql.exe" -U postgres -d roker_bd_prueba -v ON_ERROR_STOP=1 -f "$env:TEMP\restauracion\ARCHIVO.sql"
& "$PG\psql.exe" -U postgres -d roker_bd_prueba -c "\dt"
& "$PG\dropdb.exe" -U postgres roker_bd_prueba
```
Si aparece la lista de tablas, el respaldo es válido.

En una restauración real: detener la aplicación, crear la base `roker_bd` y cargar el `.sql` con `psql` como en el ejemplo, pero sobre `roker_bd`.

## Problemas frecuentes

| Mensaje o síntoma | Causa y solución |
|---|---|
| `No se encontro pg_dump.exe` | PostgreSQL está instalado en otra ruta. Revisar la ruta del servicio o ajustar `$PG_DUMP` en el `.bat` y ejecutarlo de nuevo. |
| `password authentication failed` | La contraseña guardada no es la de `postgres`. Ejecutar el `.bat` otra vez. |
| `database "roker_bd" does not exist` | El nombre de la base es distinto. Cambiar `$DB_NAME` en el `.bat` y ejecutarlo de nuevo. |
| `Could not resolve placeholder 'RESPALDO_SCRIPT'` | Falta la línea `RESPALDO_SCRIPT=` en el `.env` del backend. |
| `Respaldo cancelado: no existe el script` | La ruta de `RESPALDO_SCRIPT` está mal. Usar `/` y el nombre exacto. |
| El respaldo falla solo desde el backend | El backend no corre con el mismo usuario de Windows que ejecutó el instalador. |

## Qué NO subir a GitHub
- `.env`
- `RespaldoBDRoker/` (contiene `pg_pass.txt` y los respaldos)

## Limitaciones conocidas
- Los respaldos se guardan en el mismo equipo. Se recomienda mantener una **copia externa** (USB, otro equipo o nube).
- No hay depuración automática: eliminar a mano los respaldos antiguos para no llenar el disco.
- La prueba de restauración es manual.
