package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import java.time.LocalDateTime;

/** Una fila del kardex: qué entró o salió, el saldo que quedó y quién lo hizo. */
public record MovimientoRespuesta(
        Long id,
        LocalDateTime fecha,
        String tipo,
        String concepto,
        Long productoId,
        String productoCodigo,
        String productoNombre,
        Long bodegaId,
        String bodegaNombre,
        int cantidad,
        int saldo,
        String referencia,
        String usuario) {

    public static MovimientoRespuesta de(Movimiento m) {
        return new MovimientoRespuesta(m.getId(), m.getFecha(), m.getTipo(), m.getConcepto(), m.getProductoId(),
                m.getProductoCodigo(), m.getProductoNombre(), m.getBodega().getId(), m.getBodega().getNombre(),
                m.getCantidad(), m.getSaldo(), m.getReferencia(), m.getUsuario());
    }
}
