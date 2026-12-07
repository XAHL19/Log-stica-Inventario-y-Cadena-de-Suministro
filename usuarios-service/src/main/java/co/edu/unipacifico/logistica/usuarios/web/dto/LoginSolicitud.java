package co.edu.unipacifico.logistica.usuarios.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/auth/login. */
public record LoginSolicitud(
        @NotBlank(message = "Escriba su usuario")
        @Size(max = 50, message = "El usuario admite máximo 50 caracteres")
        String login,

        @NotBlank(message = "Escriba su contraseña")
        @Size(max = 100, message = "La contraseña admite máximo 100 caracteres")
        String password) {
}
