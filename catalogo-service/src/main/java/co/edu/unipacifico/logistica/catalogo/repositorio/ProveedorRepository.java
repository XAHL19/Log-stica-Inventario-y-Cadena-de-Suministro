package co.edu.unipacifico.logistica.catalogo.repositorio;

import co.edu.unipacifico.logistica.catalogo.dominio.Proveedor;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla `proveedores` de catalogo-service (de quién se compra). */
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    boolean existsByNumeroDocumentoIgnoreCase(String numeroDocumento);

    /** Para editar: el documento puede repetirse solo consigo mismo. */
    boolean existsByNumeroDocumentoIgnoreCaseAndIdNot(String numeroDocumento, Long id);

    /** Búsqueda por texto (razón social o número de documento). Con filtro "" devuelve todos. */
    @Query("""
            select p from Proveedor p
            where (:soloActivos = false or p.activo = true)
              and (lower(p.razonSocial) like lower(concat('%', :filtro, '%'))
                   or lower(p.numeroDocumento) like lower(concat('%', :filtro, '%')))
            order by p.razonSocial""")
    List<Proveedor> buscar(@Param("filtro") String filtro, @Param("soloActivos") boolean soloActivos);

    List<Proveedor> findByIdInOrderByRazonSocial(Collection<Long> ids);
}
