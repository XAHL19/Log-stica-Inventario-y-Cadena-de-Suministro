package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Los datos de una bodega que despachos necesita de inventario-service (GET /api/bodegas/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BodegaInventario(Long id, String codigo, String nombre, boolean activo) {
}
