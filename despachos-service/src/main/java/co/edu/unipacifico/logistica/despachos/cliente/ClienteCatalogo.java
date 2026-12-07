package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Los datos de un cliente que despachos necesita de catalogo-service (GET /api/clientes/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClienteCatalogo(Long id, String nombres, boolean activo) {
}
