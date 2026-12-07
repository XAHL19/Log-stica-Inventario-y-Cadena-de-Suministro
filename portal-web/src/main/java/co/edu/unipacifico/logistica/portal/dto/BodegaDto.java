package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Bodega tal como la entrega inventario-service (GET /api/bodegas). "unidades" es lo que guarda en este momento. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BodegaDto(
        Long id,
        String codigo,
        String nombre,
        String ciudad,
        String direccion,
        String responsable,
        String telefono,
        boolean activo,
        long unidades,
        LocalDateTime fechaActualizacion) {
}
