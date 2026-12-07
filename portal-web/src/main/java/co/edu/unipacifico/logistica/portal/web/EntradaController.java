package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.dto.EntradaDto;
import co.edu.unipacifico.logistica.portal.dto.LineaDto;
import co.edu.unipacifico.logistica.portal.formulario.EntradaForm;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pantallas de entradas: mercancía que llega de un proveedor y se guarda en una bodega.
 *
 *   GET  /entradas/             lista de las últimas entradas
 *   GET  /entradas/crear        formulario                POST /entradas/crear
 *   GET  /entradas/{id}         detalle con sus productos
 *   POST /entradas/{id}/anular  anular (solo administrador y coordinador)
 *
 * Una entrada registrada no se edita ni se borra. Si hubo un error se anula, y la anulación deja su propio
 * rastro en el kardex. La numeración (ENT-00001...) la asigna inventario-service.
 *
 * Los proveedores y los productos vienen de catalogo-service; las bodegas y el guardado, de inventario-service.
 */
@Controller
@RequestMapping("/entradas")
public class EntradaController {

    /** IVA que muestra la vista previa de totales. El valor real lo calcula inventario-service. */
    private static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    private final InventarioCliente inventario;
    private final CatalogoCliente catalogo;

    public EntradaController(InventarioCliente inventario, CatalogoCliente catalogo) {
        this.inventario = inventario;
        this.catalogo = catalogo;
    }

    @GetMapping({"", "/"})
    public String listar(Model model) {
        model.addAttribute("entradas", inventario.entradas());
        return "entradas/index";
    }

    // ------------------------------------------------------------------ registrar

    @GetMapping("/crear")
    public String nueva(Model model) {
        model.addAttribute("entrada", new EntradaForm());
        return formulario(model);
    }

    @PostMapping("/crear")
    public String registrar(@Valid @ModelAttribute("entrada") EntradaForm formulario, BindingResult resultado,
                            Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                EntradaDto creada = inventario.registrarEntrada(formulario);
                int unidades = creada.lineas() == null ? 0 : creada.lineas().stream().mapToInt(LineaDto::cantidad).sum();
                mensajes.addFlashAttribute("mensaje", "Entrada " + creada.numero() + " registrada: " + unidades
                        + (unidades == 1 ? " unidad" : " unidades") + " en " + creada.bodegaNombre() + ".");
                return "redirect:/entradas/" + creada.id();
            }
            catch (ApiException e) {
                // Proveedor o producto desactivado, fecha futura, catálogo sin respuesta (503)...: se muestra en el formulario.
                ErroresFormulario.aplicar(resultado, e);
            }
            catch (ServicioNoDisponibleException e) {
                ErroresFormulario.aplicar(resultado, e, "entradas");
            }
        }
        return formulario(model);
    }

    // ------------------------------------------------------------------ detalle y anulación

    @GetMapping("/{id}")
    public String detalle(@PathVariable long id, Model model) {
        model.addAttribute("doc", inventario.entrada(id));
        model.addAttribute("tasaIva", TASA_IVA);
        return "entradas/detalle";
    }

    @PostMapping("/{id}/anular")
    public String anular(@PathVariable long id, RedirectAttributes mensajes) {
        try {
            EntradaDto anulada = inventario.anularEntrada(id);
            mensajes.addFlashAttribute("mensaje", "Entrada " + anulada.numero()
                    + " anulada: las unidades salieron de la bodega y el movimiento quedó en el kardex.");
        }
        catch (ApiException e) {
            if (e.esNoEncontrado()) {
                throw e;
            }
            // Ya estaba anulada, o parte de la mercancía ya salió y no alcanza para devolverla: el servicio lo explica.
            mensajes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/entradas/" + id;
    }

    // ------------------------------------------------------------------ apoyo

    /** Opciones que necesita el formulario: proveedores y productos activos y bodegas activas. */
    private String formulario(Model model) {
        model.addAttribute("proveedores", catalogo.proveedores(true));
        model.addAttribute("bodegas", inventario.bodegas(null, true));
        model.addAttribute("productos", catalogo.productos(null, null, true));
        model.addAttribute("tasaIva", TASA_IVA);
        model.addAttribute("hoy", LocalDate.now());
        return "entradas/formulario";
    }
}
