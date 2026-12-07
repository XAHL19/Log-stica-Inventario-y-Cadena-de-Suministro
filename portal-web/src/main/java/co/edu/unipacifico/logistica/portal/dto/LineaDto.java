package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Una línea de una entrada, salida o transferencia. El costo y el subtotal solo vienen en las entradas. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LineaDto(
        Long productoId,
        String productoCodigo,
        String productoNombre,
        int cantidad,
        BigDecimal costoUnitario,
        BigDecimal subtotal) {
}
