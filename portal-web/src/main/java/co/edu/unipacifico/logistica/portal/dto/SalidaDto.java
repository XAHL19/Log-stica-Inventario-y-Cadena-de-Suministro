package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Una salida de mercancía (GET /api/salidas). En los listados "lineas" viene null; en el detalle trae todas. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SalidaDto(
        Long id,
        String numero,
        LocalDate fecha,
        String tipo,
        Long bodegaId,
        String bodegaNombre,
        Long clienteId,
        String clienteNombre,
        String motivo,
        String estado,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaDto> lineas) {

    public boolean anulada() {
        return "ANULADA".equals(estado);
    }

    public String tipoLegible() {
        return Rotulos.concepto(tipo);
    }
}
