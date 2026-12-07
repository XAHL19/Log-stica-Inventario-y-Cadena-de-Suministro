package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.dto.LineaDto;
import co.edu.unipacifico.logistica.portal.dto.Rotulos;
import co.edu.unipacifico.logistica.portal.dto.SalidaDto;
import co.edu.unipacifico.logistica.portal.formulario.SalidaForm;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Pantallas de salidas: mercancía que sale de una bodega por una causa distinta del despacho
 * (venta directa, merma, ajuste de inventario o consumo interno). Los envíos a clientes con transportador
 * se hacen desde Despachos, que descuenta el stock por su cuenta.
 *
 *   GET  /salidas/             lista de las últimas salidas
 *   GET  /salidas/crear        formulario                POST /salidas/crear
 *   GET  /salidas/{id}         detalle con sus productos
 *   POST /salidas/{id}/anular  anular (solo administrador y coordinador); las unidades regresan a la bodega
 *
 * Si no hay stock suficiente, inventario-service rechaza la salida completa (no se descuenta nada a medias) y aquí
 * se muestra su mensaje junto al formulario, con lo que el usuario escribió.
 */
@Controller
@RequestMapping("/salidas")
public class SalidaController {

    /** Tipos de salida con el nombre que ve el usuario. El orden es el del selector. */
    private static final Map<String, String> TIPOS = new LinkedHashMap<>();

    static {
        for (String tipo : List.of("VENTA", "MERMA", "AJUSTE", "CONSUMO_INTERNO")) {
            TIPOS.put(tipo, Rotulos.concepto(tipo));
        }
    }

    private final InventarioCliente inventario;
    private final CatalogoCliente catalogo;

    public SalidaController(InventarioCliente inventario, CatalogoCliente catalogo) {
        this.inventario = inventario;
        this.catalogo = catalogo;
    }

    @GetMapping({"", "/"})
    public String listar(Model model) {
        model.addAttribute("salidas", inventario.salidas());
        return "salidas/index";
    }

    // ------------------------------------------------------------------ registrar

    @GetMapping("/crear")
    public String nueva(Model model) {
        model.addAttribute("salida", new SalidaForm());
        return formulario(model);
    }

    @PostMapping("/crear")
    public String registrar(@Valid @ModelAttribute("salida") SalidaForm formulario, BindingResult resultado,
                            Model model, RedirectAttributes mensajes) {
        // El cliente solo tiene sentido en una venta; en los demás tipos se descarta aunque el navegador lo envíe.
        if (!"VENTA".equals(formulario.getTipo())) {
            formulario.setClienteId(null);
        }
        if (!resultado.hasErrors()) {
            try {
                SalidaDto creada = inventario.registrarSalida(formulario);
                int unidades = creada.lineas() == null ? 0 : creada.lineas().stream().mapToInt(LineaDto::cantidad).sum();
                mensajes.addFlashAttribute("mensaje", "Salida " + creada.numero() + " registrada: " + unidades
                        + (unidades == 1 ? " unidad" : " unidades") + " de " + creada.bodegaNombre() + ".");
                return "redirect:/salidas/" + creada.id();
            }
            catch (ApiException e) {
                // Stock insuficiente (422), cliente desactivado, catálogo sin respuesta (503)...
                ErroresFormulario.aplicar(resultado, e);
            }
            catch (ServicioNoDisponibleException e) {
                ErroresFormulario.aplicar(resultado, e, "salidas");
            }
        }
        return formulario(model);
    }

    // ------------------------------------------------------------------ detalle y anulación

    @GetMapping("/{id}")
    public String detalle(@PathVariable long id, Model model) {
        model.addAttribute("doc", inventario.salida(id));
        return "salidas/detalle";
    }

    @PostMapping("/{id}/anular")
    public String anular(@PathVariable long id, RedirectAttributes mensajes) {
        try {
            SalidaDto anulada = inventario.anularSalida(id);
            mensajes.addFlashAttribute("mensaje", "Salida " + anulada.numero()
                    + " anulada: las unidades regresaron a la bodega y el movimiento quedó en el kardex.");
        }
        catch (ApiException e) {
            if (e.esNoEncontrado()) {
                throw e;
            }
            mensajes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/salidas/" + id;
    }

    // ------------------------------------------------------------------ apoyo

    /** Opciones del formulario: bodegas, productos y clientes activos, y el stock actual para avisar si no alcanza. */
    private String formulario(Model model) {
        model.addAttribute("bodegas", inventario.bodegas(null, true));
        model.addAttribute("productos", catalogo.productos(null, null, true));
        model.addAttribute("clientes", catalogo.clientes(true));
        model.addAttribute("tipos", TIPOS);
        model.addAttribute("stockJson", StockJson.de(inventario.existencias(null, null)));
        model.addAttribute("hoy", LocalDate.now());
        return "salidas/formulario";
    }
}
