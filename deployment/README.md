# ROKER PERU S.A. – Despliegue del sistema

## 1. Descripción

Este documento describe el procedimiento para desplegar la aplicación web de ROKER PERU S.A. en un entorno Windows utilizando Apache Tomcat 11.

El sistema está compuesto por:

- **Frontend:** aplicación React compilada con Vite y publicada como archivos estáticos.
- **Backend:** API REST desarrollada con Spring Boot y empaquetada como archivo WAR.
- **Base de datos:** PostgreSQL, utilizando la base de datos `roker_bd`.

El frontend y el backend se alojan en el mismo servidor Tomcat y utilizan el puerto 8080.

## 2. Estructura del paquete de despliegue

El paquete `Roker_Peru.zip` contiene:

```text
deployment/
├── README.md
├── api.war
└── ROOT/
    ├── index.html
    └── assets/
```

- `ROOT/`: contiene los archivos compilados del frontend.
- `api.war`: contiene el backend Spring Boot. Tomcat lo publica bajo el contexto `/api`.
- `README.md`: contiene las instrucciones de despliegue y configuración.

**Importante:** los archivos de respaldo de PostgreSQL se generan por separado y no forman parte de este paquete de despliegue.

## 3. Requisitos previos

Antes de iniciar la instalación, verificar que el equipo tenga:

- Windows de 64 bits.
- JDK 25.
- Apache Tomcat 11, distribución ZIP de 64 bits.
- PostgreSQL instalado y la base de datos `roker_bd` creada.
- Puerto 8080 disponible.
- Cuenta Gmail con verificación en dos pasos y contraseña de aplicación, si se utilizará el envío de correos.
- Herramientas de PostgreSQL, incluyendo `pg_dump`, para los respaldos.
- En el repositorio, el frontend compilado está en `deployment/ROOT/` y los scripts de respaldo en `scripts/` en la raíz.
- Para armar el paquete, ejecutar `.\mvnw.cmd clean package` desde `backend/`. Copiar el WAR generado en `backend/target/` como `api.war` al directorio de despliegue y reunir allí `ROOT/` y los scripts de respaldo.

## 4. Configuración del servidor

### 4.1. Variables de entorno

Crear el archivo `setenv.bat` dentro de la carpeta `bin` de Tomcat.

Configurar las variables necesarias para el funcionamiento del sistema:

```bat
set "JAVA_HOME=C:\Program Files\Java\jdk-25.0.4"
set "ROKER_DB_PASSWORD=TU_CLAVE"
set "JWT_SECRET=TU_SECRETO_JWT"
set "MAIL_USERNAME=TU_CORREO"
set "MAIL_PASSWORD=TU_CLAVE_DE_APLICACION"
set "RESPALDO_SCRIPT=C:\ruta\respaldo_local.ps1"

set "CATALINA_OPTS=-Xms512m -Xmx2048m"
```

Reemplazar los valores de ejemplo por las rutas y credenciales correspondientes al equipo.

**Seguridad:** no compartir el archivo `setenv.bat` con credenciales reales ni publicarlo en el repositorio.

### 4.2. Base de datos

Verificar que PostgreSQL esté iniciado y que exista la base de datos `roker_bd` con su estructura y datos iniciales.

La aplicación utiliza las variables de configuración definidas para establecer la conexión con PostgreSQL.

## 5. Procedimiento de despliegue

1. Descomprimir Apache Tomcat 11 en una ubicación accesible, por ejemplo `C:\Tomcat11`.
2. Ingresar a la carpeta `webapps` de Tomcat.
3. Retirar la aplicación `ROOT` predeterminada y las versiones anteriores del sistema, si existen.
4. Copiar la carpeta `ROOT/` y el archivo `api.war` dentro de `webapps`.
5. Crear y configurar `setenv.bat` dentro de la carpeta `bin`.
6. Iniciar Tomcat desde la carpeta `bin` ejecutando:

```bat
catalina.bat run
```

Una vez iniciado el servidor, Tomcat publicará el frontend en la raíz y el backend bajo el contexto `/api`.

## 6. Acceso y verificación

Comprobar que los componentes estén disponibles:

| Componente | Dirección |
|---|---|
| Frontend | `http://localhost:8080/` |
| Backend | `http://localhost:8080/api` |

Verificar:

- Que la página principal del frontend cargue correctamente.
- Que el backend inicie sin errores.
- Que la conexión con PostgreSQL se establezca correctamente.
- Que el inicio de sesión y las funciones principales respondan.
- Que el envío de correos funcione si se configuraron las credenciales SMTP.

## 7. Respaldos de la base de datos

El sistema cuenta con un respaldo automático diario de la base de datos PostgreSQL `roker_bd`.

El backend ejecuta una tarea programada mediante `@Scheduled` a las **11:50 p. m.** Esta tarea invoca el script de PowerShell indicado en la variable `RESPALDO_SCRIPT`.

El procedimiento:

1. Exporta la estructura y los datos de PostgreSQL mediante `pg_dump`, generando un archivo SQL.
2. Comprime el archivo SQL en formato ZIP.
3. Genera una huella SHA-256 del archivo comprimido y la guarda en un archivo `.sha256`.
4. Almacena los archivos en la carpeta `RespaldoBDRoker`, fuera del repositorio Git.

Los archivos incluyen fecha y hora en su nombre para evitar sobrescribir respaldos anteriores.

### Configuración inicial del respaldo

Ejecutar una vez por equipo el instalador `InstalarRespaldoRoker.bat`, que solicita la contraseña del usuario PostgreSQL y la almacena cifrada para el usuario de Windows correspondiente.

Después, configurar la variable `RESPALDO_SCRIPT` con la ruta del script de respaldo.

**Nota:** la contraseña cifrada solo puede ser utilizada por el mismo usuario de Windows y en el mismo equipo donde se generó.

### Verificación y restauración

Comprobar la integridad del respaldo comparando el hash SHA-256 calculado con el valor guardado en el archivo `.sha256`.

También se deben realizar pruebas periódicas de restauración en una base de datos temporal para verificar que la información pueda recuperarse.

## 8. Paquete de distribución e integridad

Para generar el paquete de despliegue desde la carpeta que contiene `ROOT/`, `api.war` y `README.md`, ejecutar:

```powershell
Compress-Archive -Path ROOT, api.war, README.md -DestinationPath Roker_Peru.zip -Force
```

Calcular la huella SHA-256 del paquete:

```powershell
Get-FileHash .\Roker_Peru.zip -Algorithm SHA256
```

Conservar el valor obtenido para verificar posteriormente que el archivo distribuido no haya sufrido modificaciones accidentales.

**Importante:** esta huella corresponde al paquete de despliegue. Los respaldos de PostgreSQL generan sus propios archivos ZIP y SHA-256 de manera independiente.