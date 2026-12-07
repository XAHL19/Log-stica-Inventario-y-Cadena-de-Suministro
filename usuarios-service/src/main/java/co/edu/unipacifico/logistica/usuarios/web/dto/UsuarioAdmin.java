package co.edu.unipacifico.logistica.usuarios.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Vista de un usuario para el administrador (listado y edición de roles). */
public record UsuarioAdmin(
        Long id,
        String login,
        String nombreCompleto,
        String email,
        boolean enabled,
        List<String> roles,
        LocalDateTime ultimoAcceso,
        /** true si la cuenta está bloqueada ahora mismo por intentos fallidos. */
        boolean bloqueada) {
}
