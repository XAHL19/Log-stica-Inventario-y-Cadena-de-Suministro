package co.edu.unipacifico.logistica.usuarios.repositorio;

import co.edu.unipacifico.logistica.usuarios.dominio.Rol;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Acceso a la tabla `rol`: los roles de trabajo y «sin rol». Se cargan con los datos iniciales (sql/usuarios); la
 * aplicación solo los consulta por nombre.
 */
public interface RolRepository extends JpaRepository<Rol, Long> {

    Optional<Rol> findByNombre(String nombre);
}
