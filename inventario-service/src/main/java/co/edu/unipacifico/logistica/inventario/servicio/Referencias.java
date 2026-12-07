package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.BodegaRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaDeProducto;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Comprobaciones previas que comparten todos los documentos: ¿la bodega existe y está activa?, ¿los productos
 * existen en el catálogo y están activos?
 *
 * Los productos viven en OTRO servicio (catalogo-service), así que esa consulta es una llamada HTTP. Por eso los
 * documentos la hacen ANTES de abrir su transacción: no tiene sentido tener bloqueada una conexión de la base de
 * datos mientras se espera una respuesta de red.
 */
@Component
class Referencias {

    private final BodegaRepository bodegas;
    private final CatalogoCliente catalogo;

    Referencias(BodegaRepository bodegas, CatalogoCliente catalogo) {
        this.bodegas = bodegas;
        this.catalogo = catalogo;
    }

    /** La bodega indicada, que debe existir y estar activa. "campo" es el campo del formulario al que apunta el error. */
    Bodega bodegaActiva(Long id, String campo) {
        return bodegas.findById(id)
                .filter(Bodega::isActivo)
                .orElseThrow(() -> new ReglaNegocioException(campo, "La bodega no existe o está inactiva"));
    }

    /**
     * Consulta el catálogo UNA vez por todos los productos de las líneas y exige que cada uno exista y esté activo.
     * El error dice el número de la fila (1, 2, 3...) para que el usuario sepa cuál corregir.
     *
     * @return los productos encontrados, indexados por id
     */
    Map<Long, ProductoCatalogo> productosActivos(List<? extends LineaDeProducto> lineas) {
        Set<Long> ids = lineas.stream().map(LineaDeProducto::productoId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, ProductoCatalogo> encontrados = catalogo.productos(ids);
        for (int i = 0; i < lineas.size(); i++) {
            ProductoCatalogo producto = encontrados.get(lineas.get(i).productoId());
            if (producto == null || !producto.activo()) {
                throw new ReglaNegocioException("lineas[" + i + "].productoId",
                        "El producto de la fila " + (i + 1) + " no existe o está inactivo");
            }
        }
        return encontrados;
    }

    /** Lo mismo, pero sin exigir que estén activos: para operaciones sobre despachos que ya existen. */
    Map<Long, ProductoCatalogo> productosExistentes(List<? extends LineaDeProducto> lineas) {
        Set<Long> ids = lineas.stream().map(LineaDeProducto::productoId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, ProductoCatalogo> encontrados = catalogo.productos(ids);
        for (int i = 0; i < lineas.size(); i++) {
            if (!encontrados.containsKey(lineas.get(i).productoId())) {
                throw new ReglaNegocioException("lineas[" + i + "].productoId",
                        "El producto de la fila " + (i + 1) + " no existe");
            }
        }
        return encontrados;
    }
}
