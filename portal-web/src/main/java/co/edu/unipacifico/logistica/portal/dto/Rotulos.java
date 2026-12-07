package co.edu.unipacifico.logistica.portal.dto;

import java.util.Map;

/**
 * Textos con los que se muestran al usuario los códigos que manda el servicio de inventario
 * (por ejemplo CONSUMO_INTERNO se ve como "Consumo interno"). Un solo lugar para toda la aplicación.
 */
public final class Rotulos {

    private static final Map<String, String> CONCEPTOS = Map.ofEntries(
            Map.entry("ENTRADA_PROVEEDOR", "Entrada de proveedor"),
            Map.entry("TRANSFERENCIA", "Transferencia"),
            Map.entry("DESPACHO", "Despacho"),
            Map.entry("DEVOLUCION", "Devolución"),
            Map.entry("ANULACION", "Anulación"),
            Map.entry("VENTA", "Venta"),
            Map.entry("MERMA", "Merma"),
            Map.entry("AJUSTE", "Ajuste"),
            Map.entry("CONSUMO_INTERNO", "Consumo interno"));

    private Rotulos() {
    }

    /** Nombre legible de un concepto de movimiento o de un tipo de salida; si no se conoce, el mismo código. */
    public static String concepto(String codigo) {
        return codigo == null ? "" : CONCEPTOS.getOrDefault(codigo, codigo);
    }
}
