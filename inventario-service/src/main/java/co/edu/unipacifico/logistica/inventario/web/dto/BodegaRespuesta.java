package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import java.time.LocalDateTime;

/** Una bodega tal como la devuelve la API. "unidades" es el total de productos que hay guardados en ella. */
public record BodegaRespuesta(
        Long id,
        String codigo,
        String nombre,
        String ciudad,
        String direccion,
        String responsable,
        String telefono,
        boolean activo,
        long unidades,
        LocalDateTime fechaActualizacion) {

    public static BodegaRespuesta de(Bodega b, long unidades) {
        return new BodegaRespuesta(b.getId(), b.getCodigo(), b.getNombre(), b.getCiudad(), b.getDireccion(),
                b.getResponsable(), b.getTelefono(), b.isActivo(), unidades, b.getFechaActualizacion());
    }
}
