import { request } from "./api";

export const STATUS_EN_RUTA = "EN_RUTA";
export const STATUS_ENTREGADO = "ENTREGADO";

export const LABEL_EN_RUTA = "En ruta";
export const LABEL_ENTREGADO = "Entregado";

const toLabel = (estadoPedido) =>
    estadoPedido === STATUS_ENTREGADO
        ? LABEL_ENTREGADO
        : estadoPedido === STATUS_EN_RUTA
            ? LABEL_EN_RUTA
            : estadoPedido;

export const mapDelivery = (d) => ({
    idPedido: d.idPedido,
    estadoReal: d.estadoPedido,
    id: d.codigoPedido || "P-" + d.idPedido,
    cliente: d.nombreCliente,
    direccion: d.direccionEntregaCliente,
    telefono: d.telefonoCliente || "",
    estado: toLabel(d.estadoPedido),
    fecha: d.fechaEntregaPedido?.slice(0, 10) || "",
    fechaEntrega: d.fechaEntregaPedido?.slice(0, 10) || "",
    observaciones: d.incidentePedido || "",
    codigoEntrega: d.codigoEntregaPedido || "",
});

export const fetchActiveDeliveries = async () =>
    (await request("/repartidor/pedidos")).map(mapDelivery);

export const fetchDeliveryHistory = async () =>
    (await request("/repartidor/pedidos/historial")).map(mapDelivery);

export function updateDelivery(delivery) {
    const nuevoEstado =
        delivery.estado === LABEL_ENTREGADO
            ? STATUS_ENTREGADO
            : STATUS_EN_RUTA;

    return request(`/repartidor/pedidos/${delivery.idPedido}/estado`, {
        method: "PUT",
        body: {
            nuevoEstado,
            incidentePedido: delivery.observaciones || null,
            codigoEntrega: delivery.codigoEntrega || null,
        },
    });
}
