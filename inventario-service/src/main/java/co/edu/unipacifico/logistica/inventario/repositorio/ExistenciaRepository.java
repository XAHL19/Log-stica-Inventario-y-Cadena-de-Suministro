package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acceso a la tabla `existencias`: cuántas unidades hay de cada producto en cada bodega. Es la tabla más delicada
 * del sistema; por eso las operaciones que la modifican piden la fila con bloqueo (ver {@link #bloquear}).
 */
public interface ExistenciaRepository extends JpaRepository<Existencia, Long> {

    /**
     * Trae la fila de stock BLOQUEÁNDOLA hasta que termine la transacción (SELECT ... FOR UPDATE).
     * Así dos operaciones simultáneas sobre el mismo producto y bodega se ejecutan una detrás de otra y la
     * segunda ve el saldo ya descontado por la primera: es lo que impide vender dos veces la misma unidad.
     * (Sin "join fetch" a propósito: no se quiere bloquear también la fila de la bodega.)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Existencia e where e.productoId = :productoId and e.bodega.id = :bodegaId")
    Optional<Existencia> bloquear(@Param("productoId") Long productoId, @Param("bodegaId") Long bodegaId);

    /** Existencias con filtros opcionales por bodega y producto (null = sin filtrar). */
    @Query("select e from Existencia e join fetch e.bodega where (:bodegaId is null or e.bodega.id = :bodegaId) "
            + "and (:productoId is null or e.productoId = :productoId) order by e.productoNombre, e.bodega.nombre")
    List<Existencia> buscar(@Param("bodegaId") Long bodegaId, @Param("productoId") Long productoId);

    /** Total de unidades de cada producto sumando todas las bodegas: [productoId, total]. */
    @Query("select e.productoId, sum(e.cantidad) from Existencia e group by e.productoId")
    List<Object[]> totalesPorProducto();

    /** Total de unidades de cada bodega: [bodegaId, total]. Sirve para mostrar cuánto guarda cada una. */
    @Query("select e.bodega.id, sum(e.cantidad) from Existencia e group by e.bodega.id")
    List<Object[]> totalesPorBodega();

    /** Unidades que hay en una bodega (todos los productos). Una bodega con stock no se puede desactivar. */
    @Query("select coalesce(sum(e.cantidad), 0) from Existencia e where e.bodega.id = :bodegaId")
    long totalEnBodega(@Param("bodegaId") Long bodegaId);
}
