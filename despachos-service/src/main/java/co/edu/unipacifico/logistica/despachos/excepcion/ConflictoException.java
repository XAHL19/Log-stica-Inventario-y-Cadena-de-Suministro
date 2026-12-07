package co.edu.unipacifico.logistica.despachos.excepcion;

/**
 * La operación choca con el estado actual de los datos: otra persona cambió el mismo despacho mientras se procesaba,
 * o inventario estaba ocupado con las mismas existencias. Se responde con HTTP 409 y NO se cambió nada: se puede
 * volver a intentar.
 */
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
