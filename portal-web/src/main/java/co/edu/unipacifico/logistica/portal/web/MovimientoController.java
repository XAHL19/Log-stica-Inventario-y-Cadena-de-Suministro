package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.MovimientoDto;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Kardex: el historial de todo lo que entró y salió, con el saldo que quedó después de cada movimiento.
 *
 *   GET /movimientos[?productoId=&bodegaId=&tipo=&concepto=&desde=&hasta=]
 *
 * Los filtros son opcionales y las fechas, inclusivas. La pantalla muestra los movimientos más recientes
 * (inventario-service limita la respuesta); el reporte en CSV trae hasta 10.000 filas con los mismos filtros.
 */
@Controller
@RequestMapping("/movimientos")
public class MovimientoController {

    private final InventarioCliente inventario;

    public MovimientoController(InventarioCliente inventario) {
        this.inventario = inventario;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(required = false) Long productoId,
                         @RequestParam(required = false) Long bodegaId,
                         @RequestParam(required = false) String tipo,
                         @RequestParam(required = false) String concepto,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                         Model model) {
        List<ExistenciaDto> existencias = inventario.existencias(null, null);

        List<MovimientoDto> movimientos = List.of();
        try {
            movimientos = inventario.movimientos(productoId, bodegaId, tipo, concepto, desde, hasta, null);
        }
        catch (ApiException e) {
            if (e.getEstado() >= 500) {
                throw e;
            }
            // Un filtro inválido (por ejemplo, fecha final anterior a la inicial): se explica sin perder los filtros.
            model.addAttribute("error", e.getMessage());
        }

        model.addAttribute("movimientos", movimientos);
        model.addAttribute("bodegas", OpcionesDeFiltro.bodegas(existencias));
        model.addAttribute("productos", OpcionesDeFiltro.productos(existencias));
        model.addAttribute("conceptos", OpcionesDeFiltro.conceptos());
        model.addAttribute("productoId", productoId);
        model.addAttribute("bodegaId", bodegaId);
        model.addAttribute("tipo", tipo);
        model.addAttribute("concepto", concepto);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("hoy", LocalDate.now());
        model.addAttribute("hayFiltros", productoId != null || bodegaId != null || desde != null || hasta != null
                || (tipo != null && !tipo.isBlank()) || (concepto != null && !concepto.isBlank()));
        return "movimientos/index";
    }
}
