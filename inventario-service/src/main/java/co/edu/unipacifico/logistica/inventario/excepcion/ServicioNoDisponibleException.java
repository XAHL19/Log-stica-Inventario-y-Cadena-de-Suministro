package co.edu.unipacifico.logistica.inventario.excepcion;

/**
 * Otro servicio del que depende esta operación no respondió (caído, lento o con error).
 * Se traduce en HTTP 503: la operación NO se realizó y es seguro volver a intentarla.
 */
public class ServicioNoDisponibleException extends RuntimeException {

    private final String servicio;

    public ServicioNoDisponibleException(String servicio, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.servicio = servicio;
    }

    public String getServicio() {
        return servicio;
    }
}
