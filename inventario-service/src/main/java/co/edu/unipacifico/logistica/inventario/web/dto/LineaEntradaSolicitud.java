package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Una fila de una entrada: producto, cantidad recibida y lo que costó cada unidad. */
public record LineaEntradaSolicitud(
        @NotNull(message = "Seleccione el producto en cada fila")
        Long productoId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser mayor que cero")
        @Max(value = 1_000_000, message = "La cantidad máxima por fila es 1.000.000")
        Integer cantidad,

        @NotNull(message = "El costo unitario es obligatorio")
        @DecimalMin(value = "0.00", message = "El costo unitario no puede ser negativo")
        @Digits(integer = 12, fraction = 2, message = "Costo: máximo 12 enteros y 2 decimales")
        BigDecimal costoUnitario) implements LineaDeProducto {
}
