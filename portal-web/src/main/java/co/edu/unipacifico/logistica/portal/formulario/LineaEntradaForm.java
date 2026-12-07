package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Una fila de una entrada: producto, cantidad recibida y lo que costó cada unidad. */
public class LineaEntradaForm extends LineaForm {

    @NotNull(message = "El costo unitario es obligatorio")
    @DecimalMin(value = "0.00", message = "El costo unitario no puede ser negativo")
    @Digits(integer = 12, fraction = 2, message = "El costo admite hasta 12 enteros y 2 decimales")
    private BigDecimal costoUnitario;

    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public void setCostoUnitario(BigDecimal costoUnitario) { this.costoUnitario = costoUnitario; }
}
