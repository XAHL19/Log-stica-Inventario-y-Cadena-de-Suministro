package co.edu.unipacifico.logistica.portal.formulario;

import co.edu.unipacifico.logistica.portal.dto.ClienteDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario de cliente. Sus campos son los mismos del JSON de POST/PUT /api/clientes. */
public class ClienteForm {

    @NotBlank(message = "El tipo de documento es obligatorio")
    @Size(max = 20, message = "El tipo de documento admite máximo 20 caracteres")
    private String tipoDocumento = "NIT";

    @NotBlank(message = "El número de documento es obligatorio")
    @Size(max = 30, message = "El número de documento admite máximo 30 caracteres")
    private String numeroDocumento;

    @NotBlank(message = "El nombre o la razón social es obligatorio")
    @Size(max = 120, message = "El nombre o la razón social admite máximo 120 caracteres")
    private String nombres;

    @Size(max = 30, message = "El teléfono admite máximo 30 caracteres")
    private String telefono;

    @Size(max = 120, message = "El correo admite máximo 120 caracteres")
    @Email(message = "El correo no es válido")
    private String correo;

    @Size(max = 200, message = "La dirección admite máximo 200 caracteres")
    private String direccion;

    @Size(max = 80, message = "La ciudad admite máximo 80 caracteres")
    private String ciudad;

    /** Carga el formulario con los datos de un cliente existente (pantalla de edición). */
    public static ClienteForm de(ClienteDto c) {
        ClienteForm f = new ClienteForm();
        f.tipoDocumento = c.tipoDocumento();
        f.numeroDocumento = c.numeroDocumento();
        f.nombres = c.nombres();
        f.telefono = c.telefono();
        f.correo = c.correo();
        f.direccion = c.direccion();
        f.ciudad = c.ciudad();
        return f;
    }

    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String tipoDocumento) { this.tipoDocumento = tipoDocumento; }

    public String getNumeroDocumento() { return numeroDocumento; }
    public void setNumeroDocumento(String numeroDocumento) { this.numeroDocumento = numeroDocumento; }

    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
}
