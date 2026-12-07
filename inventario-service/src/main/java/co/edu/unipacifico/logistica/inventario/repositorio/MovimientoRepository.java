package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acceso al kardex (`movimientos`): una fila por cada unidad que entra, sale o se transfiere, con su documento de
 * origen.
 */
public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    /** Kardex con filtros opcionales (null = sin filtrar), del más reciente al más antiguo. "hasta" es exclusivo. */
    @Query("select m from Movimiento m join fetch m.bodega "
            + "where (:productoId is null or m.productoId = :productoId) "
            + "and (:bodegaId is null or m.bodega.id = :bodegaId) "
            + "and (:tipo is null or m.tipo = :tipo) "
            + "and (:concepto is null or m.concepto = :concepto) "
            + "and (:desde is null or m.fecha >= :desde) "
            + "and (:hasta is null or m.fecha < :hasta) "
            + "order by m.id desc")
    List<Movimiento> buscar(@Param("productoId") Long productoId, @Param("bodegaId") Long bodegaId,
                            @Param("tipo") String tipo, @Param("concepto") String concepto,
                            @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                            Pageable limite);

    /** Movimientos que produjo una operación pedida por otro servicio, en el orden en que se hicieron. */
    @Query("select m from Movimiento m join fetch m.bodega where m.operacionClave = :clave order by m.id")
    List<Movimiento> porOperacion(@Param("clave") String clave);

    /**
     * Unidades movidas por mes y tipo desde una fecha: [año, mes, tipo, unidades]. Las transferencias no cuentan,
     * porque solo cambian la mercancía de lugar (saldría y entraría la misma cantidad).
     */
    @Query("select year(m.fecha), month(m.fecha), m.tipo, sum(m.cantidad) from Movimiento m "
            + "where m.fecha >= :desde and m.concepto <> 'TRANSFERENCIA' "
            + "group by year(m.fecha), month(m.fecha), m.tipo")
    List<Object[]> totalesMensuales(@Param("desde") LocalDateTime desde);
}
