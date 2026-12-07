package co.edu.unipacifico.logistica.catalogo.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.catalogo.repositorio.CategoriaRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProductoRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaSolicitud;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** Pruebas unitarias de las reglas de CategoriaService (repositorios simulados con Mockito). */
@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock private CategoriaRepository categorias;
    @Mock private ProductoRepository productos;
    @InjectMocks private CategoriaService servicio;

    private Categoria aseo;

    @BeforeEach
    void categoriaBase() {
        aseo = new Categoria("Aseo", "Limpieza");
        ReflectionTestUtils.setField(aseo, "id", 2L);
    }

    @Test
    @DisplayName("Una categoría con productos no se elimina y el mensaje dice cuántos tiene")
    void noEliminaConProductos() {
        when(categorias.findById(2L)).thenReturn(Optional.of(aseo));
        when(productos.countByCategoriaId(2L)).thenReturn(3L);

        assertThatThrownBy(() -> servicio.eliminar(2L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getMessage()).contains("3 productos").contains("Desactívela"));
        verify(categorias, never()).delete(any());
    }

    @Test
    @DisplayName("Una categoría sin productos sí se elimina")
    void eliminaSinProductos() {
        when(categorias.findById(2L)).thenReturn(Optional.of(aseo));
        when(productos.countByCategoriaId(2L)).thenReturn(0L);

        servicio.eliminar(2L);

        verify(categorias).delete(aseo);
    }

    @Test
    @DisplayName("El nombre de una categoría no se repite, sin importar mayúsculas")
    void nombreRepetido() {
        when(categorias.existsByNombreIgnoreCase("Aseo")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(new CategoriaSolicitud(" Aseo ", null)))
                .isInstanceOfSatisfying(RegistroDuplicadoException.class,
                        e -> assertThat(e.getCampo()).isEqualTo("nombre"));
        verify(categorias, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Al editar, el nombre puede ser el mismo de la propia categoría")
    void editarConElMismoNombre() {
        when(categorias.findById(2L)).thenReturn(Optional.of(aseo));
        when(categorias.existsByNombreIgnoreCaseAndIdNot("Aseo", 2L)).thenReturn(false);
        when(productos.countByCategoriaId(2L)).thenReturn(1L);

        CategoriaRespuesta editada = servicio.actualizar(2L, new CategoriaSolicitud("Aseo", "  Limpieza y aseo  "));

        assertThat(editada.descripcion()).isEqualTo("Limpieza y aseo");
        assertThat(editada.productos()).isEqualTo(1L);
    }

    @Test
    @DisplayName("El listado incluye cuántos productos tiene cada categoría")
    void listadoConConteo() {
        when(productos.contarPorCategoria()).thenReturn(List.<Object[]>of(new Object[] {2L, 4L}));
        when(categorias.buscar("", false)).thenReturn(List.of(aseo));

        List<CategoriaRespuesta> lista = servicio.listar(null, false, null);

        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).productos()).isEqualTo(4L);
    }
}
