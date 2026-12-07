package co.edu.unipacifico.logistica.usuarios.excepcion;

/**
 * Usuario o contraseña incorrectos. Se responde con HTTP 401.
 * El mensaje es el mismo exista o no el usuario, para no revelar qué logins están registrados.
 */
public class CredencialesInvalidasException extends RuntimeException {

    /** Intentos que le quedan antes del bloqueo; null si el usuario no existe (no se cuenta nada). */
    private final Integer intentosRestantes;

    public CredencialesInvalidasException(Integer intentosRestantes) {
        super("Usuario o contraseña incorrectos.");
        this.intentosRestantes = intentosRestantes;
    }

    public Integer getIntentosRestantes() {
        return intentosRestantes;
    }
}
