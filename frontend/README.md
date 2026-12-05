# Frontend — Roker Perú S.A.

Interfaz web de la aplicación Roker Perú. Incluye el **portal público** (inicio, catálogo, servicios, carrito y solicitudes) y los **módulos internos** para cada rol (administración, gerencia, ventas, almacén y reparto). Consume la API REST del [backend](../backend/README.md).

## Tecnologías

| Área | Herramienta |
|---|---|
| Interfaz | React 19 |
| Empaquetador | Vite 8 |
| Estilos | Tailwind CSS 4 (`@tailwindcss/vite`) y fuente Poppins |
| Rutas | React Router 7 |
| Peticiones HTTP | Axios |
| Sesión | JWT (`jwt-decode`) |
| Íconos | lucide-react |
| Calidad de código | ESLint 10 |

## Requisitos

- Node.js `^20.19.0` o `>=22.12.0`
- Backend en ejecución (por defecto en `http://localhost:8080`)

## Comandos

Desde esta carpeta:

| Comando | Descripción |
|---|---|
| `npm ci` | Instala las dependencias exactas de `package-lock.json` |
| `npm run dev -- --host 127.0.0.1` | Servidor de desarrollo en `http://127.0.0.1:5173` |
| `npm run build` | Genera la versión de producción en `dist/` |
| `npm run preview` | Sirve localmente la versión compilada |
| `npm run lint` | Revisa el código con ESLint |

## Conexión con el backend

Todas las peticiones pasan por una única instancia de Axios (`src/lib/axiosConfig.js`):

- La URL base se toma de la variable `VITE_API_URL` y, si no existe, usa `/api`.
- En desarrollo, el proxy de Vite quita el prefijo `/api` y reenvía las peticiones al backend en `localhost:8080`.
- Antes de cada petición se agrega la cabecera `Authorization: Bearer <token>`, excepto en login y registro.
- Si el servidor responde `401`, o `403` sin cuerpo (token vencido), la sesión se cierra y el usuario es redirigido a `/login`. Un `403` con detalle (rol incorrecto) **no** cierra la sesión.

## Estructura

```text
src/
├── main.jsx, App.jsx        Punto de entrada y proveedores globales
├── routes/                  AppRouter: definición de rutas y protección por rol
├── pages/
│   ├── auth/                Login, registro y perfil
│   ├── storefront/          Portal público: inicio, catálogo, servicios, carrito, nosotros, contacto, solicitudes
│   └── backoffice/          Módulos internos
│       ├── admin/           Administración (trabajadores, productos, servicios, proveedores, roles, inventario)
│       ├── gerente/         Gerencia (resumen, reportes, monitoreo)
│       ├── seller/          Ventas (pedidos, solicitudes, mostrador)
│       ├── warehouse/       Almacén (stock, ingresos, movimientos)
│       ├── delivery/        Reparto (entregas e historial)
│       └── staff/           Personal de servicio
├── components/
│   ├── ui/                  Componentes base (Button, Input, Select, Card, Badge…)
│   ├── shared/              Componentes reutilizables (DataTable, modales de PDF y comprobante…)
│   ├── features/            Componentes por funcionalidad (catálogo, home, auth, contacto, entrega…)
│   ├── layout/              Estructuras de página: storefront, backoffice y auth
│   ├── cart/                Carrito de compras (proveedor, listado y panel lateral)
│   └── auth/                AuthProvider y RequireRole
├── hooks/                   useAuth, useCatalog
├── lib/                     Cliente Axios, módulos de API por rol, manejo del token y formatos
├── data/                    Datos estáticos (navegación, categorías, textos institucionales)
└── assets/                  Imágenes
```

## Rutas y roles

Las rutas internas están protegidas con `RequireRole`; si no hay sesión o el rol no corresponde, se redirige al usuario.

| Ruta | Acceso | Contenido |
|---|---|---|
| `/`, `/productos`, `/servicios`, `/nosotros`, `/contacto`, `/carrito` | Público | Portal comercial |
| `/login`, `/register` | Público | Autenticación |
| `/servicios/:id/solicitar` | Público | Formulario de solicitud de servicio |
| `/mis-solicitudes` | Cliente | Seguimiento de solicitudes |
| `/perfil` | Con sesión | Datos del usuario y comprobantes |
| `/admin/*` | Administrador | Usuarios, productos, servicios, proveedores, personal, roles e inventario |
| `/manager/*` | Gerente general | Resumen, inventario, reportes y monitoreo |
| `/seller/*` | Vendedor | Solicitudes, pedidos, ventas y mostrador |
| `/warehouse/*` | Almacenista | Stock, productos (solo lectura) e ingresos |
| `/delivery/*` | Repartidor | Entregas e historial |
| `/staff` | Personal de servicio | Servicios asignados |

> La protección en el frontend mejora la experiencia de uso, pero la autorización real la aplica el backend con Spring Security.

## Capa de API

Cada rol tiene su módulo en `src/lib/`, que agrupa las llamadas a los endpoints del backend:

| Módulo | Uso |
|---|---|
| `api.js` | Catálogo y operaciones públicas |
| `clienteApi.js` | Pedidos, solicitudes y perfil del cliente |
| `sellerApi.js` | Pedidos, solicitudes y asignaciones del vendedor |
| `adminApi.js` | Mantenimiento de datos maestros |
| `deliveryApi.js` | Entregas del repartidor |
| `reporteApi.js` | Descarga de reportes (Excel y PDF) |
| `comprobanteApi.js` | Comprobantes de pedidos y servicios |
| `backofficeApi.js` | Operaciones comunes del backoffice |
| `auth.js` | Almacenamiento del token de sesión |
| `format.js` | Formato de montos y fechas |

## Estado global

- **`AuthProvider`** (`useAuth`): usuario autenticado, rol y cierre de sesión.
- **`CartProvider`**: contenido del carrito de compras.
- **`BackOfficeProvider`**: estado compartido de los módulos internos y notificaciones.

## Despliegue

Con `npm run build` se genera `dist/`. La versión compilada ya incluida en el repositorio y la guía de publicación en Apache Tomcat 11 están en [`../deployment/README.md`](../deployment/README.md).

## Alcance actual

- El formulario de Contacto es simulado y no envía correos.
- Los pagos se registran como información del pedido; no hay cobros en línea.


## Alcance actual

- El formulario de Contacto es simulado y no envía correos.
- Los pagos se registran como información del pedido; no hay cobros en línea.
