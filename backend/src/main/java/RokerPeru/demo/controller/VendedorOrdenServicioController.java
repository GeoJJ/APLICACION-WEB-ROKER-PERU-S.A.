package RokerPeru.demo.controller;

import RokerPeru.demo.dto.OrdenServicioDTO;
import RokerPeru.demo.services.OrdenServicioService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Vendedor: gestiona las órdenes de servicio.
 * Flujo: PENDIENTE -> (asignar personal) -> CONFIRMADO -> COMPLETADO. Se puede CANCELAR mientras no esté completada.
 * Para confirmar, la orden debe tener asignado todo el personal que requiere el servicio.
 */
@RestController
@RequestMapping("/vendedor/ordenes-servicio")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173") //Necesario para que permita recibir informacion del fronted por politica de seguridad
@PreAuthorize("hasRole('VENDEDOR')")
public class VendedorOrdenServicioController {

    private final OrdenServicioService ordenServicioService;

    // GET /vendedor/ordenes-servicio
    /** Lista las órdenes de servicio para su gestión. */
    @GetMapping
    public ResponseEntity<List<OrdenServicioDTO.ResponseVendedor>> listarOrdenesServicioVendedor() {
        return ResponseEntity.ok(ordenServicioService.listarOrdenesServicioVendedor());
    }

    // GET /vendedor/ordenes-servicio/{idOrden}
    /** Consulta una orden por su identificador. */
    @GetMapping("/{idOrden}")
    public ResponseEntity<OrdenServicioDTO.ResponseVendedor> buscarOrdenServicioVendedor(@PathVariable Long idOrden) {
        return ResponseEntity.ok(ordenServicioService.buscarOrdenServicioVendedor(idOrden));
    }

    // PUT /vendedor/ordenes-servicio/{idOrden}/confirmar?incidencia=...
    /** Confirma la orden de servicio indicada. */
    @PutMapping("/{idOrden}/confirmar")
    public ResponseEntity<OrdenServicioDTO.ResponseVendedor> confirmarOrdenServicio(
            @PathVariable Long idOrden,
            @RequestParam(required = false) String incidencia,
            @AuthenticationPrincipal(expression = "idUsuario") Long idVendedor) {
        OrdenServicioDTO.RequestGestionVendedor gestion =
                new OrdenServicioDTO.RequestGestionVendedor("CONFIRMADO", incidencia);
        return ResponseEntity.ok(ordenServicioService.confirmarOrdenServicio(idOrden, gestion, idVendedor));
    }

    // PUT /vendedor/ordenes-servicio/{idOrden}/completar?incidencia=...
    /** Marca como completada la orden indicada. */
    @PutMapping("/{idOrden}/completar")
    public ResponseEntity<OrdenServicioDTO.ResponseVendedor> completarOrdenServicio(
            @PathVariable Long idOrden,
            @RequestParam(required = false) String incidencia) {
        OrdenServicioDTO.RequestGestionVendedor gestion =
                new OrdenServicioDTO.RequestGestionVendedor("COMPLETADO", incidencia);
        return ResponseEntity.ok(ordenServicioService.completarOrdenServicio(idOrden, gestion));
    }

    // PUT /vendedor/ordenes-servicio/{idOrden}/cancelar?incidencia=...
    /** Cancela la orden de servicio indicada. */
    @PutMapping("/{idOrden}/cancelar")
    public ResponseEntity<OrdenServicioDTO.ResponseVendedor> cancelarOrdenServicio(
            @PathVariable Long idOrden,
            @RequestParam(required = false) String incidencia,
            @AuthenticationPrincipal(expression = "idUsuario") Long idVendedor) {
        OrdenServicioDTO.RequestGestionVendedor gestion =
                new OrdenServicioDTO.RequestGestionVendedor("CANCELADO", incidencia);
        return ResponseEntity.ok(ordenServicioService.cancelarOrdenServicio(idOrden, gestion, idVendedor));
    }
}