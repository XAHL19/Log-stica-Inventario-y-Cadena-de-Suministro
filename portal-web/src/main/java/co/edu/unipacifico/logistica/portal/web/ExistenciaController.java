package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenStockDto;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Inventario: cuánto hay, dónde y cuánto vale.
 *
 *   GET /existencias[?bodegaId=&productoId=]
 *
 * La pantalla junta dos consultas a inventario-service:
 *   - las existencias por producto y bodega (siempre disponibles), y
 *   - el resumen por producto frente a su mínimo y máximo, que además necesita el catálogo. Si el catálogo no
 *     responde, solo ese bloque se reemplaza por un aviso y el resto de la página sigue funcionando.
 */
@Controller
@RequestMapping("/existencias")
public class ExistenciaController {

    private static final Logger log = LoggerFactory.getLogger(ExistenciaController.class);

    private final InventarioCliente inventario;

    public ExistenciaController(InventarioCliente inventario) {
        this.inventario = inventario;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(required = false) Long bodegaId, @RequestParam(required = false) Long productoId,
                         Model model) {
        List<ExistenciaDto> todas = inventario.existencias(null, null);

        // Cifras clave: siempre sobre todo el inventario, sin importar el filtro del detalle.
        long unidades = todas.stream().mapToLong(ExistenciaDto::cantidad).sum();
        BigDecimal valor = todas.stream().map(ExistenciaDto::valorTotal).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long productosConStock = todas.stream().filter(e -> e.cantidad() > 0).map(ExistenciaDto::productoId).distinct().count();
        long bodegasConStock = todas.stream().filter(e -> e.cantidad() > 0).map(ExistenciaDto::bodegaId).distinct().count();
        model.addAttribute("unidades", unidades);
        model.addAttribute("valor", valor);
        model.addAttribute("productosConStock", productosConStock);
        model.addAttribute("bodegasConStock", bodegasConStock);

        // Detalle por bodega, con el filtro elegido.
        model.addAttribute("existencias", todas.stream()
                .filter(e -> bodegaId == null || e.bodegaId().equals(bodegaId))
                .filter(e -> productoId == null || e.productoId().equals(productoId))
                .toList());
        model.addAttribute("bodegas", OpcionesDeFiltro.bodegas(todas));
        model.addAttribute("productos", OpcionesDeFiltro.productos(todas));
        model.addAttribute("bodegaId", bodegaId);
        model.addAttribute("productoId", productoId);

        agregarResumen(model);
        return "existencias/index";
    }

    /** Stock total por producto frente a su mínimo y máximo (los que hay que reponer, primero). */
    private void agregarResumen(Model model) {
        try {
            List<ResumenStockDto> resumen = inventario.resumen().stream()
                    .sorted(Comparator.comparing(ResumenStockDto::bajo).reversed()
                            .thenComparing(ResumenStockDto::nombre, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            model.addAttribute("resumen", resumen);
            model.addAttribute("bajoMinimo", resumen.stream().filter(ResumenStockDto::bajo).count());
        }
        catch (ApiException | ServicioNoDisponibleException e) {
            log.warn("No se pudo calcular el resumen de stock: {}", e.getMessage());
            model.addAttribute("resumenError", "Por ahora no podemos comparar el stock con los mínimos y máximos de cada "
                    + "producto. Las existencias por bodega de abajo sí están al día.");
        }
    }
}
