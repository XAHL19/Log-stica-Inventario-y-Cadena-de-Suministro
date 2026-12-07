package co.edu.unipacifico.logistica.catalogo.web.dto;

import jakarta.validation.constraints.NotNull;

/** Cuerpo de PATCH /{id}/estado: deja el registro activo (true) o inactivo (false). */
public record EstadoSolicitud(
        @NotNull(message = "Indique si el registro queda activo o inactivo") Boolean activo) {
}
