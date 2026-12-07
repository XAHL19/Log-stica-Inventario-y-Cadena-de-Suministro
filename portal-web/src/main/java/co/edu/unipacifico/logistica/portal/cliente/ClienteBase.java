package co.edu.unipacifico.logistica.portal.cliente;

import java.io.IOException;
import java.util.Map;
import java.util.function.Function;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;

/**
 * Base de los clientes de cada microservicio. Concentra en un solo lugar el manejo de errores de red,
 * para que los clientes concretos (UsuariosCliente, CatalogoCliente...) solo describan las rutas.
 *
 * Qué ocurre ante cada falla:
 *   - No hay conexión o se agota el tiempo     -> ServicioNoDisponibleException   (caída parcial)
 *   - El servicio responde 401 sin detalle     -> SesionExpiradaException         (token vencido)
 *   - El servicio responde otro error 4xx/5xx  -> ApiException con el mensaje ya redactado
 *
 * Importante: aquí NO se reintenta ninguna petición. Reintentar una escritura sin comprobar si ya se
 * ejecutó podría duplicarla; las operaciones que cambian datos en dos servicios lo resuelven con
 * identificadores de operación (ver despachos-service).
 */
public abstract class ClienteBase {

    private final RestClient rest;
    private final String servicio;

    protected ClienteBase(RestClient rest, String servicio) {
        this.rest = rest;
        this.servicio = servicio;
    }

    // ------------------------------------------------------------------ lecturas

    protected <T> T obtener(String ruta, Class<T> tipo, Object... variables) {
        return ejecutar(rest.get().uri(ruta, variables), respuesta -> respuesta.bodyTo(tipo));
    }

    protected <T> T obtener(String ruta, ParameterizedTypeReference<T> tipo, Object... variables) {
        return ejecutar(rest.get().uri(ruta, variables), respuesta -> respuesta.bodyTo(tipo));
    }

    /** Lectura con parámetros de consulta (?a=1&b=2). Los parámetros vacíos o nulos se omiten. */
    protected <T> T obtener(String ruta, Map<String, ?> consulta, ParameterizedTypeReference<T> tipo,
                            Object... variables) {
        return ejecutar(rest.get().uri(uri -> {
            uri.path(ruta);
            consulta.forEach((nombre, valor) -> {
                if (valor != null && !valor.toString().isBlank()) {
                    uri.queryParam(nombre, valor);
                }
            });
            return uri.build(variables);
        }), respuesta -> respuesta.bodyTo(tipo));
    }

    /** Descarga el cuerpo tal cual (por ejemplo, un archivo CSV). */
    protected byte[] obtenerBytes(String ruta, Map<String, ?> consulta) {
        return ejecutar(rest.get().uri(uri -> {
            uri.path(ruta);
            consulta.forEach((nombre, valor) -> {
                if (valor != null && !valor.toString().isBlank()) {
                    uri.queryParam(nombre, valor);
                }
            });
            return uri.build();
        }), respuesta -> respuesta.bodyTo(byte[].class));
    }

    // ------------------------------------------------------------------ escrituras

    /** POST / PUT / DELETE con cuerpo JSON opcional. Use Void.class si no hay cuerpo de respuesta. */
    protected <T> T enviar(HttpMethod metodo, String ruta, Object cuerpo, Class<T> tipo, Object... variables) {
        RestClient.RequestBodySpec peticion = rest.method(metodo).uri(ruta, variables);
        if (cuerpo != null) {
            peticion.contentType(MediaType.APPLICATION_JSON).body(cuerpo);
        }
        return ejecutar(peticion, respuesta -> Void.class.equals(tipo) ? null : respuesta.bodyTo(tipo));
    }

    // ------------------------------------------------------------------ manejo común de errores

    private <T> T ejecutar(RestClient.RequestHeadersSpec<?> peticion,
                           Function<ConvertibleClientHttpResponse, T> lector) {
        try {
            return peticion.exchange((solicitud, respuesta) -> {
                if (respuesta.getStatusCode().isError()) {
                    throw traducir(respuesta);
                }
                return lector.apply(respuesta);
            });
        }
        catch (ResourceAccessException e) {
            // Conexión rechazada, servicio detenido o tiempo de espera agotado.
            throw new ServicioNoDisponibleException(servicio, e);
        }
    }

    /** Convierte una respuesta de error en la excepción que corresponde. */
    private RuntimeException traducir(ConvertibleClientHttpResponse respuesta) throws IOException {
        int estado = respuesta.getStatusCode().value();
        ErrorApi error = null;
        try {
            error = respuesta.bodyTo(ErrorApi.class);
        }
        catch (RuntimeException sinCuerpoUtil) {
            // El cuerpo estaba vacío o no era JSON: se responde con un mensaje genérico.
        }
        String codigo = error != null && error.codigo() != null ? error.codigo() : null;

        if (estado == 401 && (codigo == null || "NO_AUTENTICADO".equals(codigo))) {
            return new SesionExpiradaException();
        }
        String mensaje = error != null && error.detail() != null ? error.detail()
                : "El módulo de " + ServicioNoDisponibleException.nombreLegible(servicio)
                  + " no pudo completar la operación (error " + estado + ").";
        return new ApiException(estado, codigo != null ? codigo : "ERROR_HTTP", mensaje, error);
    }
}
