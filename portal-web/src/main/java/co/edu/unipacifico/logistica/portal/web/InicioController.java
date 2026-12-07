package co.edu.unipacifico.logistica.portal.web;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Páginas públicas de entrada y la página de acceso denegado. */
@Controller
public class InicioController {

    /** La raíz lleva al tablero si ya hay sesión, o a la portada si no. */
    @GetMapping("/")
    public String raiz(Authentication auth) {
        boolean conSesion = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        return conSesion ? "redirect:/principal" : "redirect:/home";
    }

    @GetMapping("/home")
    public String portada() {
        return "home";
    }

    /**
     * Spring Security reenvía aquí cualquier petición rechazada (sin permiso o con el token CSRF vencido) CONSERVANDO su
     * método. Si el envío rechazado era un formulario (POST), esta ruta debe aceptarlo también: con @GetMapping la
     * persona vería un error 405 en lugar de la página de acceso denegado.
     */
    @RequestMapping("/acceso-denegado")
    public String accesoDenegado() {
        return "error/acceso-denegado";
    }
}
