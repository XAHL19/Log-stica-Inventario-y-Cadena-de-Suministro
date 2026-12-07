package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.ExistenciaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.MovimientoRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.ExistenciaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.MovimientoRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.ResumenStockRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.SerieMensualRespuesta;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas de solo lectura: existencias, alertas de reposición, kardex y la serie mensual del tablero.
 */
@Service
public class ConsultaService {

    /** Filas que se devuelven por defecto en pantalla y máximo que se permite (reportes). */
    public static final int LIMITE_PANTALLA = 300;
    public static final int LIMITE_REPORTE = 10_000;

    private static final int MAX_MESES = 24;

    private final ExistenciaRepository existencias;
    private final MovimientoRepository movimientos;
    private final CatalogoCliente catalogo;
    private final Clock reloj;

    public ConsultaService(ExistenciaRepository existencias, MovimientoRepository movimientos,
                           CatalogoCliente catalogo, Clock reloj) {
        this.existencias = existencias;
        this.movimientos = movimientos;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    /** Existencias por producto y bodega, con su valor. Ambos filtros son opcionales. */
    @Transactional(readOnly = true)
    public List<ExistenciaRespuesta> existencias(Long bodegaId, Long productoId) {
        return existencias.buscar(bodegaId, productoId).stream().map(ExistenciaRespuesta::de).toList();
    }

    /**
     * Stock total de cada producto ACTIVO frente a su mínimo y su máximo. El mínimo y el máximo son del catálogo,
     * por eso se le pregunta a catalogo-service (si no responde, esta consulta falla con 503 y el resto del
     * servicio sigue funcionando).
     */
    public List<ResumenStockRespuesta> resumen() {
        List<ProductoCatalogo> activos = catalogo.productosActivos();
        Map<Long, Integer> totales = new HashMap<>();
        for (Object[] fila : existencias.totalesPorProducto()) {
            totales.put((Long) fila[0], ((Number) fila[1]).intValue());
        }
        return activos.stream()
                .map(p -> ResumenStockRespuesta.de(p, totales.getOrDefault(p.id(), 0)))
                .toList();
    }

    /** Productos cuyo stock total está por debajo del mínimo (hay que comprar). */
    public List<ResumenStockRespuesta> alertas() {
        return resumen().stream().filter(r -> ResumenStockRespuesta.BAJO.equals(r.nivel())).toList();
    }

    /**
     * Kardex: los movimientos más recientes primero. Las fechas son inclusivas (desde el inicio de "desde" hasta el
     * final de "hasta").
     *
     * @param limite cuántas filas como máximo; sin indicar son 300, y nunca más de 10.000
     */
    @Transactional(readOnly = true)
    public List<MovimientoRespuesta> movimientos(Long productoId, Long bodegaId, String tipo, String concepto,
                                                 LocalDate desde, LocalDate hasta, Integer limite) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new ReglaNegocioException("hasta", "La fecha final no puede ser anterior a la inicial");
        }
        int maximo = limite == null ? LIMITE_PANTALLA : Math.min(Math.max(limite, 1), LIMITE_REPORTE);
        LocalDateTime inicio = desde == null ? null : desde.atStartOfDay();
        LocalDateTime fin = hasta == null ? null : hasta.plusDays(1).atStartOfDay();
        return movimientos.buscar(productoId, bodegaId, Normalizacion.vacioANull(tipo),
                        Normalizacion.vacioANull(concepto), inicio, fin, PageRequest.of(0, maximo))
                .stream().map(MovimientoRespuesta::de).toList();
    }

    /**
     * Unidades que entraron y salieron cada mes, de los últimos "meses" meses (el actual incluido). Los meses sin
     * movimientos aparecen en cero para que la gráfica no tenga huecos. Las transferencias no cuentan: solo cambian
     * la mercancía de lugar.
     */
    @Transactional(readOnly = true)
    public List<SerieMensualRespuesta> mensual(int meses) {
        int cuantos = Math.min(Math.max(meses, 1), MAX_MESES);
        YearMonth actual = YearMonth.now(reloj);
        YearMonth primero = actual.minusMonths(cuantos - 1L);

        // mes -> [entradas, salidas], con todos los meses en cero de entrada
        Map<YearMonth, long[]> acumulado = new LinkedHashMap<>();
        for (YearMonth mes = primero; !mes.isAfter(actual); mes = mes.plusMonths(1)) {
            acumulado.put(mes, new long[2]);
        }
        for (Object[] fila : movimientos.totalesMensuales(primero.atDay(1).atStartOfDay())) {
            YearMonth mes = YearMonth.of(((Number) fila[0]).intValue(), ((Number) fila[1]).intValue());
            long unidades = ((Number) fila[3]).longValue();
            long[] casilla = acumulado.get(mes);
            if (casilla != null) {
                casilla[Movimiento.ENTRADA.equals(fila[2]) ? 0 : 1] += unidades;
            }
        }
        return acumulado.entrySet().stream()
                .map(e -> new SerieMensualRespuesta(e.getKey().toString(), e.getValue()[0], e.getValue()[1]))
                .toList();
    }
}
