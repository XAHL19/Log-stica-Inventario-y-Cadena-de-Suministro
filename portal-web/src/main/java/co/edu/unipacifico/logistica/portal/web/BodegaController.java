package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.dto.BodegaDto;
import co.edu.unipacifico.logistica.portal.formulario.BodegaForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pantallas de bodegas (dónde se guarda la mercancía). Los datos viven en inventario-service.
 *
 *   GET  /bodegas/            lista (filtro "ver inactivas")
 *   GET  /bodegas/crear       formulario nuevo        POST /bodegas/crear
 *   GET  /bodegas/editar/{id} formulario de edición   POST /bodegas/editar/{id}
 *   POST /bodegas/estado/{id} activar / desactivar (las bodegas no se eliminan)
 *
 * Una bodega con mercancía no puede desactivarse: el servicio responde 422 y aquí se muestra su mensaje.
 * Ver la lista lo puede hacer cualquier rol de bodega; crear, editar y cambiar el estado, solo administrador y
 * coordinador (SeguridadPortalConfig y, de nuevo, la API del servicio).
 */
@Controller
@RequestMapping("/bodegas")
public class BodegaController {

    private final InventarioCliente inventario;

    public BodegaController(InventarioCliente inventario) {
        this.inventario = inventario;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(defaultValue = "false") boolean inactivos, Model model) {
        model.addAttribute("bodegas", inventario.bodegas(null, !inactivos));
        model.addAttribute("verInactivos", inactivos);
        return "bodegas/index";
    }

    // ------------------------------------------------------------------ crear

    @GetMapping("/crear")
    public String nueva(Model model) {
        model.addAttribute("bodega", new BodegaForm());
        model.addAttribute("actual", null);
        return "bodegas/formulario";
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("bodega") BodegaForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                BodegaDto creada = inventario.crearBodega(formulario);
                mensajes.addFlashAttribute("mensaje", "Bodega «" + creada.nombre() + "» creada.");
                return "redirect:/bodegas/";
            }
            catch (ApiException e) {
                // Código repetido (409) y similares: se muestran junto al campo.
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", null);
        return "bodegas/formulario";
    }

    // ------------------------------------------------------------------ editar

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        BodegaDto actual = inventario.bodega(id);
        model.addAttribute("bodega", BodegaForm.de(actual));
        model.addAttribute("actual", actual);
        return "bodegas/formulario";
    }

    @PostMapping("/editar/{id}")
    public String guardar(@PathVariable long id, @Valid @ModelAttribute("bodega") BodegaForm formulario,
                          BindingResult resultado, Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                BodegaDto editada = inventario.actualizarBodega(id, formulario);
                mensajes.addFlashAttribute("mensaje", "Bodega «" + editada.nombre() + "» actualizada.");
                return "redirect:/bodegas/";
            }
            catch (ApiException e) {
                if (e.esNoEncontrado()) {
                    throw e;
                }
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", inventario.bodega(id));
        return "bodegas/formulario";
    }

    // ------------------------------------------------------------------ activar / desactivar

    @PostMapping("/estado/{id}")
    public String cambiarEstado(@PathVariable long id, @RequestParam boolean activo,
                                @RequestParam(defaultValue = "false") boolean inactivos, RedirectAttributes mensajes) {
        try {
            BodegaDto bodega = inventario.estadoBodega(id, activo);
            mensajes.addFlashAttribute("mensaje", "«" + bodega.nombre() + "» quedó " + (activo ? "activa." : "inactiva."));
        }
        catch (ApiException e) {
            if (e.esNoEncontrado()) {
                throw e;
            }
            // Lo habitual: la bodega todavía guarda mercancía y no puede desactivarse. El servicio explica cuánta.
            mensajes.addFlashAttribute("error", e.getMessage());
        }
        if (inactivos) {
            mensajes.addAttribute("inactivos", true);
        }
        return "redirect:/bodegas/";
    }
}
