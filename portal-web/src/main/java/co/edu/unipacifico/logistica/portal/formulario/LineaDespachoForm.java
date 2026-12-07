package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

/**
 * Una fila de un despacho: producto, cantidad y precio de venta por unidad.
 * El precio es opcional: si se deja vacío, despachos-service usa el precio de venta que tiene el producto en el catálogo.
 */
public class LineaDespachoForm extends LineaForm {

    @DecimalMin(value = "0.00", message = "El precio unitario no puede ser negativo")
    @Digits(integer = 12, fraction = 2, message = "Precio: máximo 12 enteros y 2 decimales")
    private BigDecimal precioUnitario;

    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }
}
