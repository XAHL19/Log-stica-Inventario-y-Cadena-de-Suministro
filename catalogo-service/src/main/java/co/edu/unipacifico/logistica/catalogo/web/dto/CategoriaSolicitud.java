package co.edu.unipacifico.logistica.catalogo.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos que envía el cliente al crear o editar una categoría. Los mensajes son los que verá el usuario. */
public record CategoriaSolicitud(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 80, message = "El nombre admite máximo 80 caracteres")
        String nombre,

        @Size(max = 255, message = "La descripción admite máximo 255 caracteres")
        String descripcion) {
}
