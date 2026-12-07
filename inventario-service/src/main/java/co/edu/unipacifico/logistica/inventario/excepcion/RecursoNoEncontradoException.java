package co.edu.unipacifico.logistica.inventario.excepcion;

/** El registro pedido no existe. Se responde con HTTP 404. */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
