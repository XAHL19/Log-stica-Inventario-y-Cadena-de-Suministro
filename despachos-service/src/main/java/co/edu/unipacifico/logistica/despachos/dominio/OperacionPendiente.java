package co.edu.unipacifico.logistica.despachos.dominio;

/**
 * Una orden que despachos le dio a inventario y de la que todavía no tiene confirmación.
 *
 * Mover stock y cambiar el estado del despacho ocurren en DOS bases de datos distintas, y no existe una transacción
 * que las cubra a las dos. Para no perder el hilo, antes de llamar a inventario el despacho anota aquí qué operación
 * va a pedir. Si la respuesta se pierde, esa anotación dice que la operación quedó "en el aire" y que lo único
 * seguro es repetirla con la misma clave (inventario la reconoce y no mueve el stock otra vez).
 */
public enum OperacionPendiente {

    /** La mercancía sale de la bodega: el despacho pasará de PENDIENTE a EN_RUTA. */
    SALIDA("DESPACHO", "SALIDA", "La salida de mercancía"),

    /** La mercancía vuelve a la bodega: el despacho pasará de EN_RUTA a DEVUELTO. */
    DEVOLUCION("DEVOLUCION", "DEVOLUCION", "La devolución de mercancía");

    private final String concepto;
    private final String sufijoDeClave;
    private final String descripcion;

    OperacionPendiente(String concepto, String sufijoDeClave, String descripcion) {
        this.concepto = concepto;
        this.sufijoDeClave = sufijoDeClave;
        this.descripcion = descripcion;
    }

    /** Concepto que entiende inventario-service (DESPACHO o DEVOLUCION). */
    public String concepto() {
        return concepto;
    }

    /**
     * Clave de idempotencia de esta operación para un despacho, por ejemplo "DSP-00012-SALIDA". Es siempre la misma
     * para el mismo despacho y la misma operación: justo eso es lo que permite repetir sin duplicar.
     */
    public String clave(String numeroDespacho) {
        return numeroDespacho + "-" + sufijoDeClave;
    }

    /** Texto para los mensajes ("La salida de mercancía"). */
    public String descripcion() {
        return descripcion;
    }
}
