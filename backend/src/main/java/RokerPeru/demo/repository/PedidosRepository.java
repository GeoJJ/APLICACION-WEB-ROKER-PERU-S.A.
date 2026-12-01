package RokerPeru.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import RokerPeru.demo.entities.Pedidos;

import java.time.LocalDateTime;
import java.util.List;

/** Persiste pedidos y ofrece consultas para clientes, vendedores, repartidores y reportes. */
public interface PedidosRepository extends JpaRepository<Pedidos, Long> {
    /** Comprueba si el pedido está asignado al repartidor indicado. */
    boolean existsByIdPedidoAndDelivery_IdUsuario(Long idPedido, Long idDelivery);

    // Pedidos que todavía no tienen código (solo se usa al arrancar, ver CodigosInicialesRunner)
    /** Busca los pedidos sin código en orden ascendente de identificador. */
    List<Pedidos> findByCodigoPedidoIsNullOrderByIdPedidoAsc();

    // Mayor número de comprobante ya emitido en una serie (null si aún no hay ninguno). Los números son de 8 dígitos con ceros.
    /** Devuelve el mayor número de comprobante emitido para la serie indicada, o un valor nulo si no existe. */
    @Query("SELECT MAX(p.numeroComprobantePedido) FROM Pedidos p WHERE p.serieComprobantePedido = :serie")
    String ultimoNumeroComprobante(@Param("serie") String serie);

    /** Consulta los pedidos del cliente, del más reciente al más antiguo. */
    @EntityGraph(attributePaths = {"vendedor", "delivery", "detallePedidos", "detallePedidos.producto"})
    List<Pedidos> findByCliente_IdUsuarioOrderByFechaPedidoDesc(Long idCliente);

    /** Consulta los pedidos en el estado indicado, del más reciente al más antiguo. */
    @EntityGraph(attributePaths = {"cliente", "vendedor", "delivery", "detallePedidos", "detallePedidos.producto"})
    List<Pedidos> findByEstadoPedidoOrderByFechaPedidoDesc(String estadoPedido);

    /**
     * Consulta las entregas asignadas a un repartidor según los estados solicitados.
     * @param idDelivery identificador del repartidor
     * @param estados estados que se incluyen en la consulta
     * @return pedidos del más reciente al más antiguo
     */
    @EntityGraph(attributePaths = {"cliente"})
    List<Pedidos> findByDelivery_IdUsuarioAndEstadoPedidoInOrderByFechaPedidoDesc(Long idDelivery, List<String> estados);

    /** Consulta los pedidos del vendedor, del más reciente al más antiguo. */
    @EntityGraph(attributePaths = {"cliente", "vendedor", "delivery", "detallePedidos", "detallePedidos.producto"})
    List<Pedidos> findByVendedor_IdUsuarioOrderByFechaPedidoDesc(Long idVendedor);

    /** Consulta pedidos con comprobante emitido desde el inicio incluido hasta el fin excluido, omitiendo los cancelados. */
    @EntityGraph(attributePaths = {"cliente", "clientePresencial", "vendedor"})
    @Query("""
            SELECT p FROM Pedidos p
            WHERE p.numeroComprobantePedido IS NOT NULL
              AND UPPER(p.estadoPedido) <> 'CANCELADO'
              AND p.fechaEmisionComprobante >= :desde
              AND p.fechaEmisionComprobante < :hasta
            ORDER BY p.fechaEmisionComprobante ASC
            """)
    List<Pedidos> findVentasEmitidasEntre(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
