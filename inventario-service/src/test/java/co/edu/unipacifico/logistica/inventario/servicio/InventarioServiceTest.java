package co.edu.unipacifico.logistica.inventario.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.ExistenciaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.MovimientoRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Pruebas unitarias de la regla central: el stock nunca queda negativo y cada cambio deja su fila en el kardex.
 * Los repositorios son dobles de prueba; no hay Spring ni base de datos.
 */
class InventarioServiceTest {

    private static final ProductoCatalogo ARROZ = new ProductoCatalogo(1L, "ARR-500", "Arroz 500 g", "UND",
            new BigDecimal("1800.00"), 50, 500, true);

    private ExistenciaRepository existencias;
    private MovimientoRepository movimientos;
    private InventarioService inventario;
    private Bodega bodega;

    @BeforeEach
    void preparar() {
        existencias = mock(ExistenciaRepository.class);
        movimientos = mock(MovimientoRepository.class);
        inventario = new InventarioService(existencias, movimientos);
        bodega = new Bodega("BOD-BUN", "Bodega Buenaventura", "Buenaventura", null, null, null);
    }

    private Existencia conStock(int cantidad) {
        Existencia existencia = new Existencia(ARROZ, bodega);
        existencia.sumar(cantidad);
        when(existencias.bloquear(eq(1L), any())).thenReturn(Optional.of(existencia));
        return existencia;
    }

    @Test
    @DisplayName("Restar más de lo que hay se rechaza con el mensaje de existencias insuficientes y no toca nada")
    void noPermiteStockNegativo() {
        Existencia existencia = conStock(10);

        assertThatThrownBy(() -> inventario.restar(bodega, 1L, "Arroz 500 g", 11, "MERMA", "Salida SAL-1", "ana", null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 10, solicitado 11.");

        assertThat(existencia.getCantidad()).isEqualTo(10);
        verify(movimientos, never()).save(any());
    }

    @Test
    @DisplayName("Si el producto nunca entró a la bodega, el disponible es 0")
    void productoSinFilaDeExistencias() {
        when(existencias.bloquear(eq(1L), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inventario.restar(bodega, 1L, "Arroz 500 g", 1, "MERMA", "Salida SAL-1", "ana", null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("disponible 0, solicitado 1");
    }

    @Test
    @DisplayName("Sacar exactamente lo que hay deja el saldo en 0 y escribe la fila del kardex")
    void sacarTodo() {
        Existencia existencia = conStock(10);

        inventario.restar(bodega, 1L, "Arroz 500 g", 10, "VENTA", "Salida SAL-1", "ana", "CLAVE-1");

        assertThat(existencia.getCantidad()).isZero();
        ArgumentCaptor<Movimiento> captura = ArgumentCaptor.forClass(Movimiento.class);
        verify(movimientos).save(captura.capture());
        Movimiento fila = captura.getValue();
        assertThat(fila.getTipo()).isEqualTo(Movimiento.SALIDA);
        assertThat(fila.getConcepto()).isEqualTo("VENTA");
        assertThat(fila.getCantidad()).isEqualTo(10);
        assertThat(fila.getSaldo()).isZero();
        assertThat(fila.getUsuario()).isEqualTo("ana");
        assertThat(fila.getOperacionClave()).isEqualTo("CLAVE-1");
    }

    @Test
    @DisplayName("Sumar a un producto que nunca entró crea su fila de existencias con el saldo correcto")
    void sumarCreaLaFila() {
        when(existencias.bloquear(eq(1L), any())).thenReturn(Optional.empty());
        when(existencias.saveAndFlush(any(Existencia.class))).thenAnswer(llamada -> llamada.getArgument(0));

        Existencia existencia = inventario.sumar(bodega, ARROZ, 25, Movimiento.ENTRADA_PROVEEDOR, "Entrada ENT-1",
                "laura", null);

        assertThat(existencia.getCantidad()).isEqualTo(25);
        assertThat(existencia.getProductoCodigo()).isEqualTo("ARR-500");
        assertThat(existencia.getCostoUnitario()).isEqualByComparingTo("1800.00");
        ArgumentCaptor<Movimiento> captura = ArgumentCaptor.forClass(Movimiento.class);
        verify(movimientos).save(captura.capture());
        assertThat(captura.getValue().getSaldo()).isEqualTo(25);
        assertThat(captura.getValue().getTipo()).isEqualTo(Movimiento.ENTRADA);
    }

    @Test
    @DisplayName("Devolver a una fila inexistente se rechaza (no se inventa stock de la nada)")
    void sumarExistenteSinFila() {
        when(existencias.bloquear(eq(1L), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inventario.sumarExistente(bodega, 1L, 5, Movimiento.ANULACION, "Anulación", "ana", null))
                .isInstanceOf(ReglaNegocioException.class);
        verify(movimientos, never()).save(any());
    }
}
