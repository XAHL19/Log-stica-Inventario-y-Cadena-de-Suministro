package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.ConsultaService;
import co.edu.unipacifico.logistica.inventario.servicio.ReporteService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Descargas en CSV (se abren directamente en Excel).
 *
 *   GET /api/reportes/inventario.csv?bodegaId=&productoId=
 *   GET /api/reportes/movimientos.csv?productoId=&bodegaId=&tipo=&concepto=&desde=&hasta=
 *
 * Los filtros son los mismos de las consultas en pantalla; el reporte de movimientos admite hasta 10.000 filas.
 */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ConsultaService consultas;
    private final ReporteService reportes;

    public ReporteController(ConsultaService consultas, ReporteService reportes) {
        this.consultas = consultas;
        this.reportes = reportes;
    }

    @GetMapping("/inventario.csv")
    public ResponseEntity<byte[]> inventario(@RequestParam(required = false) Long bodegaId,
                                             @RequestParam(required = false) Long productoId) {
        byte[] contenido = reportes.inventarioCsv(consultas.existencias(bodegaId, productoId));
        return descarga(contenido, reportes.nombreArchivo("inventario"));
    }

    @GetMapping("/movimientos.csv")
    public ResponseEntity<byte[]> movimientos(
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String concepto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        byte[] contenido = reportes.movimientosCsv(consultas.movimientos(productoId, bodegaId, tipo, concepto,
                desde, hasta, ConsultaService.LIMITE_REPORTE));
        return descarga(contenido, reportes.nombreArchivo("movimientos"));
    }

    private static ResponseEntity<byte[]> descarga(byte[] contenido, String nombre) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nombre, StandardCharsets.UTF_8).build().toString())
                .body(contenido);
    }
}
