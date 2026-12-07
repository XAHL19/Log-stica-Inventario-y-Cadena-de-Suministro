package co.edu.unipacifico.logistica.despachos.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/despachos/{id}/asignacion: el transportador (y el vehículo) que llevará el despacho. */
public record AsignacionSolicitud(
        @NotNull(message = "Seleccione el transportador")
        Long transportadorId,

        @Size(max = 20, message = "Vehículo: máximo 20 caracteres")
        String vehiculo) {
}
