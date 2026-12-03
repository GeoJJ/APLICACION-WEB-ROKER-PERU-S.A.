package RokerPeru.demo.services;

import RokerPeru.demo.logging.RegistroOperacion;
import RokerPeru.demo.dto.UsuarioDTO;
import RokerPeru.demo.entities.Rol;
import RokerPeru.demo.entities.Usuario;
import RokerPeru.demo.exception.RecursoNoEncontradoException;
import RokerPeru.demo.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import RokerPeru.demo.exception.SolicitudInvalidaException;
import RokerPeru.demo.exception.ConflictoException;

import java.util.List;

/** Gestiona las cuentas, su estado y los datos de perfil. */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final PasswordEncoder passwordEncoder;
    private final UsuarioRepository usuarioRepository;
    private final RolService rolService; //

    /** Registra una cuenta con los datos y el rol solicitados. */
    @Transactional
    public UsuarioDTO.Response crearUsuario(UsuarioDTO.Request dto) {
        if (dto.passwordUsuario() == null || dto.passwordUsuario().isBlank()) {
            throw new SolicitudInvalidaException("La contraseña es obligatoria al crear un usuario");
        }
        validarDuplicados(dto.correoUsuario(), dto.numeroDocumentoUsuario(), null);
        Rol rol = rolService.obtenerRol(dto.idRol());
        Usuario usuario = dto.toEntity(rol);

        usuario.setPasswordUsuario(passwordEncoder.encode(dto.passwordUsuario()));

        Usuario guardado = usuarioRepository.save(usuario);
        RegistroOperacion.infoConfirmada(log, "Usuario creado exitosamente: {}", guardado.getCorreoUsuario());

        return UsuarioDTO.Response.fromEntity(guardado);
    }

    /** Consulta las cuentas registradas para su gestión administrativa. */
    @Transactional(readOnly = true)
    public List<UsuarioDTO.Response> listarUsuarios() {
        return usuarioRepository.findAllByOrderByNombreUsuarioAsc().stream()
                .map(UsuarioDTO.Response::fromEntity)
                .toList();
    }

    /** Busca cuentas que coinciden con el texto indicado. */
    @Transactional(readOnly = true)
    public List<UsuarioDTO.Response> buscarUsuario(String texto) {
        return usuarioRepository.buscarUsuario(texto.trim())
                .stream()
                .map(UsuarioDTO.Response::fromEntity)
                .toList();
    }

    /** Actualiza los datos de una cuenta existente. */
    @Transactional
    public UsuarioDTO.Response actualizarUsuario(Long id, UsuarioDTO.Request dto) {
        Usuario usuario = obtenerUsuario(id);
        validarDuplicados(dto.correoUsuario(), dto.numeroDocumentoUsuario(), id);

        Rol rol = rolService.obtenerRol(dto.idRol());
        dto.applyTo(usuario, rol);

        if (dto.passwordUsuario() != null && !dto.passwordUsuario().isBlank()) {
            usuario.setPasswordUsuario(passwordEncoder.encode(dto.passwordUsuario()));
        }

        RegistroOperacion.infoConfirmada(log, "Usuario actualizado exitosamente: id={}", id);
        return UsuarioDTO.Response.fromEntity(usuario);
    }

    /**
     * Desactiva la cuenta, invalida sus sesiones y conserva el historial de operaciones.
     * @param id identificador del usuario
     */
    @Transactional
    public void eliminarUsuario(Long id) {
        Usuario usuario = obtenerUsuario(id);
        // En vez de borrarlo, se desactiva para no perder sus pedidos, órdenes y comprobantes
        usuario.setActivo(false);
        // Se sube la versión de sesión para que su token actual deje de valer al instante
        usuario.setVersionSesion(usuario.getVersionSesion() + 1);
        usuarioRepository.save(usuario);
        RegistroOperacion.infoConfirmada(log, "Usuario desactivado: id={}", id);
    }

    /** Consulta las cuentas activas con rol de repartidor. */
    @Transactional(readOnly = true)
    public List<UsuarioDTO.Response> listarRepartidoresDisponibles() {
        // Llamamos al método del repositorio que acabamos de crear
        List<Usuario> repartidores = usuarioRepository.findByRol_NombreRolIgnoreCaseAndActivoTrue("REPARTIDOR");
        // Mapeamos a DTO para enviar solo ID y Nombre al frontend (seguridad y limpieza)
        return repartidores.stream()
                .map(UsuarioDTO.Response::fromEntity)
                .toList();
    }

    /** Vuelve a habilitar una cuenta desactivada. */
    @Transactional
    public void reactivarUsuario(Long id) {
        Usuario usuario = obtenerUsuario(id);

        // Vuelve a estar activo y puede iniciar sesión de nuevo
        usuario.setActivo(true);

        usuarioRepository.save(usuario);
        RegistroOperacion.infoConfirmada(log, "Usuario reactivado: id={}", id);
    }

    // Métodos privados
    private void validarDuplicados(String correo, String documento, Long idIgnorado) {
        boolean correoExiste = (idIgnorado == null)
                ? usuarioRepository.existsByCorreoUsuarioIgnoreCase(correo)
                : usuarioRepository.existsByCorreoUsuarioIgnoreCaseAndIdUsuarioNot(correo, idIgnorado);

        if (correoExiste) {
            throw new ConflictoException("Ya existe un usuario con el correo: " + correo);
        }

        boolean docExiste = (idIgnorado == null)
                ? usuarioRepository.existsByNumeroDocumentoUsuario(documento)
                : usuarioRepository.existsByNumeroDocumentoUsuarioAndIdUsuarioNot(documento, idIgnorado);

        if (docExiste) {
            throw new ConflictoException("Ya existe un usuario con el documento: " + documento);
        }
    }

    private Usuario obtenerUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Usuario no encontrado: id={}", id);
                    return new RecursoNoEncontradoException("Usuario", id);
                });
    }

    /** Consulta los datos de perfil del usuario indicado. */
    @Transactional(readOnly = true)
    public UsuarioDTO.PerfilResponse obtenerPerfil(Long idUsuario) {
        Usuario usuario = obtenerUsuario(idUsuario);
        return UsuarioDTO.PerfilResponse.fromEntity(usuario);
    }

    /** Actualiza los datos de perfil del usuario indicado. */
    @Transactional
    public UsuarioDTO.PerfilResponse actualizarPerfil(Long idUsuario, UsuarioDTO.PerfilRequest dto) {
        Usuario usuario = obtenerUsuario(idUsuario);
        validarDuplicados(dto.correoUsuario(), dto.numeroDocumentoUsuario(), idUsuario);

        if (dto.nombreUsuario() != null && !dto.nombreUsuario().isBlank()) {
            usuario.setNombreUsuario(dto.nombreUsuario().trim());
        }
        if (dto.correoUsuario() != null && !dto.correoUsuario().isBlank()) {
            usuario.setCorreoUsuario(dto.correoUsuario().trim());
        }
        if (dto.telefonoUsuario() != null) {
            usuario.setTelefonoUsuario(dto.telefonoUsuario().trim());
        }
        if (dto.numeroDocumentoUsuario() != null && !dto.numeroDocumentoUsuario().isBlank()) {
            usuario.setNumeroDocumentoUsuario(dto.numeroDocumentoUsuario().trim());
        }
        if (dto.direccionUsuario() != null) {
            usuario.setDireccionUsuario(dto.direccionUsuario().trim());
        }
        if (dto.passwordUsuario() != null && !dto.passwordUsuario().isBlank()) {
            usuario.setPasswordUsuario(passwordEncoder.encode(dto.passwordUsuario()));
        }

        RegistroOperacion.infoConfirmada(log, "Perfil actualizado: idUsuario={}", idUsuario);
        return UsuarioDTO.PerfilResponse.fromEntity(usuario);
    }
}
