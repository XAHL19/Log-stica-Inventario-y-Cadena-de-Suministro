package co.edu.unipacifico.logistica.despachos.cliente;

import java.util.List;

/**
 * Lo que despachos le pide a inventario (POST /api/operaciones): sacar o devolver mercancía de una bodega.
 *
 * @param clave      identifica la operación; si llega repetida, inventario NO mueve el stock otra vez
 * @param concepto   DESPACHO (la mercancía sale de la bodega) o DEVOLUCION (vuelve a la bodega)
 * @param referencia texto que queda en el kardex, por ejemplo "Despacho DSP-00012"
 */
public record SolicitudOperacion(String clave, String concepto, Long bodegaId, String referencia, List<Linea> lineas) {

    public record Linea(Long productoId, int cantidad) {
    }
}
