package co.edu.unipacifico.logistica.despachos.repositorio;

import co.edu.unipacifico.logistica.despachos.dominio.Despacho;
import co.edu.unipacifico.logistica.despachos.dominio.EstadoDespacho;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla `despachos` de despachos-service (sus productos y su historial viajan dentro del despacho). */
public interface DespachoRepository extends JpaRepository<Despacho, Long> {

    /**
     * Los despachos más recientes primero, con filtros opcionales (null = sin filtro).
     * El límite de filas lo da el Pageable.
     *
     * @param login si no es null, solo los de ese transportador
     */
    @Query("select d from Despacho d where (:estado is null or d.estado = :estado) "
            + "and (:login is null or d.transportadorLogin = :login) order by d.id desc")
    List<Despacho> buscar(@Param("estado") EstadoDespacho estado, @Param("login") String login, Pageable limite);

    /**
     * Trae el despacho BLOQUEADO hasta que termine la transacción. Todo cambio de estado pasa por aquí: si dos
     * personas intentan cambiar el mismo despacho a la vez, la segunda espera y luego ve el resultado de la primera.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Despacho d where d.id = :id")
    Optional<Despacho> bloquear(@Param("id") Long id);

    /** Cuántos despachos hay en cada estado: filas {estado, cantidad}. */
    @Query("select d.estado, count(d) from Despacho d "
            + "where (:login is null or d.transportadorLogin = :login) group by d.estado")
    List<Object[]> contarPorEstado(@Param("login") String login);

    /** Cuántos despachos tienen una operación con inventario sin confirmar. */
    @Query("select count(d) from Despacho d where d.operacionPendiente is not null "
            + "and (:login is null or d.transportadorLogin = :login)")
    long contarPendientesDeConfirmar(@Param("login") String login);
}
