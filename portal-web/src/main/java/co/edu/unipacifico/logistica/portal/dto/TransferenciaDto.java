package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Un traslado entre bodegas (GET /api/transferencias). En los listados "lineas" viene null. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TransferenciaDto(
        Long id,
        String numero,
        LocalDate fecha,
        Long bodegaOrigenId,
        String bodegaOrigenNombre,
        Long bodegaDestinoId,
        String bodegaDestinoNombre,
        String responsable,
        String observacion,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaDto> lineas) {
}
