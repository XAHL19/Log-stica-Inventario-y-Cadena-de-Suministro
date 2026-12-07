package co.edu.unipacifico.logistica.despachos.cliente;

import co.edu.unipacifico.logistica.despachos.excepcion.ServicioNoDisponibleException;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * Manejo común de fallos de las LECTURAS a otros servicios (catálogo, usuarios, inventario).
 *
 *   - no responde, se agota el tiempo o contesta con error 5xx   -> ServicioNoDisponibleException (HTTP 503)
 *   - responde 404 (el registro no existe)                       -> el resultado viene vacío
 *
 * Aquí NO se reintenta nada. Estas llamadas solo LEEN, así que reintentar sería seguro, pero se deja la decisión
 * al usuario: un mensaje claro ("el módulo no responde, intente en un momento") es mejor que esperar más.
 */
final class Llamadas {

    private Llamadas() {
    }

    /** Una lectura que debe tener respuesta; cualquier fallo es "servicio no disponible". */
    static <T> T leer(String servicio, String modulo, Supplier<T> llamada) {
        try {
            return llamada.get();
        }
        catch (RestClientException e) {
            throw noDisponible(servicio, modulo, e);
        }
    }

    /** Una lectura por id: el 404 significa "no existe" y no es un fallo del servicio. */
    static <T> Optional<T> leerOpcional(String servicio, String modulo, Supplier<T> llamada) {
        try {
            return Optional.ofNullable(llamada.get());
        }
        catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
        catch (RestClientException e) {
            throw noDisponible(servicio, modulo, e);
        }
    }

    private static ServicioNoDisponibleException noDisponible(String servicio, String modulo, RestClientException causa) {
        // Es una lectura: aunque se haya perdido la respuesta no se cambió nada, así que no hay duda que resolver.
        return new ServicioNoDisponibleException(servicio,
                "El módulo de " + modulo + " no responde en este momento. No se guardó nada: "
                        + "intente de nuevo en unos instantes.",
                causa, false);
    }
}
