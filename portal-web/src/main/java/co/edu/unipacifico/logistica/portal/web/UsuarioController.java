package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.seguridad.Roles;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Gestión de usuarios y roles. Solo administradores (ver SeguridadPortalConfig); los datos son de usuarios-service. */
@Controller
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuariosCliente usuarios;

    public UsuarioController(UsuariosCliente usuarios) {
        this.usuarios = usuarios;
    }

    @ModelAttribute("rolesAsignables")
    public List<String> rolesAsignables() {
        return Roles.ASIGNABLES;
    }

    @GetMapping({"", "/"})
    public String listar(Model model) {
        model.addAttribute("usuarios", usuarios.listar());
        return "usuarios/index";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        model.addAttribute("usuario", usuarios.buscar(id));
        return "usuarios/editarUsuario";
    }

    @PostMapping("/editar/{id}")
    public String actualizar(@PathVariable long id,
                             @RequestParam(name = "roles", required = false) List<String> roles,
                             @RequestParam(name = "enabled", defaultValue = "false") boolean activa,
                             RedirectAttributes mensajes) {
        try {
            usuarios.actualizar(id, roles == null ? List.of() : roles, activa);
            mensajes.addFlashAttribute("mensaje",
                    "Usuario actualizado. Los cambios aplican por completo en su próximo inicio de sesión.");
            return "redirect:/usuarios/";
        }
        catch (ApiException e) {
            // Por ejemplo: un administrador intentó quitarse su propio rol (422 REGLA_NEGOCIO).
            mensajes.addFlashAttribute("error", e.getMessage());
            return "redirect:/usuarios/editar/" + id;
        }
    }

    @PostMapping("/desbloquear/{id}")
    public String desbloquear(@PathVariable long id, RedirectAttributes mensajes) {
        usuarios.desbloquear(id);
        mensajes.addFlashAttribute("mensaje", "La cuenta quedó desbloqueada.");
        return "redirect:/usuarios/";
    }
}
