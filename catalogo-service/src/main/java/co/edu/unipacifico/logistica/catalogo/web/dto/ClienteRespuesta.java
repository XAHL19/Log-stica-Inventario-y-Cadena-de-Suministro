package co.edu.unipacifico.logistica.catalogo.web.dto;

import co.edu.unipacifico.logistica.catalogo.dominio.Cliente;
import java.time.LocalDateTime;

/** Cliente tal como lo entrega la API. */
public record ClienteRespuesta(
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

    public static ClienteRespuesta de(Cliente c) {
        return new ClienteRespuesta(c.getId(), c.getTipoDocumento(), c.getNumeroDocumento(), c.getNombres(),
                c.getTelefono(), c.getCorreo(), c.getDireccion(), c.getCiudad(),
                c.isActivo(), c.getFechaCreacion(), c.getFechaActualizacion());
    }
}
