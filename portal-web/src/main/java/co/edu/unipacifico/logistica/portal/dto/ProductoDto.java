package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Producto tal como lo entrega catalogo-service (GET /api/productos). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductoDto(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        Long categoriaId,
        String categoriaNombre,
        String unidadMedida,
        BigDecimal precioCompra,
        BigDecimal precioVenta,
        int stockMinimo,
        int stockMaximo,
        boolean activo,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion) {

    /**
     * Margen sobre el costo en porcentaje entero: compra 1.800 y venta 2.500 dan 39 (%).
     * Devuelve null si el costo es 0, porque el cociente no tendría sentido.
     */
    public BigDecimal margen() {
        if (precioCompra == null || precioVenta == null || precioCompra.signum() <= 0) {
            return null;
        }
        return precioVenta.subtract(precioCompra)
                .multiply(BigDecimal.valueOf(100))
                .divide(precioCompra, 0, RoundingMode.HALF_UP);
    }
}
