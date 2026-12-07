package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Los datos de un producto que despachos necesita de catalogo-service (GET /api/productos). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductoCatalogo(
        Long id,
        String codigo,
        String nombre,
        String unidadMedida,
        BigDecimal precioVenta,
        boolean activo) {
}
