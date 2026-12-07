package co.edu.unipacifico.logistica.inventario.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Los datos de un producto que inventario necesita de catalogo-service (GET /api/productos). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductoCatalogo(
        Long id,
        String codigo,
        String nombre,
        String unidadMedida,
        BigDecimal precioCompra,
        int stockMinimo,
        int stockMaximo,
        boolean activo) {
}
