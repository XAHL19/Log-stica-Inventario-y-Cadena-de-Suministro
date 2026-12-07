package co.edu.unipacifico.logistica.catalogo.web.dto;

import co.edu.unipacifico.logistica.catalogo.dominio.Proveedor;
import java.time.LocalDateTime;

/** Proveedor tal como lo entrega la API. */
public record ProveedorRespuesta(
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

    public static ProveedorRespuesta de(Proveedor p) {
        return new ProveedorRespuesta(p.getId(), p.getTipoDocumento(), p.getNumeroDocumento(), p.getRazonSocial(),
                p.getContacto(), p.getTelefono(), p.getCorreo(), p.getDireccion(), p.getCiudad(),
                p.isActivo(), p.getFechaCreacion(), p.getFechaActualizacion());
    }
}
