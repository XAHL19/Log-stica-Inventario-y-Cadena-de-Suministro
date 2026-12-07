package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Salida;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Una salida de mercancía. Igual que en las entradas, los listados no traen las líneas. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SalidaRespuesta(
        Long id,
        String numero,
        LocalDate fecha,
        String tipo,
        Long bodegaId,
        String bodegaNombre,
        Long clienteId,
        String clienteNombre,
        String motivo,
        String estado,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaRespuesta> lineas) {

    public static SalidaRespuesta resumen(Salida s) {
        return crear(s, null);
    }

    public static SalidaRespuesta completa(Salida s) {
        return crear(s, s.getDetalles().stream().map(LineaRespuesta::de).toList());
    }

    private static SalidaRespuesta crear(Salida s, List<LineaRespuesta> lineas) {
        return new SalidaRespuesta(s.getId(), s.getNumero(), s.getFecha(), s.getTipo(), s.getBodega().getId(),
                s.getBodega().getNombre(), s.getClienteId(), s.getClienteNombre(), s.getMotivo(), s.getEstado(),
                s.getUsuario(), s.getFechaCreacion(), lineas);
    }
}
