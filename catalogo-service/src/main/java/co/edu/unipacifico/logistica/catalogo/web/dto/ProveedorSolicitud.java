package co.edu.unipacifico.logistica.catalogo.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos que envía el cliente al crear o editar un proveedor. */
public record ProveedorSolicitud(
        @NotBlank(message = "El tipo de documento es obligatorio")
        @Size(max = 20, message = "El tipo de documento admite máximo 20 caracteres")
        String tipoDocumento,

        @NotBlank(message = "El número de documento es obligatorio")
        @Size(max = 30, message = "El número de documento admite máximo 30 caracteres")
        String numeroDocumento,

        @NotBlank(message = "La razón social es obligatoria")
        @Size(max = 120, message = "La razón social admite máximo 120 caracteres")
        String razonSocial,

        @Size(max = 100, message = "La persona de contacto admite máximo 100 caracteres")
        String contacto,

        @Size(max = 30, message = "El teléfono admite máximo 30 caracteres")
        String telefono,

        @Size(max = 120, message = "El correo admite máximo 120 caracteres")
        @Email(message = "El correo no es válido")
        String correo,

        @Size(max = 200, message = "La dirección admite máximo 200 caracteres")
        String direccion,

        @Size(max = 80, message = "La ciudad admite máximo 80 caracteres")
        String ciudad) {
}
