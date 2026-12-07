package co.edu.unipacifico.logistica.inventario.excepcion;

/** Ya existe un registro con ese valor único (código de producto, documento, nombre). Se responde con HTTP 409. */
public class RegistroDuplicadoException extends RuntimeException {

    private final String campo;

    public RegistroDuplicadoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
