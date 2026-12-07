package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cuánto hay de un producto en una bodega y cuánto vale ese stock. */
public record ExistenciaRespuesta(
        Long id,
        Long productoId,
        String productoCodigo,
        String productoNombre,
        String unidadMedida,
        Long bodegaId,
        String bodegaCodigo,
        String bodegaNombre,
        int cantidad,
        BigDecimal costoUnitario,
        BigDecimal valorTotal,
        LocalDateTime fechaActualizacion) {

    public static ExistenciaRespuesta de(Existencia e) {
        return new ExistenciaRespuesta(e.getId(), e.getProductoId(), e.getProductoCodigo(), e.getProductoNombre(),
                e.getUnidadMedida(), e.getBodega().getId(), e.getBodega().getCodigo(), e.getBodega().getNombre(),
                e.getCantidad(), e.getCostoUnitario(), e.getValorTotal(), e.getFechaActualizacion());
    }
}
