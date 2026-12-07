package co.edu.unipacifico.logistica.usuarios.excepcion;

/**
 * Una regla de negocio no se cumple (por ejemplo, quitarse a sí mismo el rol de administrador).
 * Se responde con HTTP 422. Si se indica el campo, el portal muestra el mensaje junto a ese campo.
 */
public class ReglaNegocioException extends RuntimeException {

    private final String campo;

    public ReglaNegocioException(String mensaje) {
        this(null, mensaje);
    }

    public ReglaNegocioException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
