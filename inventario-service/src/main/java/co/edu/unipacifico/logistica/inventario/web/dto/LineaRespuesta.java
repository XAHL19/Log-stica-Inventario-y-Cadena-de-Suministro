package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.DetalleEntrada;
import co.edu.unipacifico.logistica.inventario.dominio.DetalleSalida;
import co.edu.unipacifico.logistica.inventario.dominio.DetalleTransferencia;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * Una línea de un documento. Las entradas traen además el costo y el subtotal; en salidas y transferencias esos
 * dos campos no se incluyen en la respuesta.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LineaRespuesta(
        Long productoId,
        String productoCodigo,
        String productoNombre,
        int cantidad,
        BigDecimal costoUnitario,
        BigDecimal subtotal) {

    public static LineaRespuesta de(DetalleEntrada d) {
        return new LineaRespuesta(d.getProductoId(), d.getProductoCodigo(), d.getProductoNombre(), d.getCantidad(),
                d.getCostoUnitario(), d.getSubtotal());
    }

    public static LineaRespuesta de(DetalleSalida d) {
        return new LineaRespuesta(d.getProductoId(), d.getProductoCodigo(), d.getProductoNombre(), d.getCantidad(),
                null, null);
    }

    public static LineaRespuesta de(DetalleTransferencia d) {
        return new LineaRespuesta(d.getProductoId(), d.getProductoCodigo(), d.getProductoNombre(), d.getCantidad(),
                null, null);
    }
}
