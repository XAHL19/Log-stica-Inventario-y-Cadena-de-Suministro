package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Cuerpo de POST /api/entradas. El número de la entrada NO se envía: lo asigna el servidor (ENT-00001, ENT-00002...)
 * para que dos usuarios nunca repitan número. La fecha es opcional: si falta se usa la de hoy.
 */
public record EntradaSolicitud(
        @NotNull(message = "Seleccione el proveedor")
        Long proveedorId,

        @NotNull(message = "Seleccione la bodega que recibe")
        Long bodegaId,

        @PastOrPresent(message = "La fecha no puede ser futura")
        LocalDate fecha,

        @Size(max = 40, message = "Documento del proveedor: máximo 40 caracteres")
        String documentoProveedor,

        @Size(max = 255, message = "Observación: máximo 255 caracteres")
        String observacion,

        @NotEmpty(message = "Agregue al menos un producto")
        @Size(max = 100, message = "Un documento admite máximo 100 productos")
        List<@Valid LineaEntradaSolicitud> lineas) {
}
