package co.edu.unipacifico.logistica.usuarios.web.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Cuerpo de PUT /api/usuarios/{id}: reemplaza los roles y el estado de la cuenta. */
public record ActualizarUsuarioSolicitud(
        @NotNull(message = "Indique los roles (puede ser una lista vacía)")
        List<String> roles,

        @NotNull(message = "Indique si la cuenta está activa")
        Boolean enabled) {
}
