package co.edu.unipacifico.logistica.inventario.web.dto;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;

/**
 * Stock TOTAL de un producto (sumando todas las bodegas) comparado con su mínimo y su máximo del catálogo.
 *
 *   nivel             BAJO si no alcanza el mínimo (hay que comprar), EXCESO si supera el máximo, NORMAL en otro caso
 *   sugeridoComprar   unidades para volver al máximo cuando el nivel es BAJO; 0 en los demás casos
 */
public record ResumenStockRespuesta(
        Long productoId,
        String codigo,
        String nombre,
        String unidadMedida,
        int total,
        int stockMinimo,
        int stockMaximo,
        String nivel,
        int sugeridoComprar) {

    public static final String BAJO = "BAJO";
    public static final String NORMAL = "NORMAL";
    public static final String EXCESO = "EXCESO";

    public static ResumenStockRespuesta de(ProductoCatalogo p, int total) {
        String nivel = nivel(total, p.stockMinimo(), p.stockMaximo());
        int sugerido = BAJO.equals(nivel) ? Math.max(p.stockMaximo() - total, p.stockMinimo() - total) : 0;
        return new ResumenStockRespuesta(p.id(), p.codigo(), p.nombre(), p.unidadMedida(), total, p.stockMinimo(),
                p.stockMaximo(), nivel, sugerido);
    }

    static String nivel(int total, int minimo, int maximo) {
        if (total < minimo) {
            return BAJO;
        }
        if (maximo > 0 && total > maximo) {
            return EXCESO;
        }
        return NORMAL;
    }
}
