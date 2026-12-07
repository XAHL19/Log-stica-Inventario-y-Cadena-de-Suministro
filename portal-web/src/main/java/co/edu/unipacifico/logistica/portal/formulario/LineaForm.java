package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Una fila de una salida o de una transferencia: qué producto y cuántas unidades.
 * Las entradas usan LineaEntradaForm, que además lleva el costo.
 *
 * Los mensajes son los mismos que devuelve inventario-service, para que el usuario vea el mismo texto
 * tanto si el error lo detecta el portal como si lo detecta el servicio.
 */
public class LineaForm {

    @NotNull(message = "Seleccione el producto en cada fila")
    private Long productoId;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad debe ser mayor que cero")
    @Max(value = 1_000_000, message = "La cantidad máxima por fila es 1.000.000")
    private Integer cantidad;

    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }

    public Integer getCantidad() { return cantidad; }
    public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
}
