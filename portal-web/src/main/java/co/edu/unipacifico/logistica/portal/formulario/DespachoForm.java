package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulario de un despacho. Sus campos son los mismos del JSON de POST /api/despachos.
 * El número (DSP-00001, DSP-00002...) no se pide: lo asigna despachos-service para que dos personas nunca lo repitan.
 *
 * Los mensajes son los mismos que devuelve el servicio, para que el usuario vea el mismo texto tanto si el error
 * lo detecta el portal como si lo detecta el servicio.
 */
public class DespachoForm {

    @NotNull(message = "Seleccione el cliente")
    private Long clienteId;

    @NotNull(message = "Seleccione la bodega de origen")
    private Long bodegaId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate fecha = LocalDate.now();

    @NotBlank(message = "La dirección de entrega es obligatoria")
    @Size(max = 200, message = "Dirección: máximo 200 caracteres")
    private String direccionEntrega;

    @NotNull(message = "Asigne el transportador")
    private Long transportadorId;

    @Size(max = 20, message = "Vehículo: máximo 20 caracteres")
    private String vehiculo;

    @Size(max = 40, message = "Guía: máximo 40 caracteres")
    private String numeroGuia;

    @Size(max = 255, message = "Observación: máximo 255 caracteres")
    private String observacion;

    /** Nace con una fila vacía para que la pantalla muestre de entrada dónde escribir. */
    @NotEmpty(message = "Agregue al menos un producto al despacho")
    @Size(max = 100, message = "Un despacho admite máximo 100 productos")
    private List<@Valid LineaDespachoForm> lineas = new ArrayList<>(List.of(new LineaDespachoForm()));

    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }

    public Long getBodegaId() { return bodegaId; }
    public void setBodegaId(Long bodegaId) { this.bodegaId = bodegaId; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getDireccionEntrega() { return direccionEntrega; }
    public void setDireccionEntrega(String direccionEntrega) { this.direccionEntrega = direccionEntrega; }

    public Long getTransportadorId() { return transportadorId; }
    public void setTransportadorId(Long transportadorId) { this.transportadorId = transportadorId; }

    public String getVehiculo() { return vehiculo; }
    public void setVehiculo(String vehiculo) { this.vehiculo = vehiculo; }

    public String getNumeroGuia() { return numeroGuia; }
    public void setNumeroGuia(String numeroGuia) { this.numeroGuia = numeroGuia; }

    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }

    public List<LineaDespachoForm> getLineas() { return lineas; }
    public void setLineas(List<LineaDespachoForm> lineas) { this.lineas = lineas; }
}
