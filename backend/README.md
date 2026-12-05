# Backend — Roker Perú S.A.

API REST de la aplicación Roker Perú, construida con **Spring Boot 4.1.1** y **Java 24**. Expone los servicios que consume el frontend React: autenticación, catálogo, pedidos, solicitudes de servicio, inventario, reparto, reportes y comprobantes.

## Tecnologías

| Área | Herramienta |
|---|---|
| Framework | Spring Boot 4.1.1 (WebMVC, Data JPA, Validation, Actuator, Mail) |
| Seguridad | Spring Security + JWT (jjwt 0.11.5), contraseñas con BCrypt |
| Base de datos | PostgreSQL (`roker_bd`) |
| Reportes | JasperReports 7.0.8 (PDF) y Apache POI 5.2.5 (Excel) |
| Documentación de la API | springdoc-openapi (Swagger UI) |
| Utilidades | Lombok, Maven Wrapper (`mvnw`) |

## Arquitectura

Arquitectura por capas. El flujo de una solicitud es:

```text
Controller  →  Service  →  Repository  →  PostgreSQL
 (HTTP/DTO)   (reglas de     (Spring Data
               negocio)         JPA)
```

```text
src/main/java/RokerPeru/demo/
├── config/        Seguridad, CORS local, OpenAPI, respaldo programado y generación de códigos iniciales
├── security/      JwtService y JwtAuthenticationFilter
├── controller/    Endpoints REST agrupados por rol
├── services/      Lógica de negocio, reportes (Excel/PDF), comprobantes y correo
├── repository/    Repositorios Spring Data JPA
├── entities/      Entidades JPA (tablas de la base de datos)
├── dto/           Objetos de transferencia de datos
├── enums/         TipoCodigoEnum (PRD, PED, SRV, ORD) y TipoComprobanteEnum
├── exception/     Excepciones de negocio y GlobalExceptionHandler
└── logging/       RegistroOperacion (registro de operaciones)

src/main/resources/
├── application*.properties   Configuración base y perfiles (local, zap)
├── schema.sql / data.sql     Esquema y carga inicial (idempotente)
├── logback-spring.xml        Configuración de logs
└── reports/                  Plantillas Jasper (.jrxml) y logo
```

## Endpoints por rol

Todas las rutas cuelgan del contexto `/roker-backend`. Las rutas se separan por prefijo según el rol que las usa:

| Prefijo | Rol | Contenido |
|---|---|---|
| `/auth` | Público | Inicio de sesión y registro |
| `/cliente/productos`, `/cliente/servicios` | Público (solo `GET`) | Catálogo visible sin iniciar sesión |
| `/cliente/pedidos`, `/cliente/ordenes-servicio`, `/cliente/perfil` | Cliente | Compras, solicitudes de servicio y perfil |
| `/vendedor/pedidos`, `/vendedor/ordenes-servicio`, `/vendedor/asignaciones`, `/vendedor/repartidores`, `/vendedor/empleados-servicio`, `/vendedor/servicios`, `/vendedor/productos`, `/vendedor/inventario` | Vendedor | Gestión de pedidos y solicitudes, asignación de personal y reparto, ventas en mostrador |
| `/almacenista/inventario`, `/almacenista/productos`, `/almacenista/proveedores` | Almacenista | Stock, ingresos y ajustes |
| `/repartidor/pedidos` | Repartidor | Entregas asignadas y registro de entrega con código de verificación |
| `/admin/usuarios`, `/admin/roles`, `/admin/productos`, `/admin/servicios`, `/admin/proveedores`, `/admin/empleados-servicio`, `/admin/inventario` | Administrador | Mantenimiento de datos maestros |
| `/gerente/inventario`, `/gerente/reportes` | Gerente general | Reporte de inventario (Excel) y registro de ventas (PDF) |
| `/comprobantes` | Autenticado | Comprobantes de pedidos y servicios |
| `/actuator/health` | Público | Estado del servicio |
| `/actuator/**` | Gerente general | Métricas y monitoreo |

Los roles definidos en `data.sql` son: `ADMINISTRADOR`, `VENDEDOR`, `REPARTIDOR`, `CLIENTE`, `ALMACENISTA` y `GERENTE_GENERAL`.

## Flujos principales

- **Sesión:** `AuthController` delega en `AuthService`; en cada solicitud posterior `JwtAuthenticationFilter` valida el token y `SecurityConfig` define los permisos por ruta. El token dura 24 horas (`jwt.expiration=86400000`).
- **Pedido:** el cliente compra desde `ClientePedidoController`; `PedidoService` registra el pedido; el vendedor lo confirma y asigna el reparto; el repartidor registra la entrega con el código de verificación.
- **Servicios:** el cliente solicita desde `ClienteOrdenServicioController`; `OrdenServicioService` gestiona la confirmación y finalización, y el vendedor asigna al personal de servicio.
- **Reportes:** `GerenteReporteController` ofrece el inventario en Excel y el registro de ventas en PDF.
- **Códigos:** `CodigoService` genera códigos con prefijo (`PRD`, `PED`, `SRV`, `ORD`) y `CodigosInicialesRunner` completa los registros que aún no tienen código al arrancar.

## Ejecución local

Requisitos: **JDK 24**, **PostgreSQL** en el puerto 5432 y la base `roker_bd` creada.

1. Crear la base de datos:
   ```sql
   CREATE DATABASE roker_bd;
   ```
2. Copiar `.env.example` a `.env` (en esta carpeta) y completar los valores.
3. Iniciar la aplicación con el perfil `local`:
   ```powershell
   .\mvnw.cmd -Dspring-boot.run.profiles=local spring-boot:run
   ```
4. La API queda en `http://localhost:8080/roker-backend`.

Con el perfil `local` se habilita **Swagger UI** (`/swagger-ui/index.html`) y los orígenes `http://localhost:5173` y `http://127.0.0.1:5173` quedan autorizados por CORS.

> Al arrancar, Hibernate actualiza las tablas (`ddl-auto=update`) y se ejecutan `schema.sql` y `data.sql`, que insertan los roles y datos iniciales sin duplicarlos.

## Variables de entorno

Se leen desde el sistema o desde el archivo `.env` (que **no** se sube al repositorio).

| Variable | Obligatoria | Uso |
|---|---|---|
| `ROKER_DB_PASSWORD` | Sí | Contraseña del usuario `postgres` |
| `JWT_SECRET` | Sí | Clave para firmar los tokens JWT (hexadecimal de 256 bits) |
| `RESPALDO_SCRIPT` | Sí | Ruta del script de respaldo de la base de datos (ver `scripts/`) |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | No | Cuenta SMTP de Gmail para el envío de correos |

## Perfiles

| Perfil | Propósito |
|---|---|
| *(sin perfil)* | Configuración base. Swagger y la documentación OpenAPI están **desactivados**. |
| `local` | Desarrollo: activa Swagger UI y la documentación OpenAPI. |
| `zap` | Análisis con OWASP ZAP sobre una base separada (`roker_bd_zap`), escuchando solo en `127.0.0.1`. Usa `ZAP_DATASOURCE_URL`, `ZAP_DATASOURCE_USERNAME` y `ZAP_DATASOURCE_PASSWORD`. |

## Pruebas

Ejecutar desde esta carpeta, con una base PostgreSQL **separada** configurada mediante `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`, y con `JWT_SECRET` definido:

```powershell
.\mvnw.cmd test
```

Si el JDK instalado es anterior a 24, se puede ajustar la versión con `-Djava.version=22`; el `pom.xml` mantiene Java 24.

La suite incluye pruebas unitarias de los servicios, pruebas MVC de los controladores, el arranque completo de la aplicación, CORS y protección de rutas. Las pruebas MVC con filtros desactivados validan contratos, pero **no sustituyen** la verificación de autorización contra el servidor real. Más detalles en [`src/test/README.md`](src/test/README.md).

## Empaquetado

```powershell
.\mvnw.cmd clean package
```

El proyecto usa `spring-boot-starter-tomcat`, pensado para desplegarse como WAR en Apache Tomcat 11. La guía completa está en [`../deployment/README.md`](../deployment/README.md).

## Logs y respaldo

- **Logs:** se escriben en consola y en `logs/roker-peru.log` (rotación a 10 MB, 30 días de historial y tope de 1 GB).
- **Respaldo:** `RespaldoProgramado` ejecuta todos los días a las **23:50** (hora de Lima) el script indicado en `RESPALDO_SCRIPT` mediante PowerShell, con un límite de 10 minutos. Ver [`../scripts/README.md`](../scripts/README.md).

## Documentación técnica

El Javadoc del backend está en [`../docs/javadoc/`](../docs/javadoc/README.md).
