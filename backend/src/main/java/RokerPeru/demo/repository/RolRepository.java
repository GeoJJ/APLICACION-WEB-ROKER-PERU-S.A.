package RokerPeru.demo.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import RokerPeru.demo.entities.Rol;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Persiste los roles disponibles para las cuentas. */
public interface RolRepository extends JpaRepository<Rol, Long> {
    // usado por el registro público para buscar el rol CLIENTE
    /** Busca un rol por nombre, sin distinguir mayúsculas. */
    Optional<Rol> findByNombreRolIgnoreCase(String nombreRol);

    // validar que no se repita el nombre
    /** Comprueba si ya existe un rol con ese nombre. */
    boolean existsByNombreRolIgnoreCase(String nombreRol);

    // validar duplicado ignorando el propio registro
    /** Comprueba si otro rol usa el nombre indicado. */
    boolean existsByNombreRolIgnoreCaseAndIdRolNot(String nombreRol, Long idRol);

    // buscarRol: "adm" encuentra ADMINISTRADOR
    /** Busca roles cuyo nombre coincide con el texto indicado. */
    @Query("SELECT r FROM Rol r " +
            "WHERE LOWER(r.nombreRol) LIKE LOWER(CONCAT('%', :texto, '%')) " +
            "ORDER BY r.nombreRol ASC")
    List<Rol> buscarRolPorNombre(@Param("texto") String texto);
}