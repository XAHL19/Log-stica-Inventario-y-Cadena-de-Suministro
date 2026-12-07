package co.edu.unipacifico.logistica.inventario.config;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Respuestas de error de la capa de seguridad con el mismo formato que el resto de la API
 * (application/problem+json), para que el portal las entienda igual que cualquier otro error.
 *
 *  401  falta el token, es inválido o ya venció.
 *  403  el token es válido, pero el rol no permite esta operación.
 */
final class RespuestasSeguridad {

    static final AuthenticationEntryPoint NO_AUTENTICADO = (peticion, respuesta, excepcion) -> {
        respuesta.setHeader("WWW-Authenticate", "Bearer");
        escribir(respuesta, 401, "No autenticado",
                "Falta el token de acceso o ya venció. Inicie sesión de nuevo.", "NO_AUTENTICADO");
    };

    static final AccessDeniedHandler SIN_PERMISO = (peticion, respuesta, excepcion) ->
            escribir(respuesta, 403, "Sin permiso", "Su rol no permite realizar esta operación.", "SIN_PERMISO");

    private RespuestasSeguridad() {
    }

    /** Los textos son constantes del programa (no vienen del usuario), por eso se arma el JSON a mano. */
    private static void escribir(HttpServletResponse respuesta, int estado, String titulo,
                                 String detalle, String codigo) throws IOException {
        respuesta.setStatus(estado);
        respuesta.setCharacterEncoding("UTF-8");
        respuesta.setContentType("application/problem+json");
        respuesta.getWriter().write("{\"title\":\"" + titulo + "\",\"status\":" + estado
                + ",\"detail\":\"" + detalle + "\",\"codigo\":\"" + codigo + "\"}");
    }
}
