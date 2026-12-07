package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Una fila de una salida, transferencia u operación: qué producto y cuántas unidades. */
public record LineaSolicitud(
        @NotNull(message = "Seleccione el producto en cada fila")
        Long productoId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser mayor que cero")
        @Max(value = 1_000_000, message = "La cantidad máxima por fila es 1.000.000")
        Integer cantidad) implements LineaDeProducto {
}
