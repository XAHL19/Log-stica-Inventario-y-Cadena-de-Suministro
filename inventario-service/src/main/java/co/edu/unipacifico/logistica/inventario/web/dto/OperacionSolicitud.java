package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Cuerpo de POST /api/operaciones: lo que despachos-service le pide a inventario.
 *
 *   clave        identifica la operación en el servicio que la pide (por ejemplo "DESP-00012-SALIDA"). Si la misma clave
 *                llega otra vez (porque el cliente no recibió la respuesta y reintenta), el stock NO se mueve de nuevo:
 *                se devuelve el resultado de la primera vez. Es lo que hace segura la repetición.
 *   concepto     DESPACHO (sale mercancía de la bodega) o DEVOLUCION (vuelve a la bodega)
 *   referencia   texto que queda en el kardex, por ejemplo "Despacho DES-00012"
 */
public record OperacionSolicitud(
        @NotBlank(message = "La clave de la operación es obligatoria")
        @Size(max = 80, message = "La clave admite máximo 80 caracteres")
        String clave,

        @NotBlank(message = "El concepto es obligatorio")
        @Pattern(regexp = "DESPACHO|DEVOLUCION", message = "El concepto debe ser DESPACHO o DEVOLUCION")
        String concepto,

        @NotNull(message = "Indique la bodega")
        Long bodegaId,

        @NotBlank(message = "La referencia es obligatoria")
        @Size(max = 60, message = "La referencia admite máximo 60 caracteres")
        String referencia,

        @NotEmpty(message = "Agregue al menos un producto")
        @Size(max = 100, message = "Una operación admite máximo 100 productos")
        List<@Valid LineaSolicitud> lineas) {
}
