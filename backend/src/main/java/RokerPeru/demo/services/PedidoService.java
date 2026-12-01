package RokerPeru.demo.services;

import RokerPeru.demo.logging.RegistroOperacion;
import RokerPeru.demo.dto.DetallePedidoDTO;
import RokerPeru.demo.dto.PedidoDTO;
import RokerPeru.demo.entities.ClientePresencial;
import RokerPeru.demo.entities.DetallePedido;
import RokerPeru.demo.entities.Pedidos;
import RokerPeru.demo.entities.Producto;
import RokerPeru.demo.entities.Usuario;
import RokerPeru.demo.enums.TipoCodigoEnum;
import RokerPeru.demo.enums.TipoComprobanteEnum;
import RokerPeru.demo.exception.OperacionNoPermitidaException;
import RokerPeru.demo.exception.RecursoNoEncontradoException;
import RokerPeru.demo.exception.ReglaNegocioException;
import RokerPeru.demo.exception.StockInsuficienteException;
import RokerPeru.demo.repository.ClientePresencialRepository;
import RokerPeru.demo.repository.PedidosRepository;
import RokerPeru.demo.repository.ProductoRepository;
import RokerPeru.demo.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

import java.time.LocalDateTime;
import java.util.List;

/** Gestiona los pedidos de productos desde su registro hasta la entrega. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidosRepository pedidosRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final ComprobanteService comprobanteService;
    private final CodigoService codigoService;
    private final ClientePresencialRepository clientePresencialRepository;
    private final EmailService emailService;
    private final ComprobantePdfService comprobantePdfService;

    // Crear un nuevo pedido del cliente
    /**
     * Registra un pedido pendiente y comprueba la disponibilidad de los productos.
     * @param dto datos de compra
     * @param idCliente identificador del cliente
     * @return pedido registrado
     * @throws StockInsuficienteException si un producto no tiene unidades suficientes
     */
    @Transactional
    public PedidoDTO.ResponseCliente crearPedido(PedidoDTO.RequestCliente dto, Long idCliente) {
        Usuario cliente = obtenerUsuario(idCliente);
        // Delegar la creación de la entidad base al DTO
        Pedidos pedido = dto.toEntity(cliente);
        pedido.setFechaPedido(LocalDateTime.now());
        pedido.setEstadoPedido("PENDIENTE");


        double montoTotal = 0.0;

        // Procesar cada detalle del pedido
        for (DetallePedidoDTO.Request detalleDto : dto.detalles()) {
            Producto producto = productoRepository.findById(detalleDto.idProducto())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto", detalleDto.idProducto()));

            if (producto.getStockProducto() < detalleDto.cantidadProducto()) {
                throw new StockInsuficienteException(
                        producto.getNombreProducto(),
                        producto.getStockProducto(),
                        detalleDto.cantidadProducto()
                );
            }

            DetallePedido detalle = detalleDto.toEntity(pedido, producto, producto.getPrecioProducto());
            pedido.agregarDetalle(detalle);

            producto.setStockProducto(producto.getStockProducto() - detalleDto.cantidadProducto());
            montoTotal += detalle.getSubtotal();
        }

        pedido.setMontoTotalPedido(montoTotal);
        // El código (PED-0001) lo asigna el backend, justo antes de guardar para tener el bloqueo el menor tiempo posible
        pedido.setCodigoPedido(codigoService.generar(TipoCodigoEnum.PEDIDO));

        // Guardar y retornar
        Pedidos pedidoGuardado = pedidosRepository.save(pedido);
        RegistroOperacion.infoConfirmada(log, "Cliente {} creó el pedido {} (pendiente de confirmación). Total: S/ {}",
                cliente.getNombreUsuario(), pedidoGuardado.getCodigoPedido(), montoTotal);

        return PedidoDTO.ResponseCliente.fromEntity(pedidoGuardado);
    }

    // Confirmar pedido, asignar repartidor y completar datos para el vendedor
    /**
     * Confirma un pedido pendiente, asigna el reparto y lo deja en ruta.
     * @param idPedido identificador del pedido
     * @param dto datos de reparto y fechas
     * @param idVendedorLogueado identificador del vendedor
     * @return pedido confirmado
     */
    @Transactional
    public PedidoDTO.ResponseVendedor confirmarYAsignarPedido(Long idPedido, PedidoDTO.RequestAsignacionVendedor dto, Long idVendedorLogueado) {
        // Obtener el pedido
        Pedidos pedido = pedidosRepository.findById(idPedido)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", idPedido));

        // Validar regla de negocio: solo se pueden procesar pedidos pendientes
        if (!"PENDIENTE".equals(pedido.getEstadoPedido())) {
            throw new OperacionNoPermitidaException("Solo se pueden procesar pedidos que estén en estado PENDIENTE");
        }

        // Obtener las entidades de usuario necesarias
        Usuario vendedor = obtenerUsuario(idVendedorLogueado);
        Usuario delivery = obtenerUsuario(dto.idDelivery());

        // Validar que el usuario asignado tenga rol de repartidor
        if (delivery.getRol() == null || !"REPARTIDOR".equalsIgnoreCase(delivery.getRol().getNombreRol())) {
            throw new ReglaNegocioException("El usuario seleccionado no tiene el rol de REPARTIDOR");
        }

        // El vendedor se asigna a sí mismo al pedido
        pedido.setVendedor(vendedor);

        // Delegar la actualización de campos de gestión al DTO
        dto.applyTo(pedido, delivery);
        // Si el vendedor no indicó la salida, sale ahora
        if (pedido.getFechaSalidaPedido() == null) {
            pedido.setFechaSalidaPedido(LocalDateTime.now());
        }

        // La entrega no puede ser antes de la salida
        if (pedido.getFechaEntregaPedido() != null
                && pedido.getFechaEntregaPedido().isBefore(pedido.getFechaSalidaPedido())) {
            throw new ReglaNegocioException("La fecha de entrega no puede ser anterior a la fecha de salida");
        }        // Actualizar el estado a "EN_RUTA" (o "CONFIRMADO", según tu flujo de negocio)
        pedido.setEstadoPedido("EN_RUTA");
        pedido.setCodigoEntregaPedido(generarCodigoEntrega());

// Registrar la generación sin exponer el código de seguridad.
        log.info(
                "[ENTREGA] Código generado para pedido {}. Longitud: {}",
                pedido.getIdPedido(),
                pedido.getCodigoEntregaPedido().length()
        );
        emitirComprobante(pedido);
        // Guardar y retornar la vista COMPLETA para el vendedor
        Pedidos pedidoActualizado = pedidosRepository.save(pedido);
        RegistroOperacion.infoConfirmada(log, "Vendedor {} confirmó el pedido #{} y lo asignó al repartidor {}", vendedor.getNombreUsuario(), idPedido, delivery.getNombreUsuario());

        // Solo se envía correo si el pedido es de un usuario registrado
        Usuario cliente = pedidoActualizado.getCliente();
        if (cliente != null) {
            // Se envía al cliente el aviso de aprobación con su PDF adjunto
            emailService.enviarComprobante(
                    cliente.getCorreoUsuario(),
                    cliente.getNombreUsuario(),
                    "pedido",
                    pedidoActualizado.getSerieComprobantePedido()
                            + "-"
                            + pedidoActualizado.getNumeroComprobantePedido(),
                    comprobantePdfService.generarDePedido(
                            pedidoActualizado.getIdPedido()
                    ),
                    pedidoActualizado.getCodigoEntregaPedido()
            );
        }

        return PedidoDTO.ResponseVendedor.fromEntity(pedidoActualizado);
    }

    // Actualizar estado (Entregado/Cancelado) e incidentes para el repartidor
    /**
     * Actualiza un pedido en ruta asignado al repartidor. Para marcarlo como entregado, verifica el código de entrega.
     * @param idPedido identificador del pedido
     * @param idRepartidorLogueado identificador del repartidor
     * @param dto nuevo estado y datos de la entrega
     * @return pedido actualizado
     */
    @Transactional
    public PedidoDTO.ResponseRepartidor actualizarEstadoRepartidor(Long idPedido, Long idRepartidorLogueado, PedidoDTO.RequestActualizacionRepartidor dto) {
        // Validar que el pedido esté asignado a ESTE repartidor
        boolean esSuPedido = pedidosRepository.existsByIdPedidoAndDelivery_IdUsuario(idPedido, idRepartidorLogueado);
        if (!esSuPedido) {
            throw new OperacionNoPermitidaException("Acceso denegado: Este pedido no está asignado a ti");
        }

        // Obtener el pedido
        Pedidos pedido = pedidosRepository.findById(idPedido)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", idPedido));

        if (!"EN_RUTA".equals(pedido.getEstadoPedido())) {
            throw new ReglaNegocioException("Solo se puede actualizar un pedido que esté EN_RUTA");
        }
        if (!List.of("ENTREGADO", "EN_RUTA").contains(dto.nuevoEstado())) {
            throw new ReglaNegocioException("Estado no permitido para el repartidor: " + dto.nuevoEstado());
        }
        if ("ENTREGADO".equals(dto.nuevoEstado())) {
            String esperado = pedido.getCodigoEntregaPedido();
            String recibido = dto.codigoEntrega();

            if (esperado == null || recibido == null || !esperado.equals(recibido)) {
                throw new ReglaNegocioException("Código de verificación incorrecto");
            }
        }

        if ("ENTREGADO".equals(dto.nuevoEstado())) {
            String esperado = pedido.getCodigoEntregaPedido();
            String recibido = dto.codigoEntrega();
            // Registrar qué datos llegaron desde el frontend, sin mostrar los códigos.
            log.info(
                    "[ENTREGA] Validando código. Pedido: {}, Repartidor: {}, " +
                            "Código almacenado presente: {}, Código recibido presente: {}, " +
                            "Longitud recibida: {}",
                    idPedido,
                    idRepartidorLogueado,
                    esperado != null,
                    recibido != null,
                    recibido != null ? recibido.length() : 0
            );
            boolean coincide = esperado != null
                    && recibido != null
                    && esperado.equals(recibido);
            // Registrar el resultado de la comparación.
            log.debug(
                    "[ENTREGA] Resultado de validación. Pedido: {}, Coincide: {}",
                    idPedido,
                    coincide
            );
            if (!coincide) {
                log.warn(
                        "[ENTREGA] Código rechazado para el pedido {}. " +
                                "Verificar recepción del DTO y código almacenado.",
                        idPedido
                );
                throw new ReglaNegocioException(
                        "Código de verificación incorrecto"
                );
            }
            log.info(
                    "[ENTREGA] Código validado correctamente para el pedido {}",
                    idPedido
            );
        }

        // Delegar la actualización de estado e incidentes al DTO
        dto.applyTo(pedido);

        // Regla de negocio: Si se marca como ENTREGADO, registrar la fecha y hora real
        if ("ENTREGADO".equals(dto.nuevoEstado())) {
            pedido.setFechaEntregaPedido(LocalDateTime.now());
        }

        // Guardar y retornar la vista limitada para el repartidor
        Pedidos pedidoActualizado = pedidosRepository.save(pedido);
        RegistroOperacion.infoConfirmada(log, "Repartidor actualizó el pedido #{} al estado: {}", idPedido, dto.nuevoEstado());

        return PedidoDTO.ResponseRepartidor.fromEntity(pedidoActualizado);
    }

    // Consultas segun rol
    /**
     * Consulta los pedidos asociados al cliente indicado.
     * @param idCliente identificador del cliente
     * @return pedidos del cliente en el formato de consulta del portal
     */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseCliente> listarMisPedidos(Long idCliente) {
        return pedidosRepository.findByCliente_IdUsuarioOrderByFechaPedidoDesc(idCliente)
                .stream()
                .map(PedidoDTO.ResponseCliente::fromEntity)
                .toList();
    }

    /** Consulta el historial de pedidos finalizados del repartidor. */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseRepartidor> listarHistorialRepartidor(Long idRepartidor) {
        List<String> estadosFinales = List.of("ENTREGADO", "CANCELADO");
        return pedidosRepository.findByDelivery_IdUsuarioAndEstadoPedidoInOrderByFechaPedidoDesc(idRepartidor, estadosFinales)
                .stream()
                .map(PedidoDTO.ResponseRepartidor::fromEntity)
                .toList();
    }

    /** Consulta los pedidos pendientes de gestión. */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseVendedor> listarPedidosParaGestionar() {
        // El vendedor ve todos los pedidos pendientes para procesarlos
        return pedidosRepository.findByEstadoPedidoOrderByFechaPedidoDesc("PENDIENTE")
                .stream()
                .map(PedidoDTO.ResponseVendedor::fromEntity)
                .toList();
    }

    /** Consulta las ventas asociadas al vendedor indicado. */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseVendedor> listarVentasDelVendedor(Long idVendedor) {
        return pedidosRepository.findByVendedor_IdUsuarioOrderByFechaPedidoDesc(idVendedor)
                .stream()
                .map(PedidoDTO.ResponseVendedor::fromEntity)
                .toList();
    }

    /** Consulta los pedidos activos asignados al repartidor. */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseRepartidor> listarPedidosAsignados(Long idRepartidor) {
        // El repartidor solo ve los pedidos que están en ruta o pendientes de entrega y que son suyos
        List<String> estadosActivos = List.of("EN_RUTA", "PENDIENTE_ENTREGA");
        return pedidosRepository.findByDelivery_IdUsuarioAndEstadoPedidoInOrderByFechaPedidoDesc(idRepartidor, estadosActivos)
                .stream()
                .map(PedidoDTO.ResponseRepartidor::fromEntity)
                .toList();
    }

    /** Consulta el registro de ventas y permite limitarlo a un vendedor. */
    @Transactional(readOnly = true)
    public List<PedidoDTO.ResponseVendedor> listarTodasLasVentas(Long idVendedor) {
        List<Pedidos> base = (idVendedor != null)
                ? pedidosRepository.findByVendedor_IdUsuarioOrderByFechaPedidoDesc(idVendedor)
                : pedidosRepository.findAll();

        return base.stream()
                .filter(p -> p.getNumeroComprobantePedido() != null || !"PENDIENTE".equalsIgnoreCase(p.getEstadoPedido()))
                .sorted((a, b) -> {
                    if (a.getFechaPedido() == null && b.getFechaPedido() == null) return 0;
                    if (a.getFechaPedido() == null) return 1;
                    if (b.getFechaPedido() == null) return -1;
                    return b.getFechaPedido().compareTo(a.getFechaPedido());
                })
                .map(PedidoDTO.ResponseVendedor::fromEntity)
                .toList();
    }

    /** Actualiza la asignación y la programación de un pedido existente. */
    @Transactional
    public PedidoDTO.ResponseVendedor editarPedidoConfirmado(
            Long idPedido,
            PedidoDTO.RequestAsignacionVendedor dto,
            Long idVendedorLogueado) {
        Pedidos pedido = pedidosRepository.findById(idPedido)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", idPedido));

        if ("PENDIENTE".equalsIgnoreCase(pedido.getEstadoPedido())) {
            return confirmarYAsignarPedido(idPedido, dto, idVendedorLogueado);
        }

        if ("CANCELADO".equalsIgnoreCase(pedido.getEstadoPedido())) {
            throw new OperacionNoPermitidaException("No se puede editar un pedido cancelado");
        }

        Usuario delivery = obtenerUsuario(dto.idDelivery());
        if (delivery.getRol() == null || !"REPARTIDOR".equalsIgnoreCase(delivery.getRol().getNombreRol())) {
            throw new ReglaNegocioException("El usuario seleccionado no tiene el rol de REPARTIDOR");
        }

        if (pedido.getVendedor() == null && idVendedorLogueado != null) {
            pedido.setVendedor(obtenerUsuario(idVendedorLogueado));
        }

        dto.applyTo(pedido, delivery);

        if (pedido.getFechaSalidaPedido() != null
                && pedido.getFechaEntregaPedido() != null
                && pedido.getFechaEntregaPedido().isBefore(pedido.getFechaSalidaPedido())) {
            throw new ReglaNegocioException("La fecha de entrega no puede ser anterior a la fecha de salida");
        }

        Pedidos actualizado = pedidosRepository.save(pedido);
        RegistroOperacion.infoConfirmada(log, "Vendedor {} editó el pedido #{} (repartidor: {})", idVendedorLogueado, idPedido, delivery.getNombreUsuario());
        return PedidoDTO.ResponseVendedor.fromEntity(actualizado);
    }

    // Registrar venta presencial en mostrador (sin repartidor, pasa directo a ENTREGADO con boleta).
    // El cliente NO es un usuario: solo se guarda su DNI en clientes_presenciales.
    /** Registra una venta de mostrador como entregada. */
    @Transactional
    public PedidoDTO.ResponseVendedor registrarVentaPresencial(
            PedidoDTO.RequestPresencial dto,
            Long idVendedorLogueado) {

        Usuario vendedor = obtenerUsuario(idVendedorLogueado);

        // Si ese DNI ya compró antes se reutiliza el registro; si no, se crea
        ClientePresencial clientePresencial = clientePresencialRepository
                .findByDniClientePresencial(dto.dniCliente())
                .orElseGet(() -> {
                    ClientePresencial nuevo = new ClientePresencial();
                    nuevo.setDniClientePresencial(dto.dniCliente());
                    return clientePresencialRepository.save(nuevo);
                });

        Pedidos pedido = new Pedidos();
        pedido.setCliente(null);
        pedido.setClientePresencial(clientePresencial);
        pedido.setMetodoPagoPedido(dto.metodoPagoPedido());
        pedido.setFechaPedido(LocalDateTime.now());
        pedido.setFechaSalidaPedido(LocalDateTime.now());
        pedido.setFechaEntregaPedido(LocalDateTime.now());
        pedido.setVendedor(vendedor);
        pedido.setDelivery(null);
        pedido.setEstadoPedido("ENTREGADO");

        double montoTotal = 0.0;

        for (DetallePedidoDTO.Request detalleDto : dto.detalles()) {
            Producto producto = productoRepository.findById(detalleDto.idProducto())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto", detalleDto.idProducto()));

            if (producto.getStockProducto() < detalleDto.cantidadProducto()) {
                throw new StockInsuficienteException(
                        producto.getNombreProducto(),
                        producto.getStockProducto(),
                        detalleDto.cantidadProducto()
                );
            }

            DetallePedido detalle = detalleDto.toEntity(pedido, producto, producto.getPrecioProducto());
            pedido.agregarDetalle(detalle);

            producto.setStockProducto(producto.getStockProducto() - detalleDto.cantidadProducto());
            montoTotal += detalle.getSubtotal();
        }

        pedido.setMontoTotalPedido(montoTotal);
        pedido.setCodigoPedido(codigoService.generar(TipoCodigoEnum.PEDIDO));
        emitirComprobante(pedido);

        Pedidos pedidoGuardado = pedidosRepository.save(pedido);
        RegistroOperacion.infoConfirmada(log, "Vendedor {} registró venta presencial {} (ENTREGADO). Total: S/ {}",
                vendedor.getNombreUsuario(), pedidoGuardado.getCodigoPedido(), montoTotal);

        return PedidoDTO.ResponseVendedor.fromEntity(pedidoGuardado);
    }

    // Métodos privados
    private Usuario obtenerUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Intento de buscar usuario con ID inexistente: {}", id);
                    return new RecursoNoEncontradoException("Usuario", id);
                });
    }

    // Asigna serie + número. Si ya tiene número no hace nada (nunca se emite dos veces)
    private void emitirComprobante(Pedidos pedido) {
        if (pedido.getNumeroComprobantePedido() != null) {
            return;
        }
        // Venta presencial (sin usuario): siempre boleta. Venta en línea: según el tipo de persona del cliente.
        TipoComprobanteEnum tipo = pedido.getCliente() == null
                ? TipoComprobanteEnum.BOLETA_PRODUCTO
                : ComprobanteService.resolverTipo(pedido.getCliente(), false);
        ComprobanteService.NumeroComprobante numero = comprobanteService.emitir(tipo);

        pedido.setSerieComprobantePedido(numero.serie());
        pedido.setNumeroComprobantePedido(numero.numero());
        pedido.setFechaEmisionComprobante(LocalDateTime.now());
    }

    //Genera un codigo para veirficar que el cliente recibio su pedido.
    private static final SecureRandom RANDOM = new SecureRandom();

    private static String generarCodigoEntrega() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
