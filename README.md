# Roker Perú S.A. — Aplicación web

Aplicación para la comercialización de productos de bioseguridad y la gestión de servicios de limpieza, desinfección y atención especializada. Integra un portal público (catálogo, carrito y solicitudes de servicios) con módulos de administración, ventas, almacén, reparto y gerencia.

**Tecnologías:** React 19 + Vite (frontend), Spring Boot 4.1.1 con Spring Security y JWT (backend), PostgreSQL (base de datos), JasperReports y Apache POI (reportes en PDF y Excel).

## Roles
| Rol | Funciones principales |
|---|---|
| Administrador | Trabajadores y roles, productos, servicios, proveedores, personal de servicio e inventario |
| Gerente general | Resumen de gestión, reportes de inventario y ventas, monitoreo del sistema |
| Vendedor | Pedidos y solicitudes, asignación de personal y repartidores, ventas en mostrador |
| Almacenista | Stock, ingresos y ajustes, movimientos |
| Repartidor | Entregas asignadas, estados e historial |
| Cliente | Compras, solicitudes de servicios, perfil y comprobantes |

## Estructura del repositorio
```text
backend/        API REST (Spring Boot)
frontend/       Interfaz (React + Vite)
deployment/     Frontend compilado y descriptor web para Tomcat 11
scripts/        Instalador del respaldo automático de la base de datos
docs/javadoc/   Documentación Javadoc del backend
docs/img/       Imágenes de la documentación
```

## Documentación y pruebas

- El [Javadoc del backend](docs/javadoc/index.html) documenta los flujos principales, sus clases y métodos. La portada se genera a partir de `backend/src/main/javadoc/overview.html`.
- Las pruebas Java están en `backend/src/test/java/`. Para ejecutarlas, usa `.\mvnw.cmd test` desde `backend/` y configura una base de verificación separada para las pruebas que requieren PostgreSQL.
- En `pruebas_api/` están la colección y el entorno de Postman, junto con los resultados de una ejecución registrada. Importa ambos JSON de configuración y ajusta `baseUrl` a `http://localhost:8080/api` en Tomcat o `http://localhost:8080/roker-backend` en desarrollo. Ejecuta la colección en orden sobre una base de pruebas.

## Modelo de la base de datos
Base `roker_bd` en PostgreSQL, con 12 tablas:

| Tabla | Contenido |
|---|---|
| `usuario`, `rol` | Cuentas del sistema y sus roles |
| `clientes_presenciales` | Clientes atendidos en mostrador, identificados por su DNI, para registrar ventas presenciales sin cuenta de usuario |
| `producto`, `proveedores` | Catálogo de productos y sus proveedores |
| `movimientos_producto` | Ingresos y ajustes de inventario |
| `pedidos`, `detalle_pedido` | Pedidos de productos y su detalle |
| `servicios`, `ordenes_servicio` | Catálogo de servicios y solicitudes de servicio |
| `empleados_servicio`, `asignaciones` | Personal de servicio y su asignación a las órdenes |

## Ejecución local (resumen)
Requisitos: JDK 25, Node.js (`^20.19.0` o `>=22.12.0`), PostgreSQL en el puerto 5432 y Git.

1. Crear la base: `CREATE DATABASE roker_bd;`
2. En `backend`, copiar `.env.example` a `.env` y completar `ROKER_DB_PASSWORD`, `JWT_SECRET` y `RESPALDO_SCRIPT` según las indicaciones de despliegue.
3. Backend (desde `backend`): `.\mvnw.cmd -Dspring-boot.run.profiles=local spring-boot:run`
4. Frontend (desde `frontend`): `npm ci` y luego `npm run dev -- --host 127.0.0.1`
5. Abrir `http://127.0.0.1:5173`

## Seguridad
- Autenticación con JWT y contraseñas con BCrypt.
- Rutas protegidas por rol en frontend y backend.
- Credenciales y secretos mediante variables de entorno; el archivo `.env` no se sube al repositorio.

## Alcance actual
- El formulario de Contacto es simulado y no envía correos.
- Los pagos se registran como información del pedido; no hay cobros en línea.
- El respaldo de la base de datos es local, sin depuración automática ni copia externa.

## Monitoreo y respaldo

- El panel de gerencia muestra salud y métricas de Spring Boot Actuator. En Tomcat, el estado general está en `/api/actuator/health` y las métricas requieren el rol de gerente general.
- En `logs/` de Tomcat se consultan `roker-peru.log` y `auditoria.log`. En ejecución local los archivos se escriben en `logs/` del directorio de ejecución.
- En Windows, ejecuta `scripts/InstalarRespaldoRoker.bat` con PostgreSQL en marcha. El instalador guarda la contraseña cifrada para ese usuario y prepara `respaldo_local.ps1`. Configura `RESPALDO_SCRIPT` con la ruta absoluta de ese script. Tomcat debe ejecutarse con el mismo usuario de Windows.
- Spring ejecuta el respaldo a las 23:50, hora de Lima, mientras la aplicación esté en ejecución. Los archivos quedan en `RespaldoBDRoker/`, fuera del paquete de despliegue. Para comprobar un respaldo, restaura su SQL con `psql -v ON_ERROR_STOP=1` en una base temporal y verifica las tablas y los datos restaurados.

## Despliegue en Tomcat 11

Descomprime el paquete de despliegue para obtener `api.war` y `ROOT/`. Para ejecutarlos se requiere JDK 25, Apache Tomcat 11 y PostgreSQL.

1. **Prepara PostgreSQL.** Inicia el servicio en `localhost:5432`. Desde la base `postgres`, ejecuta `CREATE DATABASE roker_bd;` si todavía no existe. Usa el usuario `postgres` configurado en el backend. Al arrancar, Hibernate prepara el esquema y Spring carga los datos iniciales.
2. **Configura el backend.** Crea `bin/setenv.bat` dentro de Tomcat. Sustituye las rutas y valores de ejemplo. El secreto JWT debe estar en Base64 y representar al menos 32 bytes aleatorios. Completa las variables de correo si vas a activar el envío de comprobantes.

   ```bat
   set "JAVA_HOME=C:\ruta\al\jdk-25"
   set "ROKER_DB_PASSWORD=TU_CONTRASENA"
   set "JWT_SECRET=TU_SECRETO_BASE64"
   set "RESPALDO_SCRIPT=C:/ruta/scripts/respaldo_local.ps1"
   set "MAIL_USERNAME="
   set "MAIL_PASSWORD="
   ```

3. **Despliega el WAR y el frontend.** Detén Tomcat si está abierto. Retira el `ROOT` predeterminado o las copias anteriores de Roker de `webapps/` y coloca allí `api.war` y la carpeta `ROOT/`. Comprueba que el archivo principal quede en `webapps/ROOT/index.html`.
4. **Inicia y verifica.** Ejecuta `catalina.bat run` desde `bin/` y mantén la consola abierta. Abre [el portal](http://localhost:8080/) y comprueba [la salud del backend](http://localhost:8080/api/actuator/health). Si falla el inicio, revisa la consola, las variables y la conexión con PostgreSQL.
