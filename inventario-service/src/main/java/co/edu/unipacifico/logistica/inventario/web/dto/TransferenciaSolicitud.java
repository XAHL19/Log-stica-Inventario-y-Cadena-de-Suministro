package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Cuerpo de POST /api/transferencias. El número lo asigna el servidor (TRF-00001...). */
public record TransferenciaSolicitud(
        @NotNull(message = "Seleccione la bodega de origen")
        Long bodegaOrigenId,

        @NotNull(message = "Seleccione la bodega de destino")
        Long bodegaDestinoId,

        @Size(max = 100, message = "Responsable: máximo 100 caracteres")
        String responsable,

        @Size(max = 255, message = "Observación: máximo 255 caracteres")
        String observacion,

        @PastOrPresent(message = "La fecha no puede ser futura")
        LocalDate fecha,

        @NotEmpty(message = "Agregue al menos un producto")
        @Size(max = 100, message = "Un documento admite máximo 100 productos")
        List<@Valid LineaSolicitud> lineas) {
}
