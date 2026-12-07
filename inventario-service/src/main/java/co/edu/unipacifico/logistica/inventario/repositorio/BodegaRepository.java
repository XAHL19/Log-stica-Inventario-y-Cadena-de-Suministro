package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla `bodegas` de inventario-service. */
public interface BodegaRepository extends JpaRepository<Bodega, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    /** Busca por código, nombre o ciudad. Con filtro vacío trae todas; soloActivos oculta las desactivadas. */
    @Query("select b from Bodega b where (:soloActivos = false or b.activo = true) "
            + "and (:filtro = '' or lower(b.codigo) like lower(concat('%', :filtro, '%')) "
            + "or lower(b.nombre) like lower(concat('%', :filtro, '%')) "
            + "or lower(b.ciudad) like lower(concat('%', :filtro, '%'))) order by b.nombre")
    List<Bodega> buscar(@Param("filtro") String filtro, @Param("soloActivos") boolean soloActivos);

    List<Bodega> findByIdInOrderByNombre(Collection<Long> ids);
}
