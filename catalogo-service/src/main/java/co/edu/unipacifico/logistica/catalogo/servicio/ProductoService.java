package co.edu.unipacifico.logistica.catalogo.servicio;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import co.edu.unipacifico.logistica.catalogo.dominio.Producto;
import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.catalogo.repositorio.CategoriaRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProductoRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoSolicitud;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de los productos:
 *  - el código (SKU) no se repite, sin distinguir mayúsculas; se guarda en mayúsculas
 *  - el stock máximo no puede ser menor que el mínimo
 *  - la categoría debe existir y estar activa (una categoría desactivada ya no recibe productos nuevos)
 *  - un producto no se elimina nunca: otros servicios guardan su id. Se desactiva.
 */
@Service
public class ProductoService {

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;

    public ProductoService(ProductoRepository productos, CategoriaRepository categorias) {
        this.productos = productos;
        this.categorias = categorias;
    }

    /**
     * Lista productos. Si llegan ids, devuelve solo esos (aunque estén inactivos: un movimiento antiguo
     * sigue necesitando el nombre del producto). Si no, aplica texto, categoría y estado.
     */
    @Transactional(readOnly = true)
    public List<ProductoRespuesta> listar(String filtro, Long categoriaId, boolean soloActivos, List<Long> ids) {
        List<Producto> lista = Normalizacion.hayIds(ids)
                ? productos.buscarPorIds(ids)
                : productos.buscar(Normalizacion.filtro(filtro), categoriaId, soloActivos);
        return lista.stream().map(ProductoRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public ProductoRespuesta obtener(Long id) {
        return ProductoRespuesta.de(buscar(id));
    }

    @Transactional
    public ProductoRespuesta crear(ProductoSolicitud s) {
        String codigo = normalizarCodigo(s.codigo());
        if (productos.existsByCodigoIgnoreCase(codigo)) {
            throw new RegistroDuplicadoException("codigo", "Ya existe un producto con ese código");
        }
        validarStock(s);
        Categoria categoria = categoriaAsignable(s.categoriaId(), null);

        Producto nuevo = new Producto(codigo, s.nombre().trim(), Normalizacion.limpiar(s.descripcion()), categoria,
                normalizarUnidad(s.unidadMedida()), s.precioCompra(), s.precioVenta(),
                s.stockMinimo(), s.stockMaximo());
        // saveAndFlush envía el INSERT ya: así la respuesta incluye las fechas que pone la base/entidad.
        return ProductoRespuesta.de(productos.saveAndFlush(nuevo));
    }

    @Transactional
    public ProductoRespuesta actualizar(Long id, ProductoSolicitud s) {
        Producto producto = buscar(id);
        String codigo = normalizarCodigo(s.codigo());
        if (productos.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
            throw new RegistroDuplicadoException("codigo", "Ya existe un producto con ese código");
        }
        validarStock(s);
        Categoria categoria = categoriaAsignable(s.categoriaId(), producto.getCategoria());

        producto.actualizar(codigo, s.nombre().trim(), Normalizacion.limpiar(s.descripcion()), categoria,
                normalizarUnidad(s.unidadMedida()), s.precioCompra(), s.precioVenta(),
                s.stockMinimo(), s.stockMaximo());
        return ProductoRespuesta.de(productos.saveAndFlush(producto));
    }

    /** Activar o desactivar. Repetir el mismo estado no cambia nada (la operación es idempotente). */
    @Transactional
    public ProductoRespuesta cambiarEstado(Long id, boolean activo) {
        Producto producto = buscar(id);
        producto.cambiarEstado(activo);
        return ProductoRespuesta.de(productos.saveAndFlush(producto));
    }

    // ------------------------------------------------------------------ reglas internas

    private Producto buscar(Long id) {
        return productos.buscarConCategoria(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto solicitado no existe"));
    }

    private static String normalizarCodigo(String codigo) {
        return codigo.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizarUnidad(String unidad) {
        return unidad.trim().toUpperCase(Locale.ROOT);
    }

    private static void validarStock(ProductoSolicitud s) {
        if (s.stockMaximo() < s.stockMinimo()) {
            throw new ReglaNegocioException("stockMaximo", "El stock máximo no puede ser menor que el stock mínimo");
        }
    }

    /**
     * La categoría debe existir y estar activa. Al editar se permite conservar la categoría que el producto
     * ya tenía aunque se haya desactivado después (si no, no se podría corregir ni el nombre).
     */
    private Categoria categoriaAsignable(Long categoriaId, Categoria actual) {
        Categoria categoria = categorias.findById(categoriaId)
                .orElseThrow(() -> new ReglaNegocioException("categoriaId", "La categoría seleccionada no existe"));
        boolean esLaActual = actual != null && actual.getId().equals(categoria.getId());
        if (!categoria.isActivo() && !esLaActual) {
            throw new ReglaNegocioException("categoriaId", "La categoría seleccionada está desactivada");
        }
        return categoria;
    }
}
