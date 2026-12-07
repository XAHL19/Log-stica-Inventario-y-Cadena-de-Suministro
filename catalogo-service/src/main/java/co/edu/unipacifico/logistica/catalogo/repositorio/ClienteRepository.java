package co.edu.unipacifico.logistica.catalogo.repositorio;

import co.edu.unipacifico.logistica.catalogo.dominio.Cliente;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla `clientes` de catalogo-service (a quién se le despacha). */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    boolean existsByNumeroDocumentoIgnoreCase(String numeroDocumento);

    /** Para editar: el documento puede repetirse solo consigo mismo. */
    boolean existsByNumeroDocumentoIgnoreCaseAndIdNot(String numeroDocumento, Long id);

    /** Búsqueda por texto (nombre o número de documento). Con filtro "" devuelve todos. */
    @Query("""
            select c from Cliente c
            where (:soloActivos = false or c.activo = true)
              and (lower(c.nombres) like lower(concat('%', :filtro, '%'))
                   or lower(c.numeroDocumento) like lower(concat('%', :filtro, '%')))
            order by c.nombres""")
    List<Cliente> buscar(@Param("filtro") String filtro, @Param("soloActivos") boolean soloActivos);

    List<Cliente> findByIdInOrderByNombres(Collection<Long> ids);
}
