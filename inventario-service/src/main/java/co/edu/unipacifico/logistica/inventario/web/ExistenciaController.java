package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.ConsultaService;
import co.edu.unipacifico.logistica.inventario.web.dto.ExistenciaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.ResumenStockRespuesta;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consulta de existencias (solo lectura).
 *
 *   GET /api/existencias?bodegaId=&productoId=   stock por producto y bodega, con su valor
 *   GET /api/existencias/resumen                 stock total de cada producto activo frente a su mínimo y máximo
 *   GET /api/existencias/alertas                 solo los productos por debajo del mínimo (hay que comprar)
 */
@RestController
@RequestMapping("/api/existencias")
public class ExistenciaController {

    private final ConsultaService consultas;

    public ExistenciaController(ConsultaService consultas) {
        this.consultas = consultas;
    }

    @GetMapping
    public List<ExistenciaRespuesta> listar(@RequestParam(required = false) Long bodegaId,
                                            @RequestParam(required = false) Long productoId) {
        return consultas.existencias(bodegaId, productoId);
    }

    @GetMapping("/resumen")
    public List<ResumenStockRespuesta> resumen() {
        return consultas.resumen();
    }

    @GetMapping("/alertas")
    public List<ResumenStockRespuesta> alertas() {
        return consultas.alertas();
    }
}
