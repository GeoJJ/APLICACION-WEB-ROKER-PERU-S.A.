
import { ROLES } from "@/lib/auth";
import { request } from "./api";
import {
  fetchActiveDeliveries,
  fetchDeliveryHistory,
} from "./deliveryApi";

export const emptyPanel = () => ({
  workers: [],
  products: [],
  services: [],
  orders: [],
  deliveries: [],
  movements: [],
  providers: [],
  customers: [],
  team: [],
  roles: [],
  employees: [],
  alerts: [],
});

// Normalización de estados
const state = (s) =>
  ["ENTREGADO", "COMPLETADO"].includes(s)
    ? "Completado"
    : ["EN_RUTA", "CONFIRMADO", "EN_PROCESO"].includes(s)
      ? "En camino"
      : s === "CANCELADO"
        ? "Cancelado"
        : "Pendiente";

// Productos
const product = (p) => ({
  id: p.idProducto,
  codigo: p.codigoProducto,
  producto: p.nombreProducto,
  categoria: p.categoriaProducto,
  precio: p.precioProducto,
  stock: p.stockProducto,
  umbral: p.stockMinimo,
  estado: p.estadoProducto === "INACTIVO" ? "Inactivo" : "Activo",
  idProveedor: p.idProveedor,
});

// Servicios
const service = (s) => ({
  id: s.idServicio,
  codigo: s.codigoServicio,
  nombre: s.nombreServicio,
  descripcion: s.descripcionServicio,
  precio: s.precioServicio,
  categoria: s.categoriaServicio,
  tipo: s.tipoServicio,
  duracion: s.duracionEstimadaServicio,
  personal: s.cantidadPersonalServicio,
  estado: "Sin información",
});

// Proveedores
const provider = (p) => ({
  id: p.idProveedor,
  nombre: p.nombreProveedor,
  ruc: p.rucProveedor,
  telefono: p.telefonoProveedor,
  email: p.correoProveedor,
});

// Trabajadores
const worker = (u) => ({
  id: u.idUsuario,
  nombre: u.nombreUsuario,
  email: u.correoUsuario,
  telefono: u.telefonoUsuario,
  documento: u.numeroDocumentoUsuario,
  direccion: u.direccionUsuario,
  tipoPersona: u.tipoPersonaUsuario,
  idRol: u.idRol,
  nombreRol: u.nombreRol,
  rol: ROLES.find((r) => r.code === u.nombreRol)?.id || u.nombreRol,
  activo: u.activo,
  estado: "Sin información",
});

// Roles
const roleRecord = (r) => ({
  id: r.idRol,
  nombre: r.nombreRol,
});

// Empleados de servicio
const employee = (e) => ({
  id: e.idEmpleadoServicio,
  nombre: e.nombreEmpleadoServicio,
  apellido: e.apellidoEmpleadoServicio,
  telefono: e.telefonoEmpleadoServicio,
});

// Alertas de stock
const stockAlert = (a) => ({
  id: a.productoId,
  producto: a.nombreProducto,
  stock: a.stockActual,
  umbral: a.stockMinimo,
  nivel: a.nivelUrgencia,
});

// Movimientos de inventario
const movement = (m) => ({
  id: m.idMovimiento,
  producto: m.nombreProducto,
  fecha: m.fechaOperacion?.slice(0, 10),
  cantidad: m.cantidadMovida,
  tipo: m.tipoMovimiento,
  proveedor: "No informado por la API",
  observaciones: m.mensaje,
});

// Pedidos
const order = (o) => ({
  id: o.codigoPedido || "P-" + o.idPedido,
  cliente: o.nombreCliente,
  tipo: "Producto",
  total: o.montoTotalPedido,
  estado: state(o.estadoPedido),
  fecha: o.fechaPedido?.slice(0, 10),
  direccion: o.direccionCliente,
  telefono: "No informado por la API",
  concepto: o.detalles
    ?.map((d) => d.nombreProducto + " × " + d.cantidadProducto)
    .join(", "),
  cantidad: o.detalles?.reduce(
    (n, d) => n + d.cantidadProducto,
    0,
  ),
  idDelivery: o.idDelivery,
});

// Órdenes de servicio
const serviceOrder = (o) => ({
  id: o.codigoOrdenServicio || "S-" + o.idOrdenServicio,
  cliente: o.nombreCliente,
  tipo: "Servicio",
  total: o.montoTotalServicio,
  estado: state(o.estadoServicio),
  fecha: o.fechaOrdenServicio?.slice(0, 10),
  direccion: o.direccionServicio || "No informada",
  telefono: o.telefonoCliente || "No informado",
  concepto: o.nombreServicio,
  cantidad: 1,
  observaciones: o.incidenciaServicio,
  detalleSolicitud: o.detalleSolicitudServicio,
});

// Carga general del panel
export async function loadPanel(role, actorId) {
  const data = emptyPanel();
  const notes = [];
  const jobs = [];

  // Agrega consultas normales del panel
  function add(path, key, map) {
    jobs.push({
      path,
      key,
      map,
    });
  }

  // GERENTE
  if (role === "manager") {
    add(
      "/gerente/inventario/movimientos",
      "movements",
      movement,
    );
  }

  // ADMINISTRADOR
  if (role === "admin") {
    add("/admin/usuarios", "workers", worker);
    add("/admin/productos", "products", product);
    add("/admin/servicios", "services", service);
    add("/admin/proveedores", "providers", provider);
    add("/admin/roles", "roles", roleRecord);
    add("/admin/empleados-servicio", "employees", employee);
    add(
      "/admin/inventario/movimientos",
      "movements",
      movement,
    );
    add(
      "/admin/inventario/alertas",
      "alerts",
      stockAlert,
    );
  }

  // ALMACENISTA
  if (role === "warehouse") {
    add("/almacenista/productos", "products", product);
    add("/almacenista/proveedores", "providers", provider);
    add(
      "/almacenista/inventario/movimientos",
      "movements",
      movement,
    );
  }

  // VENDEDOR
  if (role === "seller") {
    add("/vendedor/productos", "products", product);
    add("/vendedor/servicios", "services", service);
    add("/vendedor/pedidos", "orders", order);
    add(
      "/vendedor/ordenes-servicio",
      "orders",
      serviceOrder,
    );
    add("/vendedor/repartidores", "team", (u) => ({
      id: u.idUsuario,
      nombre: u.nombreUsuario,
      rol: "delivery",
    }));
  }

  // REPARTIDOR
  // Las consultas y transformaciones están centralizadas en deliveryApi.js
  if (role === "delivery") {
    jobs.push({
      key: "deliveries",
      load: async () => {
        const [active, history] = await Promise.all([
          fetchActiveDeliveries(),
          fetchDeliveryHistory(),
        ]);

        return [...active, ...history];
      },
    });
  }

  // PERSONAL DE SERVICIO
  if (role === "staff") {
    notes.push(
      "El backend actual no dispone de una consulta de órdenes para personal de servicio.",
    );
  }

  // Ejecutar todas las consultas
  const results = await Promise.allSettled(
    jobs.map(async (job) => {
      let rows;

      if (job.load) {
        rows = await job.load();
      } else {
        const response = await request(job.path);
        rows = response.map(job.map);
      }

      return {
        job,
        rows,
      };
    }),
  );

  // Procesar respuestas
  results.forEach((result, index) => {
    if (result.status === "fulfilled") {
      const { job, rows } = result.value;
      data[job.key].push(...rows);
    } else {
      const job = jobs[index];

      notes.push(
        "No se pudo cargar " +
          (job.path || "las entregas") +
          ": " +
          (result.reason?.message || "Error desconocido"),
      );
    }
  });

  return {
    data,
    notes,
  };
}
