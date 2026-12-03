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
deployment/     Frontend compilado, api.war y guía de despliegue en Tomcat 11
scripts/        Instalador del respaldo automático de la base de datos
docs/javadoc/   Documentación Javadoc del backend
docs/img/       Imágenes de la documentación
```

## Documentación por carpeta
| Carpeta | Qué encontrarás |
|---|---|
| [`deployment/`](deployment/README.md) | Despliegue en Apache Tomcat 11, variables de entorno, logs y verificación |
| [`scripts/`](scripts/README.md) | Respaldo automático de la base de datos y cómo instalarlo |
| [`docs/javadoc/`](docs/javadoc/README.md) | Documentación técnica del backend (abrir `index.html`) |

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

![Modelo de la base de datos](docs/img/modelo-bd.png)

## Ejecución local (resumen)
Requisitos: JDK 24, Node.js (`^20.19.0` o `>=22.12.0`), PostgreSQL en el puerto 5432 y Git.

1. Crear la base: `CREATE DATABASE roker_bd;`
2. En `backend`, copiar `.env.example` a `.env` y completar `ROKER_DB_PASSWORD` y `JWT_SECRET`.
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
