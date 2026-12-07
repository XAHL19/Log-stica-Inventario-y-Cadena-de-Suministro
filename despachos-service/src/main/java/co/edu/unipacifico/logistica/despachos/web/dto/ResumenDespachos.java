package co.edu.unipacifico.logistica.despachos.web.dto;

/**
 * Cuántos despachos hay en cada estado (para el tablero del portal). Un transportador solo cuenta los suyos.
 *
 * @param porConfirmar despachos con una operación de inventario sin confirmar (necesitan atención)
 */
public record ResumenDespachos(
        long total,
        long pendientes,
        long enRuta,
        long entregados,
        long devueltos,
        long cancelados,
        long porConfirmar) {
}
