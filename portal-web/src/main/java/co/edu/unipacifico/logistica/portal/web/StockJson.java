package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Convierte las existencias en un texto JSON pequeño que la pantalla de salidas y transferencias lleva en un
 * atributo (data-stock). Con él, js/lineas.js muestra cuántas unidades hay disponibles de cada producto en la bodega
 * elegida y avisa si la cantidad pedida lo supera, sin llamar al servidor en cada tecla.
 *
 *   {"1":{"1":230,"2":150},"2":{"1":250}}      bodegaId -> { productoId -> unidades }
 *
 * Solo contiene números, por eso se arma a mano sin escapar nada. Es una ayuda visual: la regla real
 * (no vender lo que no hay) la aplica inventario-service con bloqueo de filas.
 */
final class StockJson {

    private StockJson() {
    }

    static String de(List<ExistenciaDto> existencias) {
        Map<Long, Map<Long, Integer>> porBodega = new TreeMap<>();
        for (ExistenciaDto e : existencias) {
            porBodega.computeIfAbsent(e.bodegaId(), id -> new TreeMap<>()).merge(e.productoId(), e.cantidad(), Integer::sum);
        }
        StringBuilder json = new StringBuilder("{");
        boolean primeraBodega = true;
        for (Map.Entry<Long, Map<Long, Integer>> bodega : porBodega.entrySet()) {
            if (!primeraBodega) {
                json.append(',');
            }
            primeraBodega = false;
            json.append('"').append(bodega.getKey()).append("\":{");
            boolean primerProducto = true;
            for (Map.Entry<Long, Integer> producto : bodega.getValue().entrySet()) {
                if (!primerProducto) {
                    json.append(',');
                }
                primerProducto = false;
                json.append('"').append(producto.getKey()).append("\":").append(producto.getValue());
            }
            json.append('}');
        }
        return json.append('}').toString();
    }
}
