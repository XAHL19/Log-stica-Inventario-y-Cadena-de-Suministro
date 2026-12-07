package co.edu.unipacifico.logistica.usuarios.excepcion;

/** Ya existe un registro con ese valor único (login o correo). Se responde con HTTP 409. */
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
