package co.edu.unipacifico.logistica.despachos.excepcion;

/** El usuario está autenticado pero su rol no le permite esta operación (HTTP 403, código SIN_PERMISO). */
public class SinPermisoException extends RuntimeException {

    public SinPermisoException(String mensaje) {
        super(mensaje);
    }
}
