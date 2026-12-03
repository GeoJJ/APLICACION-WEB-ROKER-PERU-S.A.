package RokerPeru.demo.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import RokerPeru.demo.entities.Usuario;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Persiste cuentas y permite consultarlas junto con sus roles. */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // --- MÉTODO NUEVO PARA EL LOGIN ---
    /** Busca una cuenta por su correo electrónico. */
    Optional<Usuario> findByCorreoUsuario(String correoUsuario);

    // --- MÉTODOS ANTERIORES ---
    /** Comprueba si el correo está registrado, sin distinguir mayúsculas. */
    boolean existsByCorreoUsuarioIgnoreCase(String correoUsuario);

    /** Comprueba si el número de documento está registrado. */
    boolean existsByNumeroDocumentoUsuario(String numeroDocumentoUsuario);

    /** Comprueba si otra cuenta usa el correo indicado. */
    boolean existsByCorreoUsuarioIgnoreCaseAndIdUsuarioNot(String correoUsuario, Long idUsuario);

    /** Comprueba si otra cuenta usa el documento indicado. */
    boolean existsByNumeroDocumentoUsuarioAndIdUsuarioNot(String numeroDocumentoUsuario, Long idUsuario);

    /** Comprueba si alguna cuenta tiene asignado ese rol. */
    boolean existsByRol_IdRol(Long idRol);

    /** Consulta cuentas por nombre de rol, sin distinguir mayúsculas. */
    @EntityGraph(attributePaths = "rol")
    List<Usuario> findByRol_NombreRolIgnoreCase(String nombreRol);

    // Solo lista los usuarios activos
    /** Lista las cuentas activas por nombre. */
    @EntityGraph(attributePaths = "rol")
    List<Usuario> findByActivoTrueOrderByNombreUsuarioAsc();

    // Solo repartidores activos, para que no se asigne uno desactivado
    /** Consulta cuentas activas por nombre de rol. */
    @EntityGraph(attributePaths = "rol")
    List<Usuario> findByRol_NombreRolIgnoreCaseAndActivoTrue(String nombreRol);

    // Lista a todos los usuarios, activos y desactivados
    /** Lista todas las cuentas por nombre. */
    @EntityGraph(attributePaths = "rol")
    List<Usuario> findAllByOrderByNombreUsuarioAsc();

    // Busca entre todos los usuarios
    /** Busca cuentas que coinciden con el texto indicado. */
    @Query("""
        SELECT u FROM Usuario u JOIN FETCH u.rol
        WHERE LOWER(u.nombreUsuario) LIKE LOWER(CONCAT('%', :texto, '%'))
           OR LOWER(u.correoUsuario) LIKE LOWER(CONCAT('%', :texto, '%'))
           OR u.numeroDocumentoUsuario LIKE CONCAT('%', :texto, '%')
        ORDER BY u.nombreUsuario
        """)
    List<Usuario> buscarUsuario(@Param("texto") String texto);
}