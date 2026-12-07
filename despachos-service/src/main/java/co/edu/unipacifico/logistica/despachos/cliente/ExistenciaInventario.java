package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Cuántas unidades hay de un producto en una bodega (GET /api/existencias?bodegaId=...). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExistenciaInventario(Long productoId, int cantidad) {
}
