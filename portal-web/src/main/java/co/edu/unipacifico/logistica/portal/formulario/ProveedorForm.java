package co.edu.unipacifico.logistica.portal.formulario;

import co.edu.unipacifico.logistica.portal.dto.ProveedorDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario de proveedor. Sus campos son los mismos del JSON de POST/PUT /api/proveedores. */
public class ProveedorForm {

    @NotBlank(message = "El tipo de documento es obligatorio")
    @Size(max = 20, message = "El tipo de documento admite máximo 20 caracteres")
    private String tipoDocumento = "NIT";

    @NotBlank(message = "El número de documento es obligatorio")
    @Size(max = 30, message = "El número de documento admite máximo 30 caracteres")
    private String numeroDocumento;

    @NotBlank(message = "La razón social es obligatoria")
    @Size(max = 120, message = "La razón social admite máximo 120 caracteres")
    private String razonSocial;

    @Size(max = 100, message = "La persona de contacto admite máximo 100 caracteres")
    private String contacto;

    @Size(max = 30, message = "El teléfono admite máximo 30 caracteres")
    private String telefono;

    @Size(max = 120, message = "El correo admite máximo 120 caracteres")
    @Email(message = "El correo no es válido")
    private String correo;

    @Size(max = 200, message = "La dirección admite máximo 200 caracteres")
    private String direccion;

    @Size(max = 80, message = "La ciudad admite máximo 80 caracteres")
    private String ciudad;

    /** Carga el formulario con los datos de un proveedor existente (pantalla de edición). */
    public static ProveedorForm de(ProveedorDto p) {
        ProveedorForm f = new ProveedorForm();
        f.tipoDocumento = p.tipoDocumento();
        f.numeroDocumento = p.numeroDocumento();
        f.razonSocial = p.razonSocial();
        f.contacto = p.contacto();
        f.telefono = p.telefono();
        f.correo = p.correo();
        f.direccion = p.direccion();
        f.ciudad = p.ciudad();
        return f;
    }

    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String tipoDocumento) { this.tipoDocumento = tipoDocumento; }

    public String getNumeroDocumento() { return numeroDocumento; }
    public void setNumeroDocumento(String numeroDocumento) { this.numeroDocumento = numeroDocumento; }

    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }

    public String getContacto() { return contacto; }
    public void setContacto(String contacto) { this.contacto = contacto; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
}
