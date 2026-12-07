package co.edu.unipacifico.logistica.despachos.web.dto;

import co.edu.unipacifico.logistica.despachos.dominio.SeguimientoDespacho;
import java.time.LocalDateTime;

/** Una línea de la historia del despacho: qué pasó, cuándo y quién. */
public record SeguimientoRespuesta(String estado, String estadoEtiqueta, LocalDateTime fecha, String usuario,
                                   String detalle) {

    public static SeguimientoRespuesta de(SeguimientoDespacho s) {
        return new SeguimientoRespuesta(s.getEstado().name(), s.getEstado().etiqueta(), s.getFecha(), s.getUsuario(),
                s.getDetalle());
    }
}
