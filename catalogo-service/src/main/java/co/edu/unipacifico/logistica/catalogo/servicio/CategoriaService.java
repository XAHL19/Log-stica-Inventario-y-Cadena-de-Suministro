package co.edu.unipacifico.logistica.catalogo.servicio;

import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.catalogo.repositorio.CategoriaRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProductoRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaSolicitud;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de las categorías:
 *  - el nombre no se repite (sin distinguir mayúsculas)
 *  - una categoría con productos no se elimina (se desactiva)
 */
@Service
public class CategoriaService {

    private final CategoriaRepository categorias;
    private final ProductoRepository productos;

    public CategoriaService(CategoriaRepository categorias, ProductoRepository productos) {
        this.categorias = categorias;
        this.productos = productos;
    }

    /**
     * Lista categorías. Si llegan ids, devuelve solo esas (sin filtrar por estado);
     * si no, aplica el texto de búsqueda y, opcionalmente, deja solo las activas.
     */
    @Transactional(readOnly = true)
    public List<CategoriaRespuesta> listar(String filtro, boolean soloActivos, List<Long> ids) {
        Map<Long, Long> cantidades = productosPorCategoria();
        List<Categoria> lista = Normalizacion.hayIds(ids)
                ? categorias.findByIdInOrderByNombre(ids)
                : categorias.buscar(Normalizacion.filtro(filtro), soloActivos);
        return lista.stream()
                .map(c -> CategoriaRespuesta.de(c, cantidades.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaRespuesta obtener(Long id) {
        return CategoriaRespuesta.de(buscar(id), productos.countByCategoriaId(id));
    }

    @Transactional
    public CategoriaRespuesta crear(CategoriaSolicitud solicitud) {
        String nombre = solicitud.nombre().trim();
        if (categorias.existsByNombreIgnoreCase(nombre)) {
            throw new RegistroDuplicadoException("nombre", "Ya existe una categoría con ese nombre");
        }
        Categoria creada = categorias.saveAndFlush(new Categoria(nombre, Normalizacion.limpiar(solicitud.descripcion())));
        return CategoriaRespuesta.de(creada, 0);
    }

    @Transactional
    public CategoriaRespuesta actualizar(Long id, CategoriaSolicitud solicitud) {
        Categoria categoria = buscar(id);
        String nombre = solicitud.nombre().trim();
        if (categorias.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new RegistroDuplicadoException("nombre", "Ya existe una categoría con ese nombre");
        }
        categoria.actualizar(nombre, Normalizacion.limpiar(solicitud.descripcion()));
        categorias.saveAndFlush(categoria);
        return CategoriaRespuesta.de(categoria, productos.countByCategoriaId(id));
    }

    /** Activar o desactivar. Repetir el mismo estado no cambia nada (la operación es idempotente). */
    @Transactional
    public CategoriaRespuesta cambiarEstado(Long id, boolean activo) {
        Categoria categoria = buscar(id);
        categoria.cambiarEstado(activo);
        categorias.saveAndFlush(categoria);
        return CategoriaRespuesta.de(categoria, productos.countByCategoriaId(id));
    }

    /** Elimina una categoría que no tiene productos. */
    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscar(id);
        long cantidad = productos.countByCategoriaId(id);
        if (cantidad > 0) {
            throw new ReglaNegocioException("La categoría tiene " + cantidad
                    + (cantidad == 1 ? " producto" : " productos") + ". Desactívela en lugar de eliminarla.");
        }
        categorias.delete(categoria);
    }

    private Categoria buscar(Long id) {
        return categorias.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría solicitada no existe"));
    }

    /** Mapa categoriaId -> cantidad de productos, calculado en una sola consulta. */
    private Map<Long, Long> productosPorCategoria() {
        Map<Long, Long> cantidades = new HashMap<>();
        for (Object[] fila : productos.contarPorCategoria()) {
            cantidades.put(((Number) fila[0]).longValue(), ((Number) fila[1]).longValue());
        }
        return cantidades;
    }
}
