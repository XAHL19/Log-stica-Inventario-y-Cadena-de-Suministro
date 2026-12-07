package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.dto.LineaDto;
import co.edu.unipacifico.logistica.portal.dto.TransferenciaDto;
import co.edu.unipacifico.logistica.portal.formulario.TransferenciaForm;
import jakarta.validation.Valid;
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
 * Pantallas de transferencias: traslado de mercancía de una bodega a otra. En un solo paso, atómico, el
 * servicio descuenta en el origen y suma en el destino; si algo falla no queda ninguna de las dos mitades.
 *
 *   GET  /transferencias/        lista de los últimos traslados
 *   GET  /transferencias/crear   formulario            POST /transferencias/crear
 *   GET  /transferencias/{id}    detalle con sus productos
 *
 * Las transferencias no se anulan: si un traslado se hizo por error, se registra otro en sentido contrario.
 */
@Controller
@RequestMapping("/transferencias")
public class TransferenciaController {

    private final InventarioCliente inventario;
    private final CatalogoCliente catalogo;

    public TransferenciaController(InventarioCliente inventario, CatalogoCliente catalogo) {
        this.inventario = inventario;
        this.catalogo = catalogo;
    }

    @GetMapping({"", "/"})
    public String listar(Model model) {
        model.addAttribute("transferencias", inventario.transferencias());
        return "transferencias/index";
    }

    // ------------------------------------------------------------------ registrar

    @GetMapping("/crear")
    public String nueva(Model model) {
        model.addAttribute("transferencia", new TransferenciaForm());
        return formulario(model);
    }

    @PostMapping("/crear")
    public String registrar(@Valid @ModelAttribute("transferencia") TransferenciaForm formulario, BindingResult resultado,
                            Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                TransferenciaDto creada = inventario.registrarTransferencia(formulario);
                int unidades = creada.lineas() == null ? 0 : creada.lineas().stream().mapToInt(LineaDto::cantidad).sum();
                mensajes.addFlashAttribute("mensaje", "Transferencia " + creada.numero() + " registrada: " + unidades
                        + (unidades == 1 ? " unidad" : " unidades") + " de " + creada.bodegaOrigenNombre()
                        + " a " + creada.bodegaDestinoNombre() + ".");
                return "redirect:/transferencias/" + creada.id();
            }
            catch (ApiException e) {
                // Origen igual al destino, stock insuficiente en el origen, bodega desactivada...
                ErroresFormulario.aplicar(resultado, e);
            }
            catch (ServicioNoDisponibleException e) {
                ErroresFormulario.aplicar(resultado, e, "transferencias");
            }
        }
        return formulario(model);
    }

    // ------------------------------------------------------------------ detalle

    @GetMapping("/{id}")
    public String detalle(@PathVariable long id, Model model) {
        model.addAttribute("doc", inventario.transferencia(id));
        return "transferencias/detalle";
    }

    // ------------------------------------------------------------------ apoyo

    private String formulario(Model model) {
        model.addAttribute("bodegas", inventario.bodegas(null, true));
        model.addAttribute("productos", catalogo.productos(null, null, true));
        model.addAttribute("stockJson", StockJson.de(inventario.existencias(null, null)));
        model.addAttribute("hoy", LocalDate.now());
        return "transferencias/formulario";
    }
}
