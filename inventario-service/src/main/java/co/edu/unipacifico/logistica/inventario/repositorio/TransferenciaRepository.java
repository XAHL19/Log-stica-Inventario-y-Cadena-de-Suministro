package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Transferencia;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a las transferencias entre bodegas (cabecera `transferencias` y sus líneas `detalle_transferencia`). */
public interface TransferenciaRepository extends JpaRepository<Transferencia, Long> {

    /** Las últimas transferencias (con sus dos bodegas, para mostrar los nombres). */
    @EntityGraph(attributePaths = {"bodegaOrigen", "bodegaDestino"})
    List<Transferencia> findTop300ByOrderByIdDesc();

    /** Una transferencia con sus bodegas y todas sus líneas. */
    @Query("select t from Transferencia t join fetch t.bodegaOrigen join fetch t.bodegaDestino "
            + "left join fetch t.detalles where t.id = :id")
    Optional<Transferencia> conDetalle(@Param("id") Long id);
}
