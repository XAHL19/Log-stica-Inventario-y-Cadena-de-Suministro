package co.edu.unipacifico.logistica.inventario.web.dto;

import java.util.List;

/**
 * Resultado de POST /api/operaciones.
 *
 *   repetida   false = la operación se acaba de hacer; true = la clave ya se había procesado y esto es el
 *              resultado de la primera vez (el stock no se movió otra vez)
 *   lineas     por cada producto, cuántas unidades se movieron y el saldo que quedó en la bodega
 */
public record OperacionRespuesta(
        String clave,
        String concepto,
        String referencia,
        Long bodegaId,
        String bodegaNombre,
        boolean repetida,
        List<Linea> lineas) {

    public record Linea(Long productoId, String productoCodigo, String productoNombre, int cantidad, int saldo) {
    }

    /** La misma respuesta marcada como "repetida" (se usa cuando la clave ya existía). */
    public OperacionRespuesta comoRepetida() {
        return new OperacionRespuesta(clave, concepto, referencia, bodegaId, bodegaNombre, true, lineas);
    }
}
