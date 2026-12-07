package co.edu.unipacifico.logistica.despachos.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La máquina de estados del despacho: cada par (origen, destino) se prueba, no solo los caminos felices. */
class EstadoDespachoTest {

    /** Las ÚNICAS transiciones permitidas. Todo lo demás debe ser falso. */
    private static final Set<String> PERMITIDAS = Set.of(
            "PENDIENTE>EN_RUTA", "PENDIENTE>CANCELADO", "EN_RUTA>ENTREGADO", "EN_RUTA>DEVUELTO");

    @Test
    @DisplayName("De los 25 pares posibles, solo 4 transiciones están permitidas")
    void transiciones() {
        int permitidas = 0;
        for (EstadoDespacho origen : EstadoDespacho.values()) {
            for (EstadoDespacho destino : EstadoDespacho.values()) {
                boolean esperado = PERMITIDAS.contains(origen + ">" + destino);
                assertEquals(esperado, origen.puedePasarA(destino), origen + " -> " + destino);
                if (esperado) {
                    permitidas++;
                }
            }
        }
        assertEquals(4, permitidas);
    }

    @Test
    @DisplayName("ENTREGADO, DEVUELTO y CANCELADO son finales")
    void estadosFinales() {
        assertFalse(EstadoDespacho.PENDIENTE.esFinal());
        assertFalse(EstadoDespacho.EN_RUTA.esFinal());
        assertTrue(EstadoDespacho.ENTREGADO.esFinal());
        assertTrue(EstadoDespacho.DEVUELTO.esFinal());
        assertTrue(EstadoDespacho.CANCELADO.esFinal());
    }

    @Test
    @DisplayName("La clave de idempotencia es siempre la misma para el mismo despacho y la misma operación")
    void clavesDeOperacion() {
        assertEquals("DSP-00012-SALIDA", OperacionPendiente.SALIDA.clave("DSP-00012"));
        assertEquals("DSP-00012-DEVOLUCION", OperacionPendiente.DEVOLUCION.clave("DSP-00012"));
        assertEquals("DESPACHO", OperacionPendiente.SALIDA.concepto());
        assertEquals("DEVOLUCION", OperacionPendiente.DEVOLUCION.concepto());
        // Claves distintas para operaciones distintas: la devolución nunca se confunde con la salida.
        assertFalse(OperacionPendiente.SALIDA.clave("DSP-1").equals(OperacionPendiente.DEVOLUCION.clave("DSP-1")));
    }

    @Test
    @DisplayName("El despacho registra cada cambio de estado en su seguimiento y rechaza una transición prohibida")
    void despachoRegistraSeguimiento() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 7, 9, 0);
        Despacho despacho = new Despacho("DSP-00001", LocalDate.of(2026, 12, 7), 1L, "Cliente", 1L, "Bodega",
                "Calle 1", 4L, "tomas", "Tomás", null, null, null, "ana", ahora);
        despacho.anotar("ana", "Orden creada", ahora);

        despacho.cambiarEstado(EstadoDespacho.EN_RUTA, "laura", "Salió de Bodega", ahora.plusHours(1));
        despacho.cambiarEstado(EstadoDespacho.ENTREGADO, "tomas", "Entregado al cliente", ahora.plusHours(5));

        assertEquals(EstadoDespacho.ENTREGADO, despacho.getEstado());
        assertEquals(3, despacho.getSeguimiento().size());
        assertEquals(EstadoDespacho.PENDIENTE, despacho.getSeguimiento().get(0).getEstado());
        assertEquals(EstadoDespacho.EN_RUTA, despacho.getSeguimiento().get(1).getEstado());

        // Un despacho entregado no puede volver atrás, ni cancelarse.
        assertThrows(IllegalStateException.class,
                () -> despacho.cambiarEstado(EstadoDespacho.CANCELADO, "ana", "x", ahora));
        assertEquals(3, despacho.getSeguimiento().size());
    }

    @Test
    @DisplayName("Un detalle de seguimiento muy largo se recorta para que quepa en la columna")
    void detalleLargo() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 7, 9, 0);
        Despacho despacho = new Despacho("DSP-00001", LocalDate.of(2026, 12, 7), 1L, "Cliente", 1L, "Bodega",
                "Calle 1", 4L, "tomas", "Tomás", null, null, null, "ana", ahora);
        despacho.anotar("ana", "x".repeat(400), ahora);
        assertEquals(255, despacho.getSeguimiento().get(0).getDetalle().length());
    }
}
