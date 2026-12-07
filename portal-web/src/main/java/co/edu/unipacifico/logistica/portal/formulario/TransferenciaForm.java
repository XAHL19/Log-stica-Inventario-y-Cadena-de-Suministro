package co.edu.unipacifico.logistica.portal.formulario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** Formulario de un traslado entre bodegas. Sus campos son los mismos del JSON de POST /api/transferencias. */
public class TransferenciaForm {

    @NotNull(message = "Seleccione la bodega de origen")
    private Long bodegaOrigenId;

    @NotNull(message = "Seleccione la bodega de destino")
    private Long bodegaDestinoId;

    @Size(max = 100, message = "El responsable admite máximo 100 caracteres")
    private String responsable;

    @Size(max = 255, message = "La observación admite máximo 255 caracteres")
    private String observacion;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate fecha = LocalDate.now();

    @NotEmpty(message = "Agregue al menos un producto")
    @Size(max = 100, message = "Un documento admite máximo 100 productos")
    private List<@Valid LineaForm> lineas = new ArrayList<>(List.of(new LineaForm()));

    public Long getBodegaOrigenId() { return bodegaOrigenId; }
    public void setBodegaOrigenId(Long bodegaOrigenId) { this.bodegaOrigenId = bodegaOrigenId; }

    public Long getBodegaDestinoId() { return bodegaDestinoId; }
    public void setBodegaDestinoId(Long bodegaDestinoId) { this.bodegaDestinoId = bodegaDestinoId; }

    public String getResponsable() { return responsable; }
    public void setResponsable(String responsable) { this.responsable = responsable; }

    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public List<LineaForm> getLineas() { return lineas; }
    public void setLineas(List<LineaForm> lineas) { this.lineas = lineas; }
}
