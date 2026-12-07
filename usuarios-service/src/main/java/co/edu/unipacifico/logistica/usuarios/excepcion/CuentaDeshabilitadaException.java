package co.edu.unipacifico.logistica.usuarios.excepcion;

/** La cuenta fue desactivada por un administrador. Se responde con HTTP 403. */
public class CuentaDeshabilitadaException extends RuntimeException {

    public CuentaDeshabilitadaException() {
        super("Su cuenta está desactivada. Comuníquese con el administrador.");
    }
}
