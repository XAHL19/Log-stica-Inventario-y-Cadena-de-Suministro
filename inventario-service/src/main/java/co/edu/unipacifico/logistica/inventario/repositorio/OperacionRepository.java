package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Operacion;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Acceso a las operaciones pedidas por otros servicios (por ejemplo, un despacho). Cada una se guarda con una
 * clave única: es lo que permite repetir una orden sin duplicarla.
 */
public interface OperacionRepository extends JpaRepository<Operacion, Long> {

    @EntityGraph(attributePaths = "bodega")
    Optional<Operacion> findByClave(String clave);
}
