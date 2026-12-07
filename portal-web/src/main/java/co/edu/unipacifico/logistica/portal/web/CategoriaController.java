package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.dto.CategoriaDto;
import co.edu.unipacifico.logistica.portal.formulario.CategoriaForm;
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
 * Pantallas de categorías. Se pueden activar o desactivar, y eliminar solo si no tienen productos
 * (la regla la aplica catalogo-service; el portal además oculta el botón cuando hay productos).
 */
@Controller
@RequestMapping("/categorias")
public class CategoriaController {

    private final CatalogoCliente catalogo;

    public CategoriaController(CatalogoCliente catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(defaultValue = "false") boolean inactivos, Model model) {
        model.addAttribute("categorias", catalogo.categorias(!inactivos));
        model.addAttribute("verInactivos", inactivos);
        return "categorias/index";
    }

    @GetMapping("/crear")
    public String nueva(Model model) {
        model.addAttribute("categoria", new CategoriaForm());
        model.addAttribute("actual", null);
        return "categorias/formulario";
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("categoria") CategoriaForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                CategoriaDto creada = catalogo.crearCategoria(formulario);
                mensajes.addFlashAttribute("mensaje", "Categoría «" + creada.nombre() + "» creada.");
                return "redirect:/categorias/";
            }
            catch (ApiException e) {
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", null);
        return "categorias/formulario";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        CategoriaDto actual = catalogo.categoria(id);
        model.addAttribute("categoria", CategoriaForm.de(actual));
        model.addAttribute("actual", actual);
        return "categorias/formulario";
    }

    @PostMapping("/editar/{id}")
    public String guardar(@PathVariable long id, @Valid @ModelAttribute("categoria") CategoriaForm formulario,
                          BindingResult resultado, Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                CategoriaDto editada = catalogo.actualizarCategoria(id, formulario);
                mensajes.addFlashAttribute("mensaje", "Categoría «" + editada.nombre() + "» actualizada.");
                return "redirect:/categorias/";
            }
            catch (ApiException e) {
                if (e.esNoEncontrado()) {
                    throw e;
                }
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", catalogo.categoria(id));
        return "categorias/formulario";
    }

    @PostMapping("/estado/{id}")
    public String cambiarEstado(@PathVariable long id, @RequestParam boolean activo,
                                @RequestParam(defaultValue = "false") boolean inactivos, RedirectAttributes mensajes) {
        CategoriaDto categoria = catalogo.estadoCategoria(id, activo);
        mensajes.addFlashAttribute("mensaje", "«" + categoria.nombre() + "» quedó " + (activo ? "activa." : "inactiva."));
        if (inactivos) {
            mensajes.addAttribute("inactivos", true);
        }
        return "redirect:/categorias/";
    }

    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable long id, RedirectAttributes mensajes) {
        try {
            catalogo.eliminarCategoria(id);
            mensajes.addFlashAttribute("mensaje", "La categoría se eliminó.");
        }
        catch (ApiException e) {
            // Normalmente: "La categoría tiene N producto(s). Desactívela en lugar de eliminarla."
            mensajes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/categorias/";
    }
}
