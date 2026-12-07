package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Formulario de registro. Se valida aquí (para responder rápido) y se vuelve a validar en usuarios-service,
 * que es quien manda: el portal nunca es la única barrera.
 */
public class RegistroForm {

    @NotBlank(message = "El login es obligatorio")
    @Size(min = 3, max = 50, message = "El login debe tener entre 3 y 50 caracteres")
    @Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "El login solo admite letras, números, punto, guion y guion bajo")
    private String login;

    @Size(max = 60, message = "El nombre admite máximo 60 caracteres")
    private String nombre;

    @Size(max = 50, message = "El apellido admite máximo 50 caracteres")
    private String apellido;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato válido")
    @Size(max = 100, message = "El correo admite máximo 100 caracteres")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "La contraseña debe incluir al menos una letra y un número")
    private String password;

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
