package co.edu.unipacifico.logistica.inventario.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Los datos de un cliente que inventario necesita de catalogo-service (GET /api/clientes/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClienteCatalogo(Long id, String nombres, boolean activo) {
}
