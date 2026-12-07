package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Transferencia;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Un traslado entre bodegas. Igual que en las entradas, los listados no traen las líneas. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransferenciaRespuesta(
        Long id,
        String numero,
        LocalDate fecha,
        Long bodegaOrigenId,
        String bodegaOrigenNombre,
        Long bodegaDestinoId,
        String bodegaDestinoNombre,
        String responsable,
        String observacion,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaRespuesta> lineas) {

    public static TransferenciaRespuesta resumen(Transferencia t) {
        return crear(t, null);
    }

    public static TransferenciaRespuesta completa(Transferencia t) {
        return crear(t, t.getDetalles().stream().map(LineaRespuesta::de).toList());
    }

    private static TransferenciaRespuesta crear(Transferencia t, List<LineaRespuesta> lineas) {
        return new TransferenciaRespuesta(t.getId(), t.getNumero(), t.getFecha(), t.getBodegaOrigen().getId(),
                t.getBodegaOrigen().getNombre(), t.getBodegaDestino().getId(), t.getBodegaDestino().getNombre(),
                t.getResponsable(), t.getObservacion(), t.getUsuario(), t.getFechaCreacion(), lineas);
    }
}
