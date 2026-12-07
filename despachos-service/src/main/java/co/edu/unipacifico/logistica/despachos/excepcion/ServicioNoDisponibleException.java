package co.edu.unipacifico.logistica.despachos.excepcion;

/**
 * Otro servicio del que depende esta operación no respondió (caído, lento o con error). Se traduce en HTTP 503.
 *
 * Lo importante es saber SI LA ORDEN LLEGÓ a ejecutarse, porque de eso depende qué se hace a continuación:
 *
 *   respuestaPerdida() == false   la petición nunca llegó (conexión rechazada, tiempo de conexión agotado) o el otro
 *                                 servicio contestó que NO hizo nada. Es seguro dar la operación por no realizada.
 *   respuestaPerdida() == true    la petición pudo llegar y ejecutarse, y solo se perdió la respuesta (tiempo de
 *                                 lectura agotado, conexión cortada, error 5xx). No se sabe si el otro servicio
 *                                 actuó: se repite con la MISMA clave de idempotencia, nunca con una nueva.
 */
public class ServicioNoDisponibleException extends RuntimeException {

    private final String servicio;
    private final boolean respuestaPerdida;

    /** El motivo se deduce de la causa: solo un tiempo de lectura agotado o una conexión cortada dejan la duda. */
    public ServicioNoDisponibleException(String servicio, String mensaje, Throwable causa) {
        this(servicio, mensaje, causa, perdidaPorCausa(causa));
    }

    /** Cuando se conoce con certeza (por ejemplo, el otro servicio contestó 503 diciendo que no hizo nada). */
    public ServicioNoDisponibleException(String servicio, String mensaje, Throwable causa, boolean respuestaPerdida) {
        super(mensaje, causa);
        this.servicio = servicio;
        this.respuestaPerdida = respuestaPerdida;
    }

    public String getServicio() {
        return servicio;
    }

    public boolean respuestaPerdida() {
        return respuestaPerdida;
    }

    /** Dice si un fallo de red dejó la duda de si el otro servicio ejecutó la orden (true) o seguro no la recibió (false). */
    public static boolean perdidaPorCausa(Throwable causa) {
        // Primero se busca el caso seguro: si en algún punto de la cadena de causas la conexión no se pudo abrir,
        // la petición nunca salió.
        for (Throwable c = causa; c != null; c = c.getCause()) {
            if (c instanceof java.net.ConnectException || c instanceof java.net.http.HttpConnectTimeoutException) {
                return false;
            }
        }
        // Cualquier otro fallo de red (tiempo de lectura agotado, conexión cortada) ocurrió con la petición ya
        // enviada: queda la duda de si el otro servicio la ejecutó.
        for (Throwable c = causa; c != null; c = c.getCause()) {
            if (c instanceof java.io.IOException) {
                return true;
            }
        }
        return false;
    }
}
