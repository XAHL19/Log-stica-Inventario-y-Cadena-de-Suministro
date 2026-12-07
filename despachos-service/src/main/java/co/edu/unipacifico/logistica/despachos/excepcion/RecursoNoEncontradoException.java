package co.edu.unipacifico.logistica.despachos.excepcion;

/** El registro pedido no existe (o no es visible para quien lo pide). Se responde con HTTP 404. */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
