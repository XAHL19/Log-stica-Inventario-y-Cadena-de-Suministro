package co.edu.unipacifico.logistica.inventario.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Cuerpo de POST /api/salidas (mercancía que sale por una causa distinta del despacho). El número lo asigna
 * el servidor (SAL-00001...). El cliente solo es obligatorio cuando el tipo es VENTA.
 */
public record SalidaSolicitud(
        @NotBlank(message = "Seleccione el tipo de salida")
        @Pattern(regexp = "VENTA|MERMA|AJUSTE|CONSUMO_INTERNO", message = "El tipo de salida no es válido")
        String tipo,

        @NotNull(message = "Seleccione la bodega")
        Long bodegaId,

        Long clienteId,

        @NotBlank(message = "El motivo es obligatorio")
        @Size(max = 255, message = "Motivo: máximo 255 caracteres")
        String motivo,

        @PastOrPresent(message = "La fecha no puede ser futura")
        LocalDate fecha,

        @NotEmpty(message = "Agregue al menos un producto")
        @Size(max = 100, message = "Un documento admite máximo 100 productos")
        List<@Valid LineaSolicitud> lineas) {
}
