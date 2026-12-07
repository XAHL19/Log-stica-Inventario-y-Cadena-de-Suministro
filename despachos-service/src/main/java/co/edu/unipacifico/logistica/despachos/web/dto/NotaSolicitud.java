package co.edu.unipacifico.logistica.despachos.web.dto;

import jakarta.validation.constraints.Size;

/**
 * Cuerpo opcional de las órdenes que admiten una explicación escrita por la persona:
 *
 *   POST /api/despachos/{id}/entrega      nota = observación de la entrega (opcional)
 *   POST /api/despachos/{id}/devolucion   nota = motivo de la devolución (obligatorio)
 *   POST /api/despachos/{id}/cancelacion  nota = motivo de la cancelación (opcional)
 */
public record NotaSolicitud(
        @Size(max = 255, message = "El texto admite máximo 255 caracteres")
        String nota) {
}
