package co.edu.unipacifico.logistica.inventario.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Los datos de un proveedor que inventario necesita de catalogo-service (GET /api/proveedores/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProveedorCatalogo(Long id, String razonSocial, boolean activo) {
}
