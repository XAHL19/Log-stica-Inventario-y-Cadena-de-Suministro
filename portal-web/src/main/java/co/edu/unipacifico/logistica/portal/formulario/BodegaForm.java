package co.edu.unipacifico.logistica.portal.formulario;

import co.edu.unipacifico.logistica.portal.dto.BodegaDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario de bodega. Sus campos son los mismos del JSON de POST/PUT /api/bodegas. */
public class BodegaForm {

    @NotBlank(message = "El código es obligatorio")
    @Size(max = 20, message = "El código admite máximo 20 caracteres")
    private String codigo;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre admite máximo 100 caracteres")
    private String nombre;

    @NotBlank(message = "La ciudad es obligatoria")
    @Size(max = 80, message = "La ciudad admite máximo 80 caracteres")
    private String ciudad;

    @Size(max = 200, message = "La dirección admite máximo 200 caracteres")
    private String direccion;

    @Size(max = 100, message = "El responsable admite máximo 100 caracteres")
    private String responsable;

    @Size(max = 30, message = "El teléfono admite máximo 30 caracteres")
    private String telefono;

    /** Carga el formulario con los datos de una bodega existente (pantalla de edición). */
    public static BodegaForm de(BodegaDto b) {
        BodegaForm f = new BodegaForm();
        f.codigo = b.codigo();
        f.nombre = b.nombre();
        f.ciudad = b.ciudad();
        f.direccion = b.direccion();
        f.responsable = b.responsable();
        f.telefono = b.telefono();
        return f;
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getResponsable() { return responsable; }
    public void setResponsable(String responsable) { this.responsable = responsable; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
}
