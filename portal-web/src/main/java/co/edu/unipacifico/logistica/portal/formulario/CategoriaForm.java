package co.edu.unipacifico.logistica.portal.formulario;

import co.edu.unipacifico.logistica.portal.dto.CategoriaDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Formulario de categoría. Los nombres de los campos coinciden con el JSON que espera catalogo-service,
 * así que el mismo objeto se envía tal cual a la API. Las reglas se repiten aquí solo para responder
 * rápido; el servicio vuelve a validar todo.
 */
public class CategoriaForm {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 80, message = "El nombre admite máximo 80 caracteres")
    private String nombre;

    @Size(max = 255, message = "La descripción admite máximo 255 caracteres")
    private String descripcion;

    /** Carga el formulario con los datos de una categoría existente (pantalla de edición). */
    public static CategoriaForm de(CategoriaDto c) {
        CategoriaForm f = new CategoriaForm();
        f.nombre = c.nombre();
        f.descripcion = c.descripcion();
        return f;
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
