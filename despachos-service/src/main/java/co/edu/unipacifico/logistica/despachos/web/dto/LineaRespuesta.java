package co.edu.unipacifico.logistica.despachos.web.dto;

import co.edu.unipacifico.logistica.despachos.dominio.DetalleDespacho;
import java.math.BigDecimal;

/** Una línea del despacho tal como la devuelve la API. */
public record LineaRespuesta(
        Long productoId,
        String productoCodigo,
        String productoNombre,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal) {

    public static LineaRespuesta de(DetalleDespacho d) {
        return new LineaRespuesta(d.getProductoId(), d.getProductoCodigo(), d.getProductoNombre(), d.getCantidad(),
                d.getPrecioUnitario(), d.getSubtotal());
    }
}
