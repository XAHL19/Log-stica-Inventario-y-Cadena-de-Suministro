package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Proveedor tal como lo entrega catalogo-service (GET /api/proveedores). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProveedorDto(
        Long id,
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String contacto,
        String telefono,
        String correo,
        String direccion,
        String ciudad,
        boolean activo,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion) {
}
