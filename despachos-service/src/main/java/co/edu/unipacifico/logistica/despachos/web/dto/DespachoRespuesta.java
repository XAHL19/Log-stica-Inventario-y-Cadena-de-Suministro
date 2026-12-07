package co.edu.unipacifico.logistica.despachos.web.dto;

import co.edu.unipacifico.logistica.despachos.dominio.Despacho;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Un despacho completo, con sus líneas y su seguimiento.
 *
 * @param estado             PENDIENTE, EN_RUTA, ENTREGADO, DEVUELTO o CANCELADO
 * @param pendienteConfirmar null en condiciones normales. SALIDA o DEVOLUCION si se le pidió esa operación a inventario
 *                           y no llegó la confirmación: el despacho se completa repitiendo la misma orden.
 */
public record DespachoRespuesta(
        Long id,
        String numero,
        LocalDate fecha,
        Long clienteId,
        String clienteNombre,
        Long bodegaId,
        String bodegaNombre,
        String direccionEntrega,
        Long transportadorId,
        String transportadorLogin,
        String transportadorNombre,
        String vehiculo,
        String numeroGuia,
        String observacion,
        String estado,
        String estadoEtiqueta,
        String pendienteConfirmar,
        String motivoDevolucion,
        BigDecimal subtotal,
        BigDecimal iva,
        BigDecimal total,
        String usuario,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaSalida,
        LocalDateTime fechaEntrega,
        List<LineaRespuesta> lineas,
        List<SeguimientoRespuesta> seguimiento) {

    /** Debe llamarse dentro de la transacción: recorre las líneas y el seguimiento, que se cargan bajo demanda. */
    public static DespachoRespuesta completa(Despacho d) {
        return new DespachoRespuesta(d.getId(), d.getNumero(), d.getFecha(), d.getClienteId(), d.getClienteNombre(),
                d.getBodegaId(), d.getBodegaNombre(), d.getDireccionEntrega(), d.getTransportadorId(),
                d.getTransportadorLogin(), d.getTransportadorNombre(), d.getVehiculo(), d.getNumeroGuia(),
                d.getObservacion(), d.getEstado().name(), d.getEstado().etiqueta(),
                d.getOperacionPendiente() == null ? null : d.getOperacionPendiente().name(), d.getMotivoDevolucion(),
                d.getSubtotal(), d.getIva(), d.getTotal(), d.getUsuario(), d.getFechaCreacion(), d.getFechaSalida(),
                d.getFechaEntrega(),
                d.getDetalles().stream().map(LineaRespuesta::de).toList(),
                d.getSeguimiento().stream().map(SeguimientoRespuesta::de).toList());
    }
}
