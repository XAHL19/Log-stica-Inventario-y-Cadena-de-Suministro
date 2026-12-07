package co.edu.unipacifico.logistica.catalogo.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Datos que envía el cliente al crear o editar un producto.
 * Estas anotaciones son la primera barrera (formato); las reglas que dependen de otros datos
 * (código repetido, stock máximo menor que el mínimo, categoría inexistente) las valida ProductoService.
 */
public record ProductoSolicitud(
        @NotBlank(message = "El código (SKU) es obligatorio")
        @Size(max = 30, message = "El código (SKU) admite máximo 30 caracteres")
        String codigo,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre admite máximo 120 caracteres")
        String nombre,

        @Size(max = 255, message = "La descripción admite máximo 255 caracteres")
        String descripcion,

        @NotNull(message = "Seleccione la categoría")
        Long categoriaId,

        @NotBlank(message = "La unidad de medida es obligatoria")
        @Size(max = 20, message = "La unidad de medida admite máximo 20 caracteres")
        String unidadMedida,

        @NotNull(message = "El precio de compra es obligatorio")
        @DecimalMin(value = "0.00", message = "El precio de compra no puede ser negativo")
        @Digits(integer = 12, fraction = 2, message = "El precio de compra admite hasta 12 enteros y 2 decimales")
        BigDecimal precioCompra,

        @NotNull(message = "El precio de venta es obligatorio")
        @DecimalMin(value = "0.00", message = "El precio de venta no puede ser negativo")
        @Digits(integer = 12, fraction = 2, message = "El precio de venta admite hasta 12 enteros y 2 decimales")
        BigDecimal precioVenta,

        @NotNull(message = "El stock mínimo es obligatorio")
        @Min(value = 0, message = "El stock mínimo no puede ser negativo")
        Integer stockMinimo,

        @NotNull(message = "El stock máximo es obligatorio")
        @Min(value = 0, message = "El stock máximo no puede ser negativo")
        Integer stockMaximo) {
}
