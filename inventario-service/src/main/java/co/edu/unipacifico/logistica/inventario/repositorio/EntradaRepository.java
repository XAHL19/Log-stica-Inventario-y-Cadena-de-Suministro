package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Entrada;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a las entradas de mercancía (cabecera `entradas` y sus líneas `detalle_entrada`). */
public interface EntradaRepository extends JpaRepository<Entrada, Long> {

    /** Las últimas entradas (la bodega viaja en la misma consulta para poder mostrar su nombre). */
    @EntityGraph(attributePaths = "bodega")
    List<Entrada> findTop300ByOrderByIdDesc();

    /** Una entrada con su bodega y todas sus líneas. */
    @Query("select e from Entrada e join fetch e.bodega left join fetch e.detalles where e.id = :id")
    Optional<Entrada> conDetalle(@Param("id") Long id);
}
