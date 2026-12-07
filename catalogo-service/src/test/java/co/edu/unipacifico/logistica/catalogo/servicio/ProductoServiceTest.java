package co.edu.unipacifico.logistica.catalogo.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import co.edu.unipacifico.logistica.catalogo.dominio.Producto;
import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.catalogo.repositorio.CategoriaRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProductoRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoSolicitud;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Pruebas unitarias de las reglas de ProductoService. Los repositorios son simulados (Mockito):
 * no hay base de datos, así que cada prueba comprueba una sola regla.
 */
@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock private ProductoRepository productos;
    @Mock private CategoriaRepository categorias;
    @InjectMocks private ProductoService servicio;

    private Categoria alimentos;

    @BeforeEach
    void categoriaBase() {
        alimentos = new Categoria("Alimentos", "No perecederos");
        ReflectionTestUtils.setField(alimentos, "id", 1L);
    }

    private ProductoSolicitud solicitud(String codigo, int minimo, int maximo) {
        return new ProductoSolicitud(codigo, "  Arroz 500 g ", "Paquete", 1L, "und",
                new BigDecimal("1800.00"), new BigDecimal("2500.00"), minimo, maximo);
    }

    @Test
    @DisplayName("Al crear, el código y la unidad se guardan en mayúsculas y sin espacios sobrantes")
    void crearNormalizaTextos() {
        when(productos.existsByCodigoIgnoreCase("ARR-500")).thenReturn(false);
        when(categorias.findById(1L)).thenReturn(Optional.of(alimentos));
        when(productos.saveAndFlush(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

        ProductoRespuesta creado = servicio.crear(solicitud("  arr-500 ", 50, 500));

        assertThat(creado.codigo()).isEqualTo("ARR-500");
        assertThat(creado.nombre()).isEqualTo("Arroz 500 g");
        assertThat(creado.unidadMedida()).isEqualTo("UND");
        assertThat(creado.categoriaNombre()).isEqualTo("Alimentos");
        assertThat(creado.activo()).isTrue();
    }

    @Test
    @DisplayName("Un código repetido se rechaza con el campo señalado y no se guarda nada")
    void codigoRepetido() {
        when(productos.existsByCodigoIgnoreCase("ARR-500")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(solicitud("arr-500", 50, 500)))
                .isInstanceOfSatisfying(RegistroDuplicadoException.class, e -> {
                    assertThat(e.getCampo()).isEqualTo("codigo");
                    assertThat(e.getMessage()).isEqualTo("Ya existe un producto con ese código");
                });
        verify(productos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("El stock máximo no puede ser menor que el mínimo")
    void stockInvertido() {
        when(productos.existsByCodigoIgnoreCase("ARR-500")).thenReturn(false);

        assertThatThrownBy(() -> servicio.crear(solicitud("ARR-500", 100, 10)))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                    assertThat(e.getCampo()).isEqualTo("stockMaximo");
                    assertThat(e.getMessage()).isEqualTo("El stock máximo no puede ser menor que el stock mínimo");
                });
    }

    @Test
    @DisplayName("Una categoría inexistente se rechaza")
    void categoriaInexistente() {
        when(productos.existsByCodigoIgnoreCase("ARR-500")).thenReturn(false);
        when(categorias.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.crear(solicitud("ARR-500", 50, 500)))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("categoriaId"));
    }

    @Test
    @DisplayName("No se crean productos en una categoría desactivada")
    void categoriaDesactivada() {
        alimentos.cambiarEstado(false);
        when(productos.existsByCodigoIgnoreCase("ARR-500")).thenReturn(false);
        when(categorias.findById(1L)).thenReturn(Optional.of(alimentos));

        assertThatThrownBy(() -> servicio.crear(solicitud("ARR-500", 50, 500)))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMessage()).contains("desactivada"));
    }

    @Test
    @DisplayName("Al editar se conserva la categoría actual aunque se haya desactivado después")
    void editarConservaCategoriaDesactivada() {
        Producto existente = new Producto("ARR-500", "Arroz", null, alimentos, "UND",
                new BigDecimal("1800.00"), new BigDecimal("2500.00"), 50, 500);
        ReflectionTestUtils.setField(existente, "id", 7L);
        alimentos.cambiarEstado(false);
        when(productos.buscarConCategoria(7L)).thenReturn(Optional.of(existente));
        when(productos.existsByCodigoIgnoreCaseAndIdNot("ARR-500", 7L)).thenReturn(false);
        when(categorias.findById(1L)).thenReturn(Optional.of(alimentos));
        when(productos.saveAndFlush(existente)).thenReturn(existente);

        ProductoRespuesta editado = servicio.actualizar(7L, solicitud("ARR-500", 60, 600));

        assertThat(editado.stockMinimo()).isEqualTo(60);
        assertThat(editado.categoriaId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Consultar un producto que no existe devuelve 'no encontrado'")
    void noExiste() {
        when(productos.buscarConCategoria(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtener(99L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Desactivar y reactivar cambia el estado y repetirlo no falla")
    void cambiarEstado() {
        Producto existente = new Producto("ARR-500", "Arroz", null, alimentos, "UND",
                new BigDecimal("1800.00"), new BigDecimal("2500.00"), 50, 500);
        when(productos.buscarConCategoria(7L)).thenReturn(Optional.of(existente));
        when(productos.saveAndFlush(existente)).thenReturn(existente);

        assertThat(servicio.cambiarEstado(7L, false).activo()).isFalse();
        assertThat(servicio.cambiarEstado(7L, false).activo()).isFalse();   // idempotente
        assertThat(servicio.cambiarEstado(7L, true).activo()).isTrue();
    }

    @Test
    @DisplayName("Con ids se consultan solo esos productos y no se aplican los demás filtros")
    void listarPorIds() {
        Producto uno = new Producto("ARR-500", "Arroz", null, alimentos, "UND",
                new BigDecimal("1800.00"), new BigDecimal("2500.00"), 50, 500);
        when(productos.buscarPorIds(List.of(1L, 2L))).thenReturn(List.of(uno));

        assertThat(servicio.listar("ignorado", 9L, true, List.of(1L, 2L))).hasSize(1);
        verify(productos, never()).buscar(any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("Pedir demasiados ids en una sola consulta se rechaza")
    void demasiadosIds() {
        List<Long> muchos = LongStream.rangeClosed(1, Normalizacion.MAX_IDS + 1L).boxed().toList();

        assertThatThrownBy(() -> servicio.listar(null, null, false, muchos))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("ids"));
    }
}
