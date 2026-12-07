package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulario de una salida de mercancía por una causa distinta del despacho (venta directa, merma, ajuste o consumo
 * interno). Sus campos son los mismos del JSON de POST /api/salidas. Los despachos a clientes se hacen desde el módulo
 * de despachos, que descuenta el stock por su cuenta.
 */
public class SalidaForm {

    @NotBlank(message = "Seleccione el tipo de salida")
    @Pattern(regexp = "VENTA|MERMA|AJUSTE|CONSUMO_INTERNO", message = "El tipo de salida no es válido")
    private String tipo = "VENTA";

    @NotNull(message = "Seleccione la bodega")
    private Long bodegaId;

    /** Solo se usa cuando el tipo es VENTA; en los demás tipos se descarta antes de enviar. */
    private Long clienteId;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 255, message = "El motivo admite máximo 255 caracteres")
    private String motivo;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate fecha = LocalDate.now();

    @NotEmpty(message = "Agregue al menos un producto")
    @Size(max = 100, message = "Un documento admite máximo 100 productos")
    private List<@Valid LineaForm> lineas = new ArrayList<>(List.of(new LineaForm()));

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public Long getBodegaId() { return bodegaId; }
    public void setBodegaId(Long bodegaId) { this.bodegaId = bodegaId; }

    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public List<LineaForm> getLineas() { return lineas; }
    public void setLineas(List<LineaForm> lineas) { this.lineas = lineas; }
}
