package co.edu.unipacifico.logistica.portal.cliente;

import co.edu.unipacifico.logistica.portal.dto.DespachoDto;
import co.edu.unipacifico.logistica.portal.dto.DespachoResumenDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenDespachosDto;
import co.edu.unipacifico.logistica.portal.formulario.DespachoForm;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a despachos-service (puerto 8094). El contrato completo está en DespachoController de ese servicio.
 *
 * Cada cambio de estado es una orden (POST) sobre el despacho. Todas son idempotentes: si una respuesta se pierde, el
 * usuario puede repetir la orden sin riesgo de duplicar nada (el servicio devuelve el estado actual o termina lo
 * que había quedado a medias). Por eso aquí tampoco se reintenta sola ninguna: decide la persona, mirando el estado.
 *
 * Las órdenes que mueven mercancía (dar salida, registrar devolución) hacen que despachos-service llame a
 * inventario-service; si este no confirma, el servicio lo explica en su respuesta (503) y deja el despacho marcado
 * como "por confirmar".
 */
@Component
public class DespachosCliente extends ClienteBase {

    public DespachosCliente(@Qualifier("restDespachos") RestClient rest) {
        super(rest, "despachos");
    }

    // ------------------------------------------------------------------ consultas

    /** Los últimos despachos, sin productos. El estado es opcional (PENDIENTE, EN_RUTA, ENTREGADO, DEVUELTO, CANCELADO). */
    public List<DespachoResumenDto> listar(String estado) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("estado", estado);
        return obtener("/api/despachos", consulta, new ParameterizedTypeReference<List<DespachoResumenDto>>() { });
    }

    /** Cuántos despachos hay en cada estado. */
    public ResumenDespachosDto resumen() {
        return obtener("/api/despachos/resumen", ResumenDespachosDto.class);
    }

    /** Un despacho con sus productos y su historial. 404 si no existe o, para un transportador, si no es suyo. */
    public DespachoDto despacho(long id) {
        return obtener("/api/despachos/{id}", DespachoDto.class, id);
    }

    // ------------------------------------------------------------------ órdenes

    public DespachoDto crear(DespachoForm formulario) {
        return enviar(HttpMethod.POST, "/api/despachos", formulario, DespachoDto.class);
    }

    /** Cambia el transportador y el vehículo. Solo mientras el despacho siga pendiente. */
    public DespachoDto asignar(long id, long transportadorId, String vehiculo) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("transportadorId", transportadorId);
        cuerpo.put("vehiculo", vehiculo == null || vehiculo.isBlank() ? null : vehiculo.trim());
        return enviar(HttpMethod.POST, "/api/despachos/{id}/asignacion", cuerpo, DespachoDto.class, id);
    }

    /** La mercancía sale de la bodega (descuenta el inventario) y el despacho pasa a "En ruta". */
    public DespachoDto darSalida(long id) {
        return enviar(HttpMethod.POST, "/api/despachos/{id}/salida", null, DespachoDto.class, id);
    }

    /** El cliente recibió la mercancía. La observación es opcional. */
    public DespachoDto entregar(long id, String observacion) {
        return enviar(HttpMethod.POST, "/api/despachos/{id}/entrega", nota(observacion), DespachoDto.class, id);
    }

    /** El cliente no recibió la mercancía: vuelve a la bodega (el inventario aumenta). El motivo es obligatorio. */
    public DespachoDto devolver(long id, String motivo) {
        return enviar(HttpMethod.POST, "/api/despachos/{id}/devolucion", nota(motivo), DespachoDto.class, id);
    }

    /** Cancela un despacho que todavía no salió de la bodega. El motivo es opcional. */
    public DespachoDto cancelar(long id, String motivo) {
        return enviar(HttpMethod.POST, "/api/despachos/{id}/cancelacion", nota(motivo), DespachoDto.class, id);
    }

    /** Cuerpo {"nota": "..."} de las órdenes que admiten una explicación; sin texto no se envía cuerpo. */
    private static Map<String, String> nota(String texto) {
        return texto == null || texto.isBlank() ? null : Map.of("nota", texto.trim());
    }
}
