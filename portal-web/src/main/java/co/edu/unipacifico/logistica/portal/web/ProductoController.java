package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.dto.CategoriaDto;
import co.edu.unipacifico.logistica.portal.dto.ProductoDto;
import co.edu.unipacifico.logistica.portal.formulario.ProductoForm;
import jakarta.validation.Valid;
import java.util.List;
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
 * Pantallas de productos. Los datos viven en catalogo-service; aquí solo se arma la página.
 *
 *   GET  /productos/            lista (filtros: categoría y "ver inactivos")
 *   GET  /productos/crear       formulario nuevo        POST /productos/crear
 *   GET  /productos/editar/{id} formulario de edición   POST /productos/editar/{id}
 *   POST /productos/estado/{id} activar / desactivar (los productos no se eliminan)
 *
 * Ver la lista lo puede hacer cualquier rol de bodega; crear, editar y cambiar el estado, solo
 * administrador y coordinador (SeguridadPortalConfig y, de nuevo, la API del servicio).
 */
@Controller
@RequestMapping("/productos")
public class ProductoController {

    /** Sugerencias para el campo "unidad de medida" (el campo admite cualquier texto de hasta 20 caracteres). */
    private static final List<String> UNIDADES = List.of("UND", "KG", "LT", "PAQ", "CAJA", "BULTO", "M");

    private final CatalogoCliente catalogo;

    public ProductoController(CatalogoCliente catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(required = false) Long categoria,
                         @RequestParam(defaultValue = "false") boolean inactivos, Model model) {
        model.addAttribute("productos", catalogo.productos(null, categoria, !inactivos));
        model.addAttribute("categorias", catalogo.categorias(false));
        model.addAttribute("categoriaSeleccionada", categoria);
        model.addAttribute("verInactivos", inactivos);
        return "productos/index";
    }

    // ------------------------------------------------------------------ crear

    @GetMapping("/crear")
    public String nuevo(Model model) {
        model.addAttribute("producto", new ProductoForm());
        return formulario(model, null);
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("producto") ProductoForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ProductoDto creado = catalogo.crearProducto(formulario);
                mensajes.addFlashAttribute("mensaje", "Producto «" + creado.nombre() + "» creado.");
                return "redirect:/productos/";
            }
            catch (ApiException e) {
                // Código repetido (409), categoría desactivada (422)...: se muestra junto al campo.
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        return formulario(model, null);
    }

    // ------------------------------------------------------------------ editar

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        ProductoDto actual = catalogo.producto(id);
        model.addAttribute("producto", ProductoForm.de(actual));
        return formulario(model, actual);
    }

    @PostMapping("/editar/{id}")
    public String guardar(@PathVariable long id, @Valid @ModelAttribute("producto") ProductoForm formulario,
                          BindingResult resultado, Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ProductoDto editado = catalogo.actualizarProducto(id, formulario);
                mensajes.addFlashAttribute("mensaje", "Producto «" + editado.nombre() + "» actualizado.");
                return "redirect:/productos/";
            }
            catch (ApiException e) {
                if (e.esNoEncontrado()) {
                    throw e;   // el producto ya no existe: página "no encontrado"
                }
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        return formulario(model, catalogo.producto(id));
    }

    // ------------------------------------------------------------------ activar / desactivar

    @PostMapping("/estado/{id}")
    public String cambiarEstado(@PathVariable long id, @RequestParam boolean activo,
                                @RequestParam(defaultValue = "false") boolean inactivos,
                                @RequestParam(required = false) Long categoria, RedirectAttributes mensajes) {
        ProductoDto producto = catalogo.estadoProducto(id, activo);
        mensajes.addFlashAttribute("mensaje", "«" + producto.nombre() + "» quedó " + (activo ? "activo." : "inactivo."));
        // Se vuelve a la misma vista (con o sin inactivos, con la misma categoría) para no perder el contexto.
        if (inactivos) {
            mensajes.addAttribute("inactivos", true);
        }
        if (categoria != null) {
            mensajes.addAttribute("categoria", categoria);
        }
        return "redirect:/productos/";
    }

    // ------------------------------------------------------------------ apoyo

    /** Datos que necesita la plantilla del formulario: categorías elegibles y, si se edita, el producto actual. */
    private String formulario(Model model, ProductoDto actual) {
        Long categoriaActual = actual == null ? null : actual.categoriaId();
        // Solo categorías activas; en edición se conserva la actual aunque se haya desactivado después.
        List<CategoriaDto> opciones = catalogo.categorias(false).stream()
                .filter(c -> c.activo() || c.id().equals(categoriaActual))
                .toList();
        model.addAttribute("categorias", opciones);
        model.addAttribute("unidades", UNIDADES);
        model.addAttribute("actual", actual);
        return "productos/formulario";
    }
}
