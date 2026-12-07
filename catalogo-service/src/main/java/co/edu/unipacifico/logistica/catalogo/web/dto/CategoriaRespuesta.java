package co.edu.unipacifico.logistica.catalogo.web.dto;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;

/**
 * Categoría tal como la entrega la API.
 *
 * @param productos cuántos productos tiene (el portal lo muestra y decide si ofrece "eliminar")
 */
public record CategoriaRespuesta(Long id, String nombre, String descripcion, boolean activo, long productos) {

    public static CategoriaRespuesta de(Categoria c, long productos) {
        return new CategoriaRespuesta(c.getId(), c.getNombre(), c.getDescripcion(), c.isActivo(), productos);
    }
}
