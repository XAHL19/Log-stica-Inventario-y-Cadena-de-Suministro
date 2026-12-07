package co.edu.unipacifico.logistica.usuarios.repositorio;

import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acceso a la tabla `usuarios`. Solo usuarios-service la usa: ningún otro servicio la lee, los demás piden los
 * datos de una persona a la API de usuarios.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByLogin(String login);

    boolean existsByLogin(String login);

    boolean existsByEmail(String email);

    /** Todos los usuarios con sus roles en una sola consulta (evita una consulta por usuario). */
    @EntityGraph(attributePaths = "roles")
    List<Usuario> findAllByOrderByLoginAsc();

    /** Usuarios activos que tienen el rol indicado, por ejemplo los transportadores. */
    @Query("select distinct u from Usuario u join u.roles r where r.nombre = :rol and u.enabled = true order by u.nombre")
    List<Usuario> findActivosConRol(@Param("rol") String rol);

    /** ¿Existe al menos un usuario con este rol? Se usa para decidir si el próximo registro es administrador. */
    @Query("select count(u) > 0 from Usuario u join u.roles r where r.nombre = :rol")
    boolean existeConRol(@Param("rol") String rol);
}
