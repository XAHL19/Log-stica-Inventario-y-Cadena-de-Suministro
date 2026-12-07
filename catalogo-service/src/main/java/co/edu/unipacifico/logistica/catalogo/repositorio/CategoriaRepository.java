package co.edu.unipacifico.logistica.catalogo.repositorio;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla `categorias` de catalogo-service. */
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    /** Para editar: el nombre puede repetirse solo consigo misma. */
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** Búsqueda por texto (nombre o descripción). Con filtro "" devuelve todas. */
    @Query("""
            select c from Categoria c
            where (:soloActivos = false or c.activo = true)
              and (lower(c.nombre) like lower(concat('%', :filtro, '%'))
                   or lower(coalesce(c.descripcion, '')) like lower(concat('%', :filtro, '%')))
            order by c.nombre""")
    List<Categoria> buscar(@Param("filtro") String filtro, @Param("soloActivos") boolean soloActivos);

    List<Categoria> findByIdInOrderByNombre(Collection<Long> ids);
}
