package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.Rotulos;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Listas para los selectores de filtro de inventario, kardex y reportes.
 *
 * Se arman con las propias existencias (que ya trae inventario-service con los nombres de producto y de bodega)
 * en lugar de consultar el catálogo: así estas pantallas siguen funcionando aunque el catálogo no responda.
 */
final class OpcionesDeFiltro {

    /** Una opción de un selector: el valor que se envía y el texto que se ve. */
    record Opcion(Long id, String texto) {
    }

    private OpcionesDeFiltro() {
    }

    /** Bodegas que tienen o han tenido existencias, por nombre. */
    static List<Opcion> bodegas(List<ExistenciaDto> existencias) {
        Map<Long, String> unicas = new LinkedHashMap<>();
        existencias.forEach(e -> unicas.putIfAbsent(e.bodegaId(), e.bodegaNombre()));
        return ordenadas(unicas);
    }

    /** Productos que tienen o han tenido existencias, por nombre, con su código delante. */
    static List<Opcion> productos(List<ExistenciaDto> existencias) {
        Map<Long, String> unicos = new LinkedHashMap<>();
        existencias.forEach(e -> unicos.putIfAbsent(e.productoId(), e.productoCodigo() + " · " + e.productoNombre()));
        return ordenadas(unicos);
    }

    /** Conceptos de movimiento que puede filtrar el kardex, con su nombre legible. */
    static Map<String, String> conceptos() {
        Map<String, String> conceptos = new LinkedHashMap<>();
        for (String codigo : List.of("ENTRADA_PROVEEDOR", "TRANSFERENCIA", "DESPACHO", "DEVOLUCION", "ANULACION",
                "VENTA", "MERMA", "AJUSTE", "CONSUMO_INTERNO")) {
            conceptos.put(codigo, Rotulos.concepto(codigo));
        }
        return conceptos;
    }

    private static List<Opcion> ordenadas(Map<Long, String> valores) {
        return valores.entrySet().stream()
                .map(e -> new Opcion(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(Opcion::texto, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
