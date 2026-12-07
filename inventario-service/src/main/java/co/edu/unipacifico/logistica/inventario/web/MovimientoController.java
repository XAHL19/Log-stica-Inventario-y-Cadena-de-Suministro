package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.ConsultaService;
import co.edu.unipacifico.logistica.inventario.web.dto.MovimientoRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.SerieMensualRespuesta;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Kardex (solo lectura).
 *
 *   GET /api/movimientos?productoId=&bodegaId=&tipo=&concepto=&desde=2026-12-01&hasta=2026-12-31&limite=300
 *       movimientos más recientes primero. Todos los filtros son opcionales; las fechas son inclusivas.
 *   GET /api/movimientos/mensual?meses=6
 *       unidades que entraron y salieron por mes (para la gráfica del tablero)
 */
@RestController
@RequestMapping("/api/movimientos")
public class MovimientoController {

    private final ConsultaService consultas;

    public MovimientoController(ConsultaService consultas) {
        this.consultas = consultas;
    }

    @GetMapping
    public List<MovimientoRespuesta> listar(
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String concepto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer limite) {
        return consultas.movimientos(productoId, bodegaId, tipo, concepto, desde, hasta, limite);
    }

    @GetMapping("/mensual")
    public List<SerieMensualRespuesta> mensual(@RequestParam(defaultValue = "6") int meses) {
        return consultas.mensual(meses);
    }
}
