package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Stock total de un producto (todas las bodegas) frente a su mínimo y máximo (GET /api/existencias/resumen).
 * nivel: BAJO (hay que comprar), NORMAL o EXCESO.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResumenStockDto(
        Long productoId,
        String codigo,
        String nombre,
        String unidadMedida,
        int total,
        int stockMinimo,
        int stockMaximo,
        String nivel,
        int sugeridoComprar) {

    public boolean bajo() {
        return "BAJO".equals(nivel);
    }

    /** Qué tan lleno está respecto al máximo, de 0 a 100 (para la barra de nivel). */
    public int porcentaje() {
        if (stockMaximo <= 0) {
            return total > 0 ? 100 : 0;
        }
        return (int) Math.min(100, Math.round(100.0 * total / stockMaximo));
    }

    /** Qué tan cerca está del mínimo, de 0 a 100: 100 es "justo en el mínimo". Sirve para ordenar lo más urgente. */
    public int porcentajeDelMinimo() {
        if (stockMinimo <= 0) {
            return total > 0 ? 100 : 0;
        }
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * total / stockMinimo)));
    }
}
