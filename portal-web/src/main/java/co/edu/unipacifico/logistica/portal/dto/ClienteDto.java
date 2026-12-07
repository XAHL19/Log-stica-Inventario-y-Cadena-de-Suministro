package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Cliente (a quien se despacha mercancía) tal como lo entrega catalogo-service (GET /api/clientes). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClienteDto(
        Long id,
        String tipoDocumento,
        String numeroDocumento,
        String nombres,
        String telefono,
        String correo,
        String direccion,
        String ciudad,
        boolean activo,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion) {
}
