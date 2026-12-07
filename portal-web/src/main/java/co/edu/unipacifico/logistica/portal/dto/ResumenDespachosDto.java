package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Cuántos despachos hay en cada estado (GET /api/despachos/resumen). Para un transportador cuenta solo los suyos.
 *
 * @param porConfirmar despachos con una salida o devolución que el inventario no alcanzó a confirmar
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResumenDespachosDto(
        long total,
        long pendientes,
        long enRuta,
        long entregados,
        long devueltos,
        long cancelados,
        long porConfirmar) {
}
