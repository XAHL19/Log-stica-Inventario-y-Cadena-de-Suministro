package co.edu.unipacifico.logistica.portal.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Datos de un usuario tal como los entrega usuarios-service (no incluye la clave). */
public record UsuarioResumen(
        Long id,
        String login,
        String nombreCompleto,
        String email,
        List<String> roles,
        LocalDateTime ultimoAcceso) {
}
