package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.SesionExpiradaException;
import co.edu.unipacifico.logistica.portal.seguridad.Permisos;
import co.edu.unipacifico.logistica.portal.seguridad.Roles;
import co.edu.unipacifico.logistica.portal.seguridad.UsuarioPortal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Comportamiento común a todos los controladores: datos del usuario para el menú y traducción de los
 * fallos de comunicación con los microservicios en páginas comprensibles.
 */
@ControllerAdvice
public class ControladorGlobal {

    private static final Logger log = LoggerFactory.getLogger(ControladorGlobal.class);

    // ------------------------------------------------------------------ datos para todas las vistas

    /** Login del usuario con sesión, para mostrarlo en el menú. */
    @ModelAttribute("usuarioActual")
    public String usuarioActual(Authentication auth) {
        return auth != null ? auth.getName() : null;
    }

    /** Nombre completo del usuario con sesión. */
    @ModelAttribute("nombreUsuario")
    public String nombreUsuario(Authentication auth) {
        return auth != null && auth.getPrincipal() instanceof UsuarioPortal u ? u.nombreCompleto() : null;
    }

    /** Permisos del usuario con sesión, para mostrar solo las opciones que puede usar. */
    @ModelAttribute("permisos")
    public Permisos permisos(Authentication auth) {
        return Permisos.de(auth);
    }

    /** Permite a las vistas mostrar "Coordinador logístico" en lugar de "ROLE_COORDINADOR". */
    @ModelAttribute("etiquetaRol")
    public Function<String, String> etiquetaRol() {
        return Roles::etiqueta;
    }

    /** Iniciales para el círculo del usuario en el encabezado: "Ana Administradora" da "AA". */
    @ModelAttribute("iniciales")
    public String iniciales(Authentication auth) {
        String nombre = nombreUsuario(auth);
        if (nombre == null || nombre.isBlank()) {
            nombre = usuarioActual(auth);
        }
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        String[] partes = nombre.trim().split("\\s+");
        String iniciales = partes.length == 1
                ? partes[0].substring(0, Math.min(2, partes[0].length()))
                : "" + partes[0].charAt(0) + partes[partes.length - 1].charAt(0);
        return iniciales.toUpperCase(Locale.ROOT);
    }

    /** Rol de mayor jerarquía del usuario, con su nombre legible ("Administrador", "Transportador"...). */
    @ModelAttribute("rolPrincipal")
    public String rolPrincipal(Authentication auth) {
        if (auth == null) {
            return "";
        }
        Set<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        // ASIGNABLES ya viene ordenada de mayor a menor jerarquía.
        return Roles.etiqueta(Roles.ASIGNABLES.stream().filter(roles::contains).findFirst().orElse(Roles.SIN_ROL));
    }

    // ------------------------------------------------------------------ fallos de los servicios

    /**
     * Un servicio no respondió (caída parcial). Se muestra una página que dice cuál y deja volver
     * a intentar; el resto del portal sigue funcionando.
     */
    @ExceptionHandler(ServicioNoDisponibleException.class)
    public String servicioNoDisponible(ServicioNoDisponibleException e, HttpServletResponse respuesta,
                                       Authentication auth, Model model) {
        log.warn("Servicio '{}' no disponible: {}", e.getServicio(), e.getCause() == null ? "" : e.getCause().toString());
        respuesta.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        completar(model, auth);
        model.addAttribute("mensaje", e.getMessage());
        model.addAttribute("servicio", e.getServicio());
        return "error/servicio-no-disponible";
    }

    /** El token venció: se cierra la sesión del portal y se vuelve a la pantalla de acceso. */
    @ExceptionHandler(SesionExpiradaException.class)
    public String sesionExpirada(HttpServletRequest peticion) {
        HttpSession sesion = peticion.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();
        return "redirect:/login?expirada";
    }

    /** Errores de un servicio que el controlador no atendió: 404, falta de permiso u otro. */
    @ExceptionHandler(ApiException.class)
    public String errorDeServicio(ApiException e, HttpServletResponse respuesta, Authentication auth, Model model) {
        completar(model, auth);
        model.addAttribute("mensaje", e.getMessage());
        if (e.esNoEncontrado()) {
            respuesta.setStatus(HttpStatus.NOT_FOUND.value());
            return "error/no-encontrado";
        }
        if (e.esSinPermiso()) {
            respuesta.setStatus(HttpStatus.FORBIDDEN.value());
            return "error/acceso-denegado";
        }
        log.warn("Error de servicio ({} {}): {}", e.getEstado(), e.getCodigo(), e.getMessage());
        respuesta.setStatus(HttpStatus.BAD_GATEWAY.value());
        return "error/error-servicio";
    }

    /** Los métodos @ExceptionHandler no reciben los @ModelAttribute de arriba; aquí se agregan a mano. */
    private void completar(Model model, Authentication auth) {
        model.addAttribute("usuarioActual", usuarioActual(auth));
        model.addAttribute("nombreUsuario", nombreUsuario(auth));
        model.addAttribute("permisos", permisos(auth));
        model.addAttribute("etiquetaRol", etiquetaRol());
        model.addAttribute("iniciales", iniciales(auth));
        model.addAttribute("rolPrincipal", rolPrincipal(auth));
    }
}
