package co.edu.unipacifico.logistica.despachos.cliente;

import co.edu.unipacifico.logistica.despachos.excepcion.ConflictoException;
import co.edu.unipacifico.logistica.despachos.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.despachos.excepcion.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.despachos.excepcion.SinPermisoException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a inventario-service (puerto 8093): es el dueño del stock, y despachos nunca lo toca directamente.
 *
 * Hay dos clases de llamada, con reglas distintas:
 *
 *  - LECTURAS (bodega, existencias): si fallan no se cambió nada; se avisa y el usuario reintenta.
 *
 *  - ESCRITURA (registrarOperacion): mueve stock. Aquí lo crítico es saber, ante un fallo, si inventario
 *    llegó a hacerlo o no, porque eso decide qué se anota en el despacho (ver DespachoService):
 *
 *      respuesta 422 / 400 / 403 / 409-conflicto / 503   inventario contestó que NO hizo nada
 *      conexión rechazada o tiempo de conexión agotado   la orden nunca llegó
 *      tiempo de lectura agotado, conexión cortada, 5xx  NO se sabe si lo hizo -> respuestaPerdida() == true
 *
 *    Para ese último caso la orden es idempotente: se repite con la MISMA clave y inventario no la ejecuta dos veces.
 */
@Component
public class InventarioCliente {

    private static final String SERVICIO = "inventario";
    private static final String MODULO = "inventario";

    private final RestClient rest;

    public InventarioCliente(@Qualifier("restInventario") RestClient rest) {
        this.rest = rest;
    }

    /** La bodega con ese id (activa o no); vacío si no existe. */
    public Optional<BodegaInventario> bodega(Long id) {
        return Llamadas.leerOpcional(SERVICIO, MODULO, () -> rest.get().uri("/api/bodegas/{id}", id)
                .retrieve().body(BodegaInventario.class));
    }

    /** Unidades disponibles de cada producto en una bodega: producto -> cantidad. */
    public Map<Long, Integer> existenciasDeBodega(Long bodegaId) {
        List<ExistenciaInventario> lista = Llamadas.leer(SERVICIO, MODULO, () -> rest.get()
                .uri("/api/existencias?bodegaId={id}", bodegaId)
                .retrieve()
                .body(new ParameterizedTypeReference<List<ExistenciaInventario>>() { }));
        Map<Long, Integer> porProducto = new HashMap<>();
        if (lista != null) {
            lista.forEach(e -> porProducto.merge(e.productoId(), e.cantidad(), Integer::sum));
        }
        return porProducto;
    }

    /**
     * Pide mover stock (POST /api/operaciones). Con la misma clave se puede llamar cuantas veces haga falta:
     * la primera mueve el stock y las siguientes devuelven el resultado de la primera.
     *
     * @throws ReglaNegocioException          no hay existencias suficientes u otra regla; no se movió nada
     * @throws SinPermisoException            el rol del usuario no permite esa operación; no se movió nada
     * @throws ConflictoException             otra operación tenía bloqueadas las mismas existencias; no se movió nada
     * @throws ServicioNoDisponibleException  no hubo respuesta; mire respuestaPerdida() para saber si quedó la duda
     */
    public ResultadoOperacion registrarOperacion(SolicitudOperacion solicitud) {
        try {
            return rest.post().uri("/api/operaciones")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(solicitud)
                    .exchange((peticion, respuesta) -> {
                        if (respuesta.getStatusCode().isError()) {
                            ErrorRemoto error = null;
                            try {
                                error = respuesta.bodyTo(ErrorRemoto.class);
                            }
                            catch (RuntimeException sinCuerpoUtil) {
                                // cuerpo vacío o que no es JSON: se usa un mensaje genérico
                            }
                            throw traducir(respuesta.getStatusCode().value(), error);
                        }
                        return respuesta.bodyTo(ResultadoOperacion.class);
                    });
        }
        catch (ResourceAccessException e) {
            boolean perdida = ServicioNoDisponibleException.perdidaPorCausa(e);
            throw new ServicioNoDisponibleException(SERVICIO, perdida
                    ? "El módulo de inventario no confirmó la operación a tiempo."
                    : "El módulo de inventario no responde en este momento. No se movió ninguna mercancía: "
                      + "intente de nuevo en unos instantes.", e, perdida);
        }
    }

    /** Convierte la respuesta de error de inventario en la excepción que corresponde (ver la lista del método anterior). */
    private static RuntimeException traducir(int estado, ErrorRemoto error) {
        String detalle = error != null && error.detail() != null ? error.detail() : null;
        String codigo = error != null ? error.codigo() : null;
        return switch (estado) {
            case 400, 404, 422 -> new ReglaNegocioException(detalle != null ? detalle
                    : "Inventario rechazó la operación.");
            case 403 -> new SinPermisoException(detalle != null ? detalle
                    : "Su rol no permite mover mercancía.");
            case 409 -> "CONFLICTO".equals(codigo)
                    ? new ConflictoException(detalle != null ? detalle
                            : "Otra operación estaba modificando las mismas existencias. Intente de nuevo.")
                    // 409 con otro código: la clave ya se usó para otra operación; no se sabe qué se hizo.
                    : new ServicioNoDisponibleException(SERVICIO, detalle != null ? detalle
                            : "Inventario ya tiene registrada esa clave para otra operación.", null, true);
            case 401, 503 -> new ServicioNoDisponibleException(SERVICIO, detalle != null ? detalle
                    : "El módulo de inventario no pudo completar la operación. No se movió ninguna mercancía.",
                    null, false);
            // Cualquier otro error del servidor (500, 502, 504...): puede haber ocurrido antes o después de mover el stock.
            default -> new ServicioNoDisponibleException(SERVICIO,
                    "El módulo de inventario respondió con un error (" + estado + ") y no confirmó la operación.",
                    null, true);
        };
    }
}
