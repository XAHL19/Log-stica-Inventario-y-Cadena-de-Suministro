package co.edu.unipacifico.logistica.catalogo.repositorio;

import co.edu.unipacifico.logistica.catalogo.dominio.Producto;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acceso a la tabla `productos` de catalogo-service. Inventario y despachos no la leen: piden los productos a la
 * API del catálogo.
 */
public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    /** Para editar: el código puede repetirse solo consigo mismo. */
    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    /** Cuántos productos tiene una categoría (una categoría con productos no se puede borrar). */
    long countByCategoriaId(Long categoriaId);

    /** Productos por categoría, en una sola consulta: filas {categoriaId, cantidad}. */
    @Query("select p.categoria.id, count(p) from Producto p group by p.categoria.id")
    List<Object[]> contarPorCategoria();

    /**
     * Búsqueda con filtros opcionales. "join fetch" trae la categoría en la misma consulta
     * (así no se hace una consulta extra por cada producto al mostrar el nombre de la categoría).
     * Con filtro "" y categoriaId null devuelve todos.
     */
    @Query("""
            select p from Producto p join fetch p.categoria c
            where (:soloActivos = false or p.activo = true)
              and (:categoriaId is null or c.id = :categoriaId)
              and (lower(p.codigo) like lower(concat('%', :filtro, '%'))
                   or lower(p.nombre) like lower(concat('%', :filtro, '%')))
            order by p.nombre""")
    List<Producto> buscar(@Param("filtro") String filtro, @Param("categoriaId") Long categoriaId,
                          @Param("soloActivos") boolean soloActivos);

    /** Varios productos a la vez (lo usan inventario y despachos para evitar una llamada por producto). */
    @Query("select p from Producto p join fetch p.categoria where p.id in :ids order by p.nombre")
    List<Producto> buscarPorIds(@Param("ids") Collection<Long> ids);

    @Query("select p from Producto p join fetch p.categoria where p.id = :id")
    Optional<Producto> buscarConCategoria(@Param("id") Long id);
}
