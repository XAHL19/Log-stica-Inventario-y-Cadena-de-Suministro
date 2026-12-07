package co.edu.unipacifico.logistica.usuarios.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/auth/registro. Nunca incluye el rol: el registro público no elige privilegios. */
public record RegistroSolicitud(
        @NotBlank(message = "El login es obligatorio")
        @Size(min = 3, max = 50, message = "El login debe tener entre 3 y 50 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]*$",
                message = "El login solo admite letras, números, punto, guion y guion bajo")
        String login,

        @Size(max = 60, message = "El nombre admite máximo 60 caracteres")
        String nombre,

        @Size(max = 50, message = "El apellido admite máximo 50 caracteres")
        String apellido,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 100, message = "El correo admite máximo 100 caracteres")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$",
                message = "La contraseña debe incluir al menos una letra y un número")
        String password) {
}
