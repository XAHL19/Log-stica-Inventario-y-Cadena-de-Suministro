package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Un despacho completo, con sus productos y su historial (GET /api/despachos/{id}).
 *
 * Los métodos de abajo (pendiente(), puedeDarSalida()...) no vienen del servicio: son ayudas para que las pantallas
 * decidan qué botones mostrar. Repiten, a modo de pista, las reglas de despachos-service; quien decide de verdad
 * es el servicio, que vuelve a validar cada orden (si un botón sobrara, la orden se rechazaría con un mensaje claro).
 *
 * @param estado             PENDIENTE, EN_RUTA, ENTREGADO, DEVUELTO o CANCELADO
 * @param estadoEtiqueta     el mismo estado escrito para personas ("En ruta")
 * @param pendienteConfirmar null normalmente. SALIDA o DEVOLUCION si se le pidió esa operación al inventario y no llegó
 *                           la confirmación: el despacho se completa repitiendo la misma acción.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DespachoDto(
        Long id,
        String numero,
        LocalDate fecha,
        Long clienteId,
        String clienteNombre,
        Long bodegaId,
        String bodegaNombre,
        String direccionEntrega,
        Long transportadorId,
        String transportadorLogin,
        String transportadorNombre,
        String vehiculo,
        String numeroGuia,
        String observacion,
        String estado,
        String estadoEtiqueta,
        String pendienteConfirmar,
        String motivoDevolucion,
        BigDecimal subtotal,
        BigDecimal iva,
        BigDecimal total,
        String usuario,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaSalida,
        LocalDateTime fechaEntrega,
        List<Linea> lineas,
        List<Seguimiento> seguimiento) {

    /** Un producto del despacho con su precio de venta por unidad. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Linea(
            Long productoId,
            String productoCodigo,
            String productoNombre,
            int cantidad,
            BigDecimal precioUnitario,
            BigDecimal subtotal) {
    }

    /** Un renglón del historial: qué pasó, quién lo hizo y cuándo. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Seguimiento(
            String estado,
            String estadoEtiqueta,
            LocalDateTime fecha,
            String usuario,
            String detalle) {
    }

    /** Un círculo de la barra de pasos: su texto y su clase de estilo ("hecho", "actual", "problema" o vacía). */
    public record Paso(String etiqueta, String clase) {
    }

    // ------------------------------------------------------------------ en qué estado está

    public boolean pendiente() { return "PENDIENTE".equals(estado); }
    public boolean enRuta() { return "EN_RUTA".equals(estado); }
    public boolean entregado() { return "ENTREGADO".equals(estado); }
    public boolean devuelto() { return "DEVUELTO".equals(estado); }
    public boolean cancelado() { return "CANCELADO".equals(estado); }

    /** Hay una orden a inventario sin confirmar (la respuesta se perdió): solo se puede repetir esa misma orden. */
    public boolean porConfirmar() { return pendienteConfirmar != null; }
    public boolean confirmaSalida() { return "SALIDA".equals(pendienteConfirmar); }
    public boolean confirmaDevolucion() { return "DEVOLUCION".equals(pendienteConfirmar); }

    // ------------------------------------------------------------------ qué botones corresponden

    /** Dar salida (o repetirla, si quedó sin confirmar). */
    public boolean puedeDarSalida() { return pendiente() && (!porConfirmar() || confirmaSalida()); }

    /** Cambiar de transportador o vehículo, o cancelar: solo antes de que salga y sin nada por confirmar. */
    public boolean puedeReasignar() { return pendiente() && !porConfirmar(); }
    public boolean puedeCancelar() { return puedeReasignar(); }

    public boolean puedeEntregar() { return enRuta() && !porConfirmar(); }

    /** Registrar la devolución (o repetirla, si quedó sin confirmar). */
    public boolean puedeDevolver() { return enRuta() && (!porConfirmar() || confirmaDevolucion()); }

    // ------------------------------------------------------------------ para mostrar

    public int unidades() {
        return lineas == null ? 0 : lineas.stream().mapToInt(Linea::cantidad).sum();
    }

    /** El historial con lo más reciente arriba. */
    public List<Seguimiento> historial() {
        if (seguimiento == null) {
            return List.of();
        }
        List<Seguimiento> invertido = new ArrayList<>(seguimiento);
        Collections.reverse(invertido);
        return invertido;
    }

    /**
     * Los pasos que recorre un despacho, marcados según dónde va. Una devolución o una cancelación cortan el camino
     * normal (Pendiente, En ruta, Entregado) y se muestran como último paso en rojo.
     */
    public List<Paso> pasos() {
        if (estado == null) {
            return List.of();
        }
        return switch (estado) {
            case "PENDIENTE" -> List.of(new Paso("Pendiente", "actual"), new Paso("En ruta", ""), new Paso("Entregado", ""));
            case "EN_RUTA" -> List.of(new Paso("Pendiente", "hecho"), new Paso("En ruta", "actual"), new Paso("Entregado", ""));
            case "ENTREGADO" -> List.of(new Paso("Pendiente", "hecho"), new Paso("En ruta", "hecho"), new Paso("Entregado", "hecho"));
            case "DEVUELTO" -> List.of(new Paso("Pendiente", "hecho"), new Paso("En ruta", "hecho"), new Paso("Devuelto", "problema"));
            case "CANCELADO" -> List.of(new Paso("Pendiente", "hecho"), new Paso("Cancelado", "problema"));
            default -> List.of();
        };
    }
}
