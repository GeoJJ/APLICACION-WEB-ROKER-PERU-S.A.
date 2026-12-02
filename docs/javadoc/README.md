# Documentación Javadoc – Backend ROKER PERU S.A.

Documentación técnica del backend (Java / Spring Boot), generada con Javadoc a partir de los comentarios del código fuente.

## Cómo consultarla
1. Descargar o clonar el repositorio.
2. Abrir el archivo `index.html` de esta carpeta con cualquier navegador (doble clic).
3. Navegar por los paquetes y clases. Se puede buscar con el cuadro de búsqueda de la parte superior.

> GitHub muestra los archivos `.html` como código fuente. Para verlos con formato, hay que descargar la carpeta y abrirlos en el navegador.

## Contenido
Paquetes documentados:

| Paquete | Contenido |
|---|---|
| `RokerPeru.demo.config` | Configuración de seguridad y de la aplicación |
| `RokerPeru.demo.controller` | Controladores REST (endpoints de la API) |
| `RokerPeru.demo.dto` | Objetos de transferencia de datos |
| `RokerPeru.demo.repository` | Repositorios de acceso a PostgreSQL |
| `RokerPeru.demo.security` | Autenticación y filtro JWT |
| `RokerPeru.demo.services` | Servicios con las reglas de negocio |

La página principal resume la arquitectura (frontend React → API REST de Spring Boot → controladores → servicios → repositorios → PostgreSQL) y los flujos de sesión, pedidos, servicios y reportes.

## Cómo regenerarla
Si cambian los comentarios del código, la documentación debe generarse de nuevo:

```text
[COMPLETAR: comando o pasos exactos usados para generarla (Maven o IntelliJ)]
```

[CONFIRMAR con quien la generó: si el archivo HTML de `src/javadoc/` es la fuente de la portada, indicar que no debe borrarse.]

## Notas
- Generada con Javadoc 22 el 30/11/2026.
- No incluye el paquete `logging`.
