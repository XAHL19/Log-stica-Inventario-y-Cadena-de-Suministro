package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos que envía el cliente al crear o editar una bodega. */
public record BodegaSolicitud(
        @NotBlank(message = "El código es obligatorio")
        @Size(max = 20, message = "Código: máximo 20 caracteres")
        String codigo,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "Nombre: máximo 100 caracteres")
        String nombre,

        @NotBlank(message = "La ciudad es obligatoria")
        @Size(max = 80, message = "Ciudad: máximo 80 caracteres")
        String ciudad,

        @Size(max = 200, message = "Dirección: máximo 200 caracteres")
        String direccion,

        @Size(max = 100, message = "Responsable: máximo 100 caracteres")
        String responsable,

        @Size(max = 30, message = "Teléfono: máximo 30 caracteres")
        String telefono) {
}
