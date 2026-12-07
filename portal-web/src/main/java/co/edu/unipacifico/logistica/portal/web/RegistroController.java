package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.UsuarioResumen;
import co.edu.unipacifico.logistica.portal.formulario.RegistroForm;
import co.edu.unipacifico.logistica.portal.seguridad.Roles;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Registro público de cuentas. El portal valida el formulario y delega la creación a usuarios-service. */
@Controller
public class RegistroController {

    private final UsuariosCliente usuarios;

    public RegistroController(UsuariosCliente usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping("/registro")
    public String formulario(Model model) {
        model.addAttribute("usuario", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("usuario") RegistroForm formulario, BindingResult resultado,
                            RedirectAttributes mensajes) {
        if (resultado.hasErrors()) {
            formulario.setPassword(null);
            return "registro";
        }
        try {
            UsuarioResumen creado = usuarios.registrar(formulario);
            mensajes.addFlashAttribute("esAdministrador", creado.roles().contains(Roles.ADMIN));
            return "redirect:/registro?exito";
        }
        catch (ApiException e) {
            // Duplicados (409) o validaciones del servicio (400): se muestran junto al campo.
            ErroresFormulario.aplicar(resultado, e);
        }
        catch (ServicioNoDisponibleException e) {
            resultado.reject("servicio", e.getMessage());
        }
        formulario.setPassword(null);
        return "registro";
    }
}
