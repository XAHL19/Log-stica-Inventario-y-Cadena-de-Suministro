package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Reportes descargables en CSV (abren directamente en Excel).
 *
 *   GET /reportes/                        pantalla con los filtros y los botones de descarga
 *   GET /reportes/inventario.csv          existencias por producto y bodega, con su valor
 *   GET /reportes/movimientos.csv         kardex con los filtros que se elijan
 *
 * El archivo lo genera inventario-service; el portal solo lo reenvía al navegador con un nombre de archivo que
 * lleva la fecha, para no depender de que el navegador entienda el nombre que propone el servicio.
 */
@Controller
@RequestMapping("/reportes")
public class ReporteController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final InventarioCliente inventario;

    public ReporteController(InventarioCliente inventario) {
        this.inventario = inventario;
    }

    @GetMapping({"", "/"})
    public String reportes(Model model) {
        List<ExistenciaDto> existencias = inventario.existencias(null, null);
        model.addAttribute("bodegas", OpcionesDeFiltro.bodegas(existencias));
        model.addAttribute("productos", OpcionesDeFiltro.productos(existencias));
        model.addAttribute("conceptos", OpcionesDeFiltro.conceptos());
        model.addAttribute("hoy", LocalDate.now());
        return "reportes/index";
    }

    @GetMapping("/inventario.csv")
    public ResponseEntity<byte[]> inventarioCsv(@RequestParam(required = false) Long bodegaId,
                                                @RequestParam(required = false) Long productoId) {
        return descarga(inventario.inventarioCsv(bodegaId, productoId), "inventario");
    }

    @GetMapping("/movimientos.csv")
    public ResponseEntity<byte[]> movimientosCsv(
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String concepto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return descarga(inventario.movimientosCsv(productoId, bodegaId, tipo, concepto, desde, hasta), "movimientos");
    }

    private static ResponseEntity<byte[]> descarga(byte[] contenido, String nombre) {
        String archivo = nombre + "-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo, StandardCharsets.UTF_8).build().toString())
                .body(contenido);
    }
}
