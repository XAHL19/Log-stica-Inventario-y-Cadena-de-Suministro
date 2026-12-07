package co.edu.unipacifico.logistica.despachos.web.dto;

import co.edu.unipacifico.logistica.despachos.dominio.Despacho;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Una fila del listado de despachos (sin líneas ni seguimiento, para que el listado sea liviano). */
public record DespachoResumen(
        Long id,
        String numero,
        LocalDate fecha,
        String clienteNombre,
        String bodegaNombre,
        String transportadorNombre,
        String estado,
        String estadoEtiqueta,
        String pendienteConfirmar,
        BigDecimal total,
        LocalDateTime fechaCreacion) {

    public static DespachoResumen de(Despacho d) {
        return new DespachoResumen(d.getId(), d.getNumero(), d.getFecha(), d.getClienteNombre(), d.getBodegaNombre(),
                d.getTransportadorNombre(), d.getEstado().name(), d.getEstado().etiqueta(),
                d.getOperacionPendiente() == null ? null : d.getOperacionPendiente().name(), d.getTotal(),
                d.getFechaCreacion());
    }
}
