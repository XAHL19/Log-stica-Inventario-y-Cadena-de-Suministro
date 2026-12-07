package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.dto.ClienteDto;
import co.edu.unipacifico.logistica.portal.formulario.ClienteForm;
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

/** Pantallas de clientes (a quienes se les despacha mercancía). Se activan y desactivan; no se eliminan. */
@Controller
@RequestMapping("/clientes")
public class ClienteController {

    private static final List<String> TIPOS_DOCUMENTO = List.of("NIT", "CC", "CE", "PAS");

    private final CatalogoCliente catalogo;

    public ClienteController(CatalogoCliente catalogo) {
        this.catalogo = catalogo;
    }

    @ModelAttribute("tiposDocumento")
    public List<String> tiposDocumento() {
        return TIPOS_DOCUMENTO;
    }

    @GetMapping({"", "/"})
    public String listar(@RequestParam(defaultValue = "false") boolean inactivos, Model model) {
        model.addAttribute("clientes", catalogo.clientes(!inactivos));
        model.addAttribute("verInactivos", inactivos);
        return "clientes/index";
    }

    @GetMapping("/crear")
    public String nuevo(Model model) {
        model.addAttribute("cliente", new ClienteForm());
        model.addAttribute("actual", null);
        return "clientes/formulario";
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("cliente") ClienteForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ClienteDto creado = catalogo.crearCliente(formulario);
                mensajes.addFlashAttribute("mensaje", "Cliente «" + creado.nombres() + "» creado.");
                return "redirect:/clientes/";
            }
            catch (ApiException e) {
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", null);
        return "clientes/formulario";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        ClienteDto actual = catalogo.cliente(id);
        model.addAttribute("cliente", ClienteForm.de(actual));
        model.addAttribute("actual", actual);
        return "clientes/formulario";
    }

    @PostMapping("/editar/{id}")
    public String guardar(@PathVariable long id, @Valid @ModelAttribute("cliente") ClienteForm formulario,
                          BindingResult resultado, Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                ClienteDto editado = catalogo.actualizarCliente(id, formulario);
                mensajes.addFlashAttribute("mensaje", "Cliente «" + editado.nombres() + "» actualizado.");
                return "redirect:/clientes/";
            }
            catch (ApiException e) {
                if (e.esNoEncontrado()) {
                    throw e;
                }
                ErroresFormulario.aplicar(resultado, e);
            }
        }
        model.addAttribute("actual", catalogo.cliente(id));
        return "clientes/formulario";
    }

    @PostMapping("/estado/{id}")
    public String cambiarEstado(@PathVariable long id, @RequestParam boolean activo,
                                @RequestParam(defaultValue = "false") boolean inactivos, RedirectAttributes mensajes) {
        ClienteDto cliente = catalogo.estadoCliente(id, activo);
        mensajes.addFlashAttribute("mensaje", "«" + cliente.nombres() + "» quedó " + (activo ? "activo." : "inactivo."));
        if (inactivos) {
            mensajes.addAttribute("inactivos", true);
        }
        return "redirect:/clientes/";
    }
}
