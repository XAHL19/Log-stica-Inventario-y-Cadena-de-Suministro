package co.edu.unipacifico.logistica.usuarios.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Datos públicos de un usuario (nunca incluye la clave ni el hash). */
public record UsuarioResumen(
        Long id,
        String login,
        String nombreCompleto,
        String email,
        List<String> roles,
        /** Fecha del acceso anterior al actual; null si es el primero. */
        LocalDateTime ultimoAcceso) {
}
