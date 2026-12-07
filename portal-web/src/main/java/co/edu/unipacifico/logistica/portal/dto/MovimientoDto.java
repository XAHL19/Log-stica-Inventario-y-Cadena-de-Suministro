package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Una fila del kardex (GET /api/movimientos). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MovimientoDto(
        Long id,
        LocalDateTime fecha,
        String tipo,
        String concepto,
        Long productoId,
        String productoCodigo,
        String productoNombre,
        Long bodegaId,
        String bodegaNombre,
        int cantidad,
        int saldo,
        String referencia,
        String usuario) {

    public boolean esEntrada() {
        return "ENTRADA".equals(tipo);
    }

    public String conceptoLegible() {
        return Rotulos.concepto(concepto);
    }
}
