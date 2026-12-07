package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Categoría tal como la entrega catalogo-service (GET /api/categorias).
 *
 * @param productos cuántos productos tiene la categoría; el portal solo ofrece "Eliminar" cuando es 0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CategoriaDto(Long id, String nombre, String descripcion, boolean activo, long productos) {
}
