package RokerPeru.demo.repository;

import RokerPeru.demo.entities.MovimientosProducto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Persiste los movimientos que modifican las existencias de los productos. */
public interface MovimientosProductoRepository extends JpaRepository<MovimientosProducto, Long> {

    // listarMovimientos: más recientes primero, con el producto en la misma consulta (evita N+1)
    /** Consulta los movimientos desde el más reciente e incluye el producto asociado. */
    @EntityGraph(attributePaths = "producto")
    List<MovimientosProducto> findAllByOrderByFechaMovimientoProductoDesc();

}