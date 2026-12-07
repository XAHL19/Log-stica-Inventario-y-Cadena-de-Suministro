package co.edu.unipacifico.logistica.catalogo.web.dto;

import co.edu.unipacifico.logistica.catalogo.dominio.Producto;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Producto tal como lo entrega la API. Incluye el nombre de la categoría para que quien consulta
 * (portal, inventario, despachos) no tenga que hacer una segunda llamada solo para mostrarlo.
 */
public record ProductoRespuesta(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        Long categoriaId,
        String categoriaNombre,
        String unidadMedida,
        BigDecimal precioCompra,
        BigDecimal precioVenta,
        int stockMinimo,
        int stockMaximo,
        boolean activo,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion) {

    public static ProductoRespuesta de(Producto p) {
        return new ProductoRespuesta(p.getId(), p.getCodigo(), p.getNombre(), p.getDescripcion(),
                p.getCategoria().getId(), p.getCategoria().getNombre(), p.getUnidadMedida(),
                p.getPrecioCompra(), p.getPrecioVenta(), p.getStockMinimo(), p.getStockMaximo(),
                p.isActivo(), p.getFechaCreacion(), p.getFechaActualizacion());
    }
}
