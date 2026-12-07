package co.edu.unipacifico.logistica.despachos.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Una fila del despacho: producto, cantidad y precio por unidad. El precio es opcional: si no se envía se usa el
 * precio de venta que tiene el producto en el catálogo.
 */
public record LineaDespachoSolicitud(
        @NotNull(message = "Seleccione el producto en cada fila")
        Long productoId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser mayor que cero")
        @Max(value = 1_000_000, message = "La cantidad máxima por fila es 1.000.000")
        Integer cantidad,

        @DecimalMin(value = "0.00", message = "El precio unitario no puede ser negativo")
        @Digits(integer = 12, fraction = 2, message = "Precio: máximo 12 enteros y 2 decimales")
        BigDecimal precioUnitario) {
}
