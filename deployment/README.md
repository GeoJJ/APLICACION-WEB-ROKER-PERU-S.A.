# Despliegue de ROKER PERU S.A. – Apache Tomcat 11

## 1. Descripción

Este directorio contiene los archivos necesarios para desplegar la aplicación web **ROKER PERU S.A.** utilizando Apache Tomcat 11.

La implementación integra los dos componentes principales del sistema:

- **Frontend:** aplicación desarrollada con React y Vite, compilada y desplegada bajo el contexto raíz (`ROOT`).
- **Backend:** API REST desarrollada con Java y Spring Boot, empaquetada en formato WAR y desplegada como `api.war`.

La aplicación utiliza PostgreSQL como sistema gestor de base de datos. Asimismo, incorpora mecanismos de registro y auditoría mediante Logback para facilitar el seguimiento de las operaciones y el control del funcionamiento del sistema, y un respaldo automático diario de la base de datos.

## 2. Estructura de los archivos

```text
deployment/
├── README.md
├── api.war
├── ROOT/
│   ├── index.html
│   └── assets/
└── scripts/
    ├── README.md
    └── InstalarRespaldoRoker.bat
```

- `api.war`: archivo empaquetado del backend.
- `ROOT/`: archivos compilados del frontend.
- `scripts/`: instalador del respaldo automático de la base de datos (ver sección 4.5).
- `README.md`: instrucciones de instalación y despliegue.

## 3. Requisitos previos

Antes de iniciar el despliegue, se requiere:

- Java JDK 24.
- Apache Tomcat 11 (distribución ZIP de 64 bits).
- PostgreSQL instalado y configurado.
- Base de datos `roker_bd` previamente creada y preparada.
- Cuenta de Gmail con **verificación en 2 pasos** activada y una **contraseña de aplicación** de 16 caracteres (para el envío automático de comprobantes en PDF).
- Windows con PowerShell (para el respaldo automático) y la carpeta `bin` de PostgreSQL con `pg_dump.exe`.
- Archivos `ROOT/`, `api.war` y `scripts/` incluidos en este directorio.

## 4. Procedimiento de despliegue

### 4.1. Descargar e instalar Apache Tomcat

1. Descargar Apache Tomcat 11 desde su [página oficial](https://tomcat.apache.org/download-11.cgi).
2. Seleccionar la distribución ZIP de 64 bits para Windows.
3. Descomprimir el archivo en una ubicación accesible, por ejemplo:

```text
C:\Program Files\Apache Software Foundation\Tomcat 11.0
```

Se recomienda utilizar la distribución ZIP para gestionar el servidor mediante sus scripts de ejecución.

### 4.2. Preparar el directorio de aplicaciones

Ingresar al directorio:

```text
C:\Program Files\Apache Software Foundation\Tomcat 11.0\webapps
```

Eliminar la aplicación ROOT predeterminada de Tomcat y las versiones anteriores de la aplicación, si existen.

Copiar los siguientes elementos desde este directorio de despliegue:

```text
ROOT/
api.war
```

La estructura final debe quedar así:

```text
webapps/
├── ROOT/
└── api.war
```

Tomcat desplegará el frontend en el contexto raíz y el backend bajo el contexto `/api`.

### 4.3. Configurar las variables de entorno

Ingresar al directorio `bin` de Tomcat:

```text
C:\Program Files\Apache Software Foundation\Tomcat 11.0\bin
```

Crear un archivo denominado `setenv.bat` y configurar las variables necesarias para el funcionamiento del backend.

Ejemplo de configuración:

```bat
set "JAVA_HOME=C:\Program Files\Java\jdk-25.0.4"

set "ROKER_DB_PASSWORD=TU_CONTRASEÑA"
set "JWT_SECRET=CLAVE_JWT"
set "MAIL_USERNAME=TU_CORREO@gmail.com"
set "MAIL_PASSWORD=TU_CONTRASEÑA_DE_APLICACION"
set "RESPALDO_SCRIPT=C:/RUTA/deployment/scripts/respaldo_local.ps1"

set "CATALINA_OPTS=%CATALINA_OPTS% -Xms512m -Xmx2048m"
```

**Importante:**

- Verificar que `JAVA_HOME` corresponda a la ubicación real del JDK instalado.
- Reemplazar `ROKER_DB_PASSWORD` por la contraseña correspondiente al usuario de PostgreSQL.
- `JWT_SECRET`: clave secreta utilizada para la generación y validación de tokens JWT.
- `MAIL_USERNAME`: dirección de Gmail desde la cual el sistema enviará los correos con comprobantes.
- `MAIL_PASSWORD`: contraseña de aplicación de 16 caracteres generada desde la cuenta de Google con la verificación en 2 pasos activada. La contraseña habitual de Gmail no funciona.
- `RESPALDO_SCRIPT`: ruta del script `respaldo_local.ps1` que ejecuta el respaldo diario. Se usa `/` en lugar de `\`. Es **obligatoria**: si no se define, la aplicación no inicia. El archivo lo genera el instalador de la sección 4.5.
- `CATALINA_OPTS`: establece los parámetros de memoria de la máquina virtual Java:
  - `-Xms512m`: asigna 512 MB como tamaño inicial del heap.
  - `-Xmx2048m`: establece 2048 MB como tamaño máximo del heap.
- Configurar las demás variables requeridas por el backend, si corresponde.
- No compartir ni subir el archivo `setenv.bat` con credenciales reales al repositorio.

### 4.4. Configuración del sistema de registros

El backend utiliza **Logback** para generar registros de ejecución y auditoría. Su configuración se encuentra en el archivo `logback-spring.xml`, incluido en los recursos del proyecto.

Se utiliza una propiedad denominada `LOG_DIR` para definir automáticamente el directorio de almacenamiento:

```xml
<property name="LOG_DIR" value="${catalina.base:-.}/logs"/>
```

Esta configuración permite utilizar diferentes ubicaciones según el entorno de ejecución:

- **Ejecución desde IntelliJ IDEA:** utiliza el directorio local `./logs`, cuando la propiedad `catalina.base` no está definida.
- **Ejecución desde Apache Tomcat:** utiliza automáticamente el directorio `logs` correspondiente a la instancia de Tomcat.

No es necesario declarar manualmente `catalina.base` en `setenv.bat`, ya que Tomcat proporciona esta propiedad durante el inicio.

Los archivos generados son:

| Archivo | Descripción |
|---|---|
| `roker-peru.log` | Registra eventos técnicos de la aplicación, mensajes de ejecución, consultas SQL configuradas y errores. |
| `auditoria.log` | Registra eventos relevantes del sistema, como operaciones de negocio y actividades de seguridad. |

**Configuración de rotación de archivos:**

- Tamaño máximo por archivo: 10 MB.
- Registros técnicos: conservación de hasta 30 días.
- Registros de auditoría: conservación de hasta 90 días.
- Límite de almacenamiento: 1 GB para registros técnicos y 500 MB para auditoría.
- Los archivos antiguos se comprimen en formato `.gz`.

Además de los registros generados por Logback, Tomcat dispone de sus propios registros de acceso HTTP, ubicados en:

```text
C:\Program Files\Apache Software Foundation\Tomcat 11.0\logs
```

Estos permiten consultar las solicitudes recibidas, los métodos HTTP, las rutas solicitadas y los códigos de respuesta.

De esta manera, se cuenta con tres fuentes de información complementarias:

1. **Registros técnicos:** permiten identificar errores y eventos internos de la aplicación.
2. **Registros de auditoría:** permiten realizar el seguimiento de operaciones importantes del sistema.
3. **Registros de acceso HTTP de Tomcat:** permiten revisar las solicitudes realizadas por los clientes y sus respectivas respuestas.

### 4.5. Configurar el respaldo automático de la base de datos

El backend respalda la base de datos `roker_bd` todos los días a las **11:50 p. m.** (hora de Lima) mediante una tarea programada interna (`@Scheduled` de Spring), que ejecuta el script de PowerShell `respaldo_local.ps1`. El script usa `pg_dump`, comprime el resultado en `.zip` y genera su huella SHA-256 en un archivo `.sha256`.

Instalación (una sola vez por equipo):

1. Con PostgreSQL en ejecución, abrir la carpeta `scripts/` y ejecutar `InstalarRespaldoRoker.bat` con doble clic.
2. Escribir la contraseña del usuario `postgres`. Se guarda **cifrada** (solo la puede descifrar el mismo usuario de Windows y en el mismo equipo).
3. Verificar que aparezca el mensaje `OK: Respaldo creado en ...`.
4. Comprobar que `RespaldoBDRoker` contenga un `.zip` y un `.sha256`.
5. Confirmar que `RESPALDO_SCRIPT` de `setenv.bat` apunte al `respaldo_local.ps1` generado en `scripts/`.

Consideraciones:

- La carpeta `RespaldoBDRoker` se crea dos niveles por encima de `scripts/`; si `scripts/` está en `deployment/`, queda junto a la carpeta `deployment`, fuera del paquete.
- El instalador y Tomcat deben ejecutarse con el **mismo usuario de Windows**; de lo contrario no se puede descifrar la contraseña y el respaldo falla.
- La aplicación debe estar encendida a las 11:50 p. m.; si está apagada, ese día no se respalda.
- No existe depuración automática: se recomienda eliminar manualmente los respaldos con más de 30 días y mantener una copia externa (USB, otro equipo o nube).
- No subir `RespaldoBDRoker/` ni `pg_pass.txt` al repositorio.
- Si el instalador creó la tarea de Windows `RespaldoDiarioRokerBD`, eliminarla para evitar dos respaldos por noche: `schtasks /delete /tn "RespaldoDiarioRokerBD" /f` (consola como administrador).

### 4.6. Iniciar el servidor Apache Tomcat

Para iniciar el servidor y visualizar los registros de ejecución, se utiliza el script `catalina.bat` en modo consola.

1. Abrir el Símbolo del sistema (CMD).
2. Acceder al directorio `bin` de Apache Tomcat mediante el siguiente comando:

```cmd
cd /d "C:\Program Files\Apache Software Foundation\Tomcat 11.0\bin"
```

3. Ejecutar el servidor mediante:

```cmd
catalina.bat run
```

4. Esperar a que Tomcat complete el proceso de inicio y despliegue de las aplicaciones.

**Importante:** mantener abierta la ventana de CMD mientras se utiliza el sistema. Al ejecutar `catalina.bat run`, los registros del servidor se muestran directamente en la consola. Si se cierra la ventana o se detiene el proceso, el servidor dejará de funcionar.

Para detener el servidor, utilizar la combinación `Ctrl + C` en la consola.

### 4.7. Verificar el inicio del servidor

Durante el inicio, se deben visualizar los datos de configuración de Tomcat, incluyendo las rutas `CATALINA_BASE`, `CATALINA_HOME` y `JRE_HOME`.

También se debe comprobar que:

- Las aplicaciones `ROOT` y `api` se hayan desplegado correctamente.
- Spring Boot complete su inicialización.
- Se establezca correctamente la conexión con PostgreSQL.
- No aparezcan errores relacionados con las variables de entorno (incluida `RESPALDO_SCRIPT`) o la configuración de Logback.
- Se generen los archivos `roker-peru.log` y `auditoria.log` en el directorio de registros correspondiente.

### 4.8. Acceder al sistema

Una vez iniciado correctamente el servidor, abrir el navegador e ingresar a:

**Aplicación web (Frontend):**

```text
http://localhost:8080/
```

Para verificar el backend, utilizar un endpoint existente de la API, ya que la ruta raíz `/api/` no necesariamente devuelve una respuesta válida.

## 5. Arquitectura del despliegue

La implementación utiliza Apache Tomcat como servidor de aplicaciones, alojando tanto el frontend compilado como el backend empaquetado en formato WAR.

```text
              USUARIO
                 |
                 v
          NAVEGADOR WEB
                 |
                 v
       APACHE TOMCAT 11
           Puerto 8080
                 |
          +------+------+
          |             |
          v             v
      FRONTEND       BACKEND
        ROOT/         api.war
      React/Vite    Spring Boot
          |             |
          |             v
          |         PostgreSQL
          |          roker_bd
          |             |
          |             v
          |     RESPALDO DIARIO 23:50
          |     (@Scheduled + pg_dump)
          |             |
          |             v
          |      RespaldoBDRoker
          |      (.zip + .sha256)
          |
          +-------------+

                 |
                 v
          SISTEMA DE LOGS
                 |
       +---------+---------+
       |         |         |
       v         v         v
    Logback  Auditoría  Access Log
    Técnico             Tomcat
```

## 6. Verificación del despliegue

Para comprobar la correcta implementación se realizaron las siguientes verificaciones:

- Inicio del servidor Apache Tomcat 11.
- Configuración de los parámetros de memoria de la JVM mediante `CATALINA_OPTS`.
- Despliegue del frontend mediante el contexto raíz `ROOT`.
- Despliegue del backend mediante el archivo `api.war`.
- Acceso a la aplicación desde el navegador.
- Verificación del funcionamiento de los servicios del backend.
- Comprobación de la conexión con la base de datos PostgreSQL.
- Comprobación del envío de correos con comprobantes en PDF mediante Gmail SMTP.
- Generación de registros técnicos y de auditoría mediante Logback.
- Verificación de los registros de acceso HTTP generados por Tomcat.
- Comprobación de la configuración de memoria de la JVM mediante herramientas de diagnóstico de Java.
- Consulta del panel de Monitoreo del gerente general (estado de salud, memoria, disco y errores 5xx).
- Ejecución del respaldo de la base de datos y comprobación del `.zip` y su huella `.sha256`.
- Prueba de restauración del respaldo en una base de datos temporal.

## 7. Empaquetado y verificación de integridad

Para facilitar la distribución de la aplicación, se generó un paquete comprimido en formato ZIP que contiene los archivos necesarios para realizar el despliegue.

El paquete incluye:

- `ROOT/`: archivos compilados del frontend.
- `api.war`: backend empaquetado.
- `scripts/`: instalador del respaldo (`InstalarRespaldoRoker.bat`) y su documentación.
- `README.md`: documentación del procedimiento de despliegue.

La generación del paquete se realizó mediante PowerShell:

```powershell
Compress-Archive -Path ROOT, api.war, scripts, README.md -DestinationPath Roker_Peru.zip -Force
```

Posteriormente, se calculó el hash SHA-256 del archivo para obtener una huella digital que permita verificar su integridad:

```powershell
Get-FileHash .\Roker_Peru.zip -Algorithm SHA256
```

El valor SHA-256 obtenido se conserva como referencia para comprobar que el paquete distribuido mantiene su integridad y no ha sido alterado accidentalmente.

Para verificarlo nuevamente, se puede ejecutar el mismo comando y comparar el resultado con el hash registrado durante la generación del paquete.
