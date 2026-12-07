package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.dominio.Entrada;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Una entrada de mercancía. En los listados NO trae las líneas ("lineas" se omite del JSON) para no cargar
 * el detalle de cientos de documentos; en la consulta de una sola entrada sí vienen.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EntradaRespuesta(
        Long id,
        String numero,
        LocalDate fecha,
        Long proveedorId,
        String proveedorNombre,
        Long bodegaId,
        String bodegaNombre,
        String documentoProveedor,
        String estado,
        String observacion,
        BigDecimal subtotal,
        BigDecimal iva,
        BigDecimal total,
        String usuario,
        LocalDateTime fechaCreacion,
        List<LineaRespuesta> lineas) {

    /** Versión corta, sin líneas, para los listados. */
    public static EntradaRespuesta resumen(Entrada e) {
        return crear(e, null);
    }

    /** Versión completa, con todas las líneas. */
    public static EntradaRespuesta completa(Entrada e) {
        return crear(e, e.getDetalles().stream().map(LineaRespuesta::de).toList());
    }

    private static EntradaRespuesta crear(Entrada e, List<LineaRespuesta> lineas) {
        return new EntradaRespuesta(e.getId(), e.getNumero(), e.getFecha(), e.getProveedorId(), e.getProveedorNombre(),
                e.getBodega().getId(), e.getBodega().getNombre(), e.getDocumentoProveedor(), e.getEstado(),
                e.getObservacion(), e.getSubtotal(), e.getIva(), e.getTotal(), e.getUsuario(), e.getFechaCreacion(),
                lineas);
    }
}
