package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.config.PropiedadesPortal;
import co.edu.unipacifico.logistica.portal.seguridad.ManejadorFalloLogin;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Pantalla de acceso. El formulario se envía a /login, que procesa Spring Security
 * (ver SeguridadPortalConfig y ProveedorAutenticacionApi); aquí solo se muestra la página.
 *
 * Si el intento anterior falló, ManejadorFalloLogin dejó el motivo en la sesión: se lee una sola vez y se borra.
 */
@Controller
public class LoginController {

    private final PropiedadesPortal propiedades;

    public LoginController(PropiedadesPortal propiedades) {
        this.propiedades = propiedades;
    }

    @GetMapping("/login")
    public String acceso(Authentication auth, HttpSession sesion, Model model) {
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:/principal";   // ya tiene sesión
        }
        model.addAttribute("tipoError", sesion.getAttribute(ManejadorFalloLogin.ATRIBUTO_TIPO));
        model.addAttribute("mensajeError", sesion.getAttribute(ManejadorFalloLogin.ATRIBUTO_MENSAJE));
        model.addAttribute("ultimoUsuario", sesion.getAttribute(ManejadorFalloLogin.ATRIBUTO_USUARIO));
        sesion.removeAttribute(ManejadorFalloLogin.ATRIBUTO_TIPO);
        sesion.removeAttribute(ManejadorFalloLogin.ATRIBUTO_MENSAJE);
        sesion.removeAttribute(ManejadorFalloLogin.ATRIBUTO_USUARIO);
        model.addAttribute("mostrarCuentasDemo", propiedades.mostrarCuentasDemo());
        return "login";
    }
}
