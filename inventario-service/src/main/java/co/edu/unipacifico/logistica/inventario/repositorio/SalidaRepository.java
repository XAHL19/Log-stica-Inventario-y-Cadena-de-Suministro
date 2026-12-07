package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Salida;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a las salidas de mercancía (cabecera `salidas` y sus líneas `detalle_salida`). */
public interface SalidaRepository extends JpaRepository<Salida, Long> {

    /** Las últimas salidas (la bodega viaja en la misma consulta para poder mostrar su nombre). */
    @EntityGraph(attributePaths = "bodega")
    List<Salida> findTop300ByOrderByIdDesc();

    /** Una salida con su bodega y todas sus líneas. */
    @Query("select s from Salida s join fetch s.bodega left join fetch s.detalles where s.id = :id")
    Optional<Salida> conDetalle(@Param("id") Long id);
}
