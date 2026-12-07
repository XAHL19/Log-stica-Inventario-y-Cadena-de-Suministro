package co.edu.unipacifico.logistica.portal.seguridad;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * El usuario con sesión abierta en el portal. Se crea al iniciar sesión con lo que responde usuarios-service
 * y vive en la sesión del servidor (HttpSession), no en el navegador.
 *
 * @param token         JWT que se reenvía a los servicios en cada llamada
 * @param expiraEn      cuándo vence el token
 * @param ultimoAcceso  fecha del inicio de sesión anterior (para mostrarla en el tablero); puede ser null
 */
public record UsuarioPortal(
        Long id,
        String login,
        String nombreCompleto,
        String email,
        List<String> roles,
        String token,
        Instant expiraEn,
        LocalDateTime ultimoAcceso) implements AuthenticatedPrincipal, Serializable {

    /** Spring Security usa este nombre como "nombre del usuario" (Principal.getName()). */
    @Override
    public String getName() {
        return login;
    }
}
