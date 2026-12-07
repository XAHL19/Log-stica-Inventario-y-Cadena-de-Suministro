package co.edu.unipacifico.logistica.portal.cliente;

/**
 * No hubo respuesta de un microservicio: está detenido, no se pudo conectar o tardó más que el tiempo de espera.
 * Es la "caída parcial": el resto del portal sigue funcionando y solo falla lo que necesita ese servicio.
 */
public class ServicioNoDisponibleException extends RuntimeException {

    private final String servicio;

    public ServicioNoDisponibleException(String servicio, Throwable causa) {
        // El mensaje lo lee la persona que usa la aplicación: habla de "módulos", no de servicios ni de puertos.
        super("No pudimos comunicarnos con el módulo de " + nombreLegible(servicio) + " en este momento. "
                + "Intente de nuevo en unos segundos; el resto del sistema sigue disponible.", causa);
        this.servicio = servicio;
    }

    /** Nombre corto del servicio que no respondió (usuarios, catalogo, inventario, despachos). */
    public String getServicio() {
        return servicio;
    }

    /**
     * true si la petición llegó a enviarse y solo faltó la respuesta (se agotó el tiempo de lectura): en una
     * escritura, el servicio pudo haberla ejecutado. false si ni siquiera se logró la conexión (servicio detenido,
     * conexión rechazada o tiempo de conexión agotado), caso en que se sabe que no se guardó nada.
     *
     * Por eso el portal no reintenta escrituras por su cuenta: ante una respuesta perdida le pide al usuario que
     * revise el listado antes de volver a intentarlo, para no duplicar un documento.
     */
    public boolean respuestaPerdida() {
        for (Throwable causa = getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof java.net.ConnectException || causa instanceof java.net.http.HttpConnectTimeoutException) {
                return false;
            }
            if (causa instanceof java.net.http.HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }

    /** Nombre del módulo tal como se le muestra a quien usa la aplicación (con tilde y en minúsculas). */
    public static String nombreLegible(String servicio) {
        return switch (servicio) {
            case "catalogo" -> "catálogo";
            case "usuarios" -> "usuarios y accesos";
            default -> servicio;
        };
    }
}
