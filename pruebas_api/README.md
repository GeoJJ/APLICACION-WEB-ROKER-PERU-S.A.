# ROKER PERU - Pruebas de API (Postman)

Colección de Postman para verificar el backend de ROKER PERU (Spring Boot). Recorre los flujos reales del sistema: usuarios y roles, catálogo, inventario, pedidos, órdenes de servicio, reparto, comprobantes PDF y reportes.

- **173 requests** en 24 carpetas numeradas
- **181 verificaciones** automáticas (`pm.test`)
- **Automatización:** los IDs y tokens se guardan solos entre requests. La única excepción es la variable `codigoEntrega1` (carpeta `17`), que llega por correo electrónico y debe ingresarse manualmente si se desea completar esa entrega; si está vacía, la prueba se omite sin detener la corrida.

## Archivos

| Archivo | Para qué sirve |
|---|---|
| `ROKER_PERU_API.postman_collection.json` | La colección con todas las pruebas |
| `ROKER_PERU_Local.postman_environment.json` | Ambiente con la URL y las credenciales |
| `README.md` | Esta guía |

## Requisitos

1. Backend levantado y conectado a su base de datos.
2. Base de datos con los datos iniciales por defecto: el rol `ADMINISTRADOR` y el usuario `admin@rokerperu.com` / `admin123`.
3. Postman (o Newman, si prefieres la terminal).

## Cómo usarla

1. En Postman: **Import** y selecciona los dos archivos `.json`.
2. Arriba a la derecha elige el ambiente **ROKER PERU - Local**.
3. Revisa la variable `baseUrl` del ambiente:
   - Por defecto es `http://localhost:8080`.
   - Si tu app usa un context-path (por ejemplo `/roker-backend`), ponlo: `http://localhost:8080/roker-backend`.
4. Clic derecho en la colección, **Run collection** (Collection Runner), y presiona **Run**.
5. Al terminar, revisa el resumen de pasadas, falladas y omitidas.

### Con Newman (terminal)

```bash
npm install -g newman
newman run ROKER_PERU_API.postman_collection.json -e ROKER_PERU_Local.postman_environment.json
```

## Reglas importantes

- **Corre la colección completa y en orden.** Cada carpeta usa IDs y tokens creados por las anteriores. No ejecutes una carpeta suelta sin haber corrido antes la `00` a la `04`.
- **Se puede repetir las veces que quieras.** La carpeta `00` genera un sufijo único por corrida para correos, DNI y RUC, así que no choca con datos de corridas anteriores.
- **Los datos de prueba quedan en la base de datos.** Cada corrida crea usuarios, productos, pedidos, etc. Usa una base de desarrollo, no la de producción.
- Los valores esperados (stock 50 que baja a 46, montos de S/ 140 y S/ 200, etc.) asumen la corrida completa en ese orden.
- Los correos de prueba usan `@rokerperu.test`. Si el backend tiene SMTP configurado, intentará enviar los comprobantes y el código de entrega (`codigoEntrega1`); si falla en silencio, no afecta el resto de las pruebas.

## Qué prueba cada carpeta

| # | Carpeta | Requests | Qué cubre |
|---|---|---|---|
| 00 | Preparacion | 1 | Verifica que el servidor responde y genera los datos únicos de la corrida |
| 01 | Auth | 3 | Login del admin, contraseña incorrecta, acceso sin token |
| 02 | Admin - Roles | 9 | Crear los 5 roles, listar, actualizar, duplicados |
| 03 | Admin - Usuarios | 17 | Crear 8 usuarios (uno por rol, más una empresa), buscar, actualizar, desactivar y reactivar |
| 04 | Registro publico y login por rol | 11 | Registro de cliente sin token y login de cada rol (guarda los tokens) |
| 05 | Admin - Proveedores | 7 | CRUD y validación de RUC |
| 06 | Admin - Empleados de servicio | 7 | CRUD de empleados que atienden servicios |
| 07 | Admin - Servicios | 7 | CRUD de servicios (1 y 2 personas requeridas) |
| 08 | Admin - Productos | 10 | CRUD, código automático, cambio de estado |
| 09 | Admin - Inventario | 5 | Ingresos, ajustes y reglas de stock |
| 10 | Almacenista | 8 | Consultas, ajuste a 0, alerta de agotado y reposición |
| 11 | Vendedor - Consultas y mostrador | 9 | Consultas y salida de inventario por venta en mostrador |
| 12 | Cliente - Catalogo publico | 4 | Productos y servicios sin iniciar sesión (sin exponer stock) |
| 13 | Cliente - Pedidos | 8 | Crear pedidos (persona y empresa), ver solo los propios, stock insuficiente |
| 14 | Cliente - Ordenes de servicio | 6 | Solicitar servicios, ver solo las propias |
| 15 | Vendedor - Gestion de pedidos | 7 | Confirmar pedidos con repartidor, boleta o factura, mis ventas |
| 16 | Vendedor - Ventas presenciales y edicion | 4 | Venta presencial solo con DNI, reasignar repartidor |
| 17 | Repartidor | 8 | Mis entregas, incidente, entrega con código incorrecto, entregar (requiere `codigoEntrega1`), historial |
| 18 | Vendedor - Ordenes de servicio y asignaciones | 13 | Asignar personal, confirmar, completar y cancelar órdenes |
| 19 | Comprobantes PDF | 11 | Descarga de boletas y facturas según quién es el dueño |
| 20 | Gerente - Inventario y reportes | 4 | Movimientos, Excel de productos, registro de ventas en PDF |
| 21 | Seguridad por rol | 5 | Cada rol solo accede a lo suyo |
| 22 | Errores generales | 2 | Método no permitido y ruta inexistente |
| 23 | Cliente - Perfil y cierre de sesion | 7 | Perfil, cambio de contraseña, logout y token invalidado |

## Estados del negocio

- **Pedido:** `PENDIENTE` → `EN_RUTA` (el vendedor confirma, asigna repartidor y se envía el código de entrega por correo) → `ENTREGADO` (lo marca el repartidor validando el código). La venta presencial nace directamente `ENTREGADO`.
- **Orden de servicio:** `PENDIENTE` → `CONFIRMADO` (`PUT /confirmar`, requiere todo el personal asignado) → `COMPLETADO` (`PUT /completar`). Se puede cancelar mientras no esté completada.
- **Comprobantes:** al confirmar se emite boleta (serie `B001`/`B002`) para personas naturales o factura (`F001`/`F002`) para empresas.

## Si algo falla

| Síntoma | Causa probable |
|---|---|
| Fallan casi todos los requests con error de conexión | El backend no está levantado o `baseUrl` es incorrecta (revisa el puerto y el context-path) |
| Falla desde el login del admin (`401`) | Las credenciales del admin no son `admin@rokerperu.com` / `admin123`; edítalas en el ambiente |
| Fallan muchos a partir de una carpeta | Un request anterior falló y los IDs/tokens quedaron vacíos. Corrige el **primero** que se puso rojo y vuelve a correr todo |
| Falla un solo request con `400` | Mira el `detail` de la respuesta: indica qué campo no aceptó el backend |
| `403` donde se esperaba `200` | El token de ese rol no se guardó; revisa la carpeta `04` |
| La entrega del pedido 1 aparece como **Omitida (Skipped)** | Falta definir manualmente `codigoEntrega1` en el ambiente con el código recibido por correo al confirmar el pedido |
| Números distintos a los esperados (stock, montos) | La colección no se corrió completa o en orden, o se modificó el catálogo a mano durante la corrida |

Para volver a empezar limpio, puedes borrar los datos de prueba de la base o simplemente volver a ejecutar: cada corrida usa datos nuevos.

