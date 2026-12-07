package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Un despacho en la lista (GET /api/despachos): lo necesario para reconocerlo, sin sus productos ni su historial.
 * Si el usuario es transportador, el servicio solo le entrega los despachos que tiene asignados.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DespachoResumenDto(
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

    /** Hay una orden a inventario sin confirmar: el despacho necesita que alguien repita la acción. */
    public boolean porConfirmar() {
        return pendienteConfirmar != null;
    }

    /** Ya no admite cambios (entregado, devuelto o cancelado). */
    public boolean cerrado() {
        return "ENTREGADO".equals(estado) || "DEVUELTO".equals(estado) || "CANCELADO".equals(estado);
    }
}
