package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.dto.ProveedorDto;
import co.edu.unipacifico.logistica.portal.formulario.ProveedorForm;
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

/** Pantallas de proveedores (quien nos vende la mercancía). Se activan y desactivan; no se eliminan. */
@Controller
@RequestMapping("/proveedores")
public class ProveedorController {

    /** Tipos de documento ofrecidos en el formulario. */
    private static final List<String> TIPOS_DOCUMENTO = List.of("NIT", "CC", "CE", "PAS");

    private final CatalogoCliente catalogo;

    public ProveedorController(CatalogoCliente catalogo) {
        this.catalogo = catalogo;
    }

    @ModelAttribute("tiposDocumento")
    public List<String> tiposDocumento() {
        return TIPOS_DOCUMENTO;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(defaultValue = "false") boolean inactivos, Model model) {
        model.addAttribute("proveedores", catalogo.proveedores(!inactivos));
        model.addAttribute("verInactivos", inactivos);
        return "proveedores/index";
    }

    @GetMapping("/crear")
    public String nuevo(Model model) {
        model.addAttribute("proveedor", new ProveedorForm());
        model.addAttribute("actual", null);
        return "proveedores/formulario";
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("proveedor") ProveedorForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ProveedorDto creado = catalogo.crearProveedor(formulario);
                mensajes.addFlashAttribute("mensaje", "Proveedor «" + creado.razonSocial() + "» creado.");
                return "redirect:/proveedores/";
            }
            catch (ApiException e) {
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", null);
        return "proveedores/formulario";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        ProveedorDto actual = catalogo.proveedor(id);
        model.addAttribute("proveedor", ProveedorForm.de(actual));
        model.addAttribute("actual", actual);
        return "proveedores/formulario";
    }

    @PostMapping("/editar/{id}")
    public String guardar(@PathVariable long id, @Valid @ModelAttribute("proveedor") ProveedorForm formulario,
                          BindingResult resultado, Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ProveedorDto editado = catalogo.actualizarProveedor(id, formulario);
                mensajes.addFlashAttribute("mensaje", "Proveedor «" + editado.razonSocial() + "» actualizado.");
                return "redirect:/proveedores/";
            }
            catch (ApiException e) {
                if (e.esNoEncontrado()) {
                    throw e;
                }
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", catalogo.proveedor(id));
        return "proveedores/formulario";
    }

    @PostMapping("/estado/{id}")
    public String cambiarEstado(@PathVariable long id, @RequestParam boolean activo,
                                @RequestParam(defaultValue = "false") boolean inactivos, RedirectAttributes mensajes) {
        ProveedorDto proveedor = catalogo.estadoProveedor(id, activo);
        mensajes.addFlashAttribute("mensaje", "«" + proveedor.razonSocial() + "» quedó " + (activo ? "activo." : "inactivo."));
        if (inactivos) {
            mensajes.addAttribute("inactivos", true);
        }
        return "redirect:/proveedores/";
    }
}
