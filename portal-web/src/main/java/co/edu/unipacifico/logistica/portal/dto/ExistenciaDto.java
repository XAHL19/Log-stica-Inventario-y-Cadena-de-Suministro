package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cuánto hay de un producto en una bodega (GET /api/existencias). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExistenciaDto(
        Long id,
        Long productoId,
        String productoCodigo,
        String productoNombre,
        String unidadMedida,
        Long bodegaId,
        String bodegaCodigo,
        String bodegaNombre,
        int cantidad,
        BigDecimal costoUnitario,
        BigDecimal valorTotal,
        LocalDateTime fechaActualizacion) {
}
