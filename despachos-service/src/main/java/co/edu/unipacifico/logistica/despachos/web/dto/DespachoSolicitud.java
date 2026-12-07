package co.edu.unipacifico.logistica.despachos.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Cuerpo de POST /api/despachos. El número (DSP-00001...) NO se envía: lo asigna el servidor para que dos usuarios
 * nunca repitan número. La fecha es opcional: si falta se usa la de hoy.
 *
 * Crear el despacho NO mueve el stock: la mercancía sale de la bodega cuando se da la salida (POST .../salida).
 */
public record DespachoSolicitud(
        // Mismo mensaje que el formulario del portal: así se lee igual venga el error de donde venga.
        @PastOrPresent(message = "La fecha no puede ser futura")
        LocalDate fecha,

        @NotNull(message = "Seleccione el cliente")
        Long clienteId,

        @NotNull(message = "Seleccione la bodega de origen")
        Long bodegaId,

        @NotBlank(message = "La dirección de entrega es obligatoria")
        @Size(max = 200, message = "Dirección: máximo 200 caracteres")
        String direccionEntrega,

        @NotNull(message = "Asigne el transportador")
        Long transportadorId,

        @Size(max = 20, message = "Vehículo: máximo 20 caracteres")
        String vehiculo,

        @Size(max = 40, message = "Guía: máximo 40 caracteres")
        String numeroGuia,

        @Size(max = 255, message = "Observación: máximo 255 caracteres")
        String observacion,

        @NotEmpty(message = "Agregue al menos un producto al despacho")
        @Size(max = 100, message = "Un despacho admite máximo 100 productos")
        List<@Valid LineaDespachoSolicitud> lineas) {
}
