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

/**
 * Formulario de una entrada de mercancía. Sus campos son los mismos del JSON de POST /api/entradas.
 * El número de la entrada no se pide: lo asigna inventario-service (ENT-00001, ENT-00002...).
 */
public class EntradaForm {

    @NotNull(message = "Seleccione el proveedor")
    private Long proveedorId;

    @NotNull(message = "Seleccione la bodega que recibe")
    private Long bodegaId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate fecha = LocalDate.now();

    @Size(max = 40, message = "El documento del proveedor admite máximo 40 caracteres")
    private String documentoProveedor;

    @Size(max = 255, message = "La observación admite máximo 255 caracteres")
    private String observacion;

    /** Nace con una fila vacía para que la pantalla muestre de entrada dónde escribir. */
    @NotEmpty(message = "Agregue al menos un producto")
    @Size(max = 100, message = "Un documento admite máximo 100 productos")
    private List<@Valid LineaEntradaForm> lineas = new ArrayList<>(List.of(new LineaEntradaForm()));

    public Long getProveedorId() { return proveedorId; }
    public void setProveedorId(Long proveedorId) { this.proveedorId = proveedorId; }

    public Long getBodegaId() { return bodegaId; }
    public void setBodegaId(Long bodegaId) { this.bodegaId = bodegaId; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getDocumentoProveedor() { return documentoProveedor; }
    public void setDocumentoProveedor(String documentoProveedor) { this.documentoProveedor = documentoProveedor; }

    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }

    public List<LineaEntradaForm> getLineas() { return lineas; }
    public void setLineas(List<LineaEntradaForm> lineas) { this.lineas = lineas; }
}
