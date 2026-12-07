package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Una entrada de mercancía (GET /api/entradas). En los listados "lineas" viene null; en el detalle trae todas. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EntradaDto(
        Long id,
        String numero,
        LocalDate fecha,
        Long proveedorId,
        String proveedorNombre,
        Long bodegaId,
        String bodegaNombre,
        String documentoProveedor,
        String estado,
        String observacion,
        BigDecimal subtotal,
        BigDecimal iva,
        BigDecimal total,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaDto> lineas) {

    public boolean anulada() {
        return "ANULADA".equals(estado);
    }
}
