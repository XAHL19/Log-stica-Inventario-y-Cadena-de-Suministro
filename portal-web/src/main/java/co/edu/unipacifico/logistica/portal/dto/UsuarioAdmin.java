package co.edu.unipacifico.logistica.portal.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** Vista de un usuario para el administrador (GET /api/usuarios de usuarios-service). */
public record UsuarioAdmin(
        Long id,
        String login,
        String nombreCompleto,
        String email,
        boolean enabled,
        List<String> roles,
        LocalDateTime ultimoAcceso,
        boolean bloqueada) {

    /** Iniciales para el círculo de la lista: "Ana Administradora" da "AA"; sin nombre, las dos primeras letras del login. */
    public String iniciales() {
        String base = nombreCompleto == null || nombreCompleto.isBlank() ? login : nombreCompleto.trim();
        String[] partes = base.split("\\s+");
        String letras = partes.length == 1
                ? partes[0].substring(0, Math.min(2, partes[0].length()))
                : "" + partes[0].charAt(0) + partes[partes.length - 1].charAt(0);
        return letras.toUpperCase(Locale.ROOT);
    }
}
