package co.edu.unipacifico.logistica.portal.cliente;

/** El servicio rechazó el token (venció o no es válido): hay que iniciar sesión de nuevo. */
public class SesionExpiradaException extends RuntimeException {

    public SesionExpiradaException() {
        super("Su sesión venció. Inicie sesión de nuevo.");
    }
}
