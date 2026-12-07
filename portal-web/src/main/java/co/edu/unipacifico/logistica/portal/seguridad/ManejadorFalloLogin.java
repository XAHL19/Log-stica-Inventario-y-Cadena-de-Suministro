package co.edu.unipacifico.logistica.portal.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * Qué hace el portal cuando el inicio de sesión falla: guarda en la sesión el tipo de error, el mensaje
 * y el usuario que se intentó, y vuelve a la pantalla de acceso (LoginController los lee y los borra).
 *
 * Tipos: "credenciales", "bloqueada", "deshabilitada" y "servicio" (usuarios-service no responde).
 */
@Component
public class ManejadorFalloLogin implements AuthenticationFailureHandler {

    public static final String ATRIBUTO_TIPO = "ACCESO_ERROR_TIPO";
    public static final String ATRIBUTO_MENSAJE = "ACCESO_ERROR_MENSAJE";
    public static final String ATRIBUTO_USUARIO = "ACCESO_ULTIMO_USUARIO";

    @Override
    public void onAuthenticationFailure(HttpServletRequest peticion, HttpServletResponse respuesta,
                                        AuthenticationException excepcion) throws IOException {
        HttpSession sesion = peticion.getSession();
        sesion.setAttribute(ATRIBUTO_TIPO, tipo(excepcion));
        sesion.setAttribute(ATRIBUTO_MENSAJE, excepcion.getMessage());
        sesion.setAttribute(ATRIBUTO_USUARIO, peticion.getParameter("username"));
        respuesta.sendRedirect(peticion.getContextPath() + "/login?error");
    }

    private static String tipo(AuthenticationException excepcion) {
        if (excepcion instanceof BadCredentialsException) {
            return "credenciales";
        }
        if (excepcion instanceof LockedException) {
            return "bloqueada";
        }
        if (excepcion instanceof DisabledException) {
            return "deshabilitada";
        }
        return "servicio";
    }
}
