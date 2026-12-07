package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import java.util.List;

/** Pequeñas utilidades para limpiar lo que escribe el usuario antes de guardarlo o buscarlo. */
final class Normalizacion {

    /** Máximo de ids por consulta (?ids=1,2,3). Evita listas gigantes en una sola petición. */
    static final int MAX_IDS = 200;

    private Normalizacion() {
    }

    /** Quita espacios de los extremos; un texto vacío se guarda como null. */
    static String limpiar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    /** Texto de búsqueda: sin espacios en los extremos; si no hay, "" (que coincide con todo). */
    static String filtro(String filtro) {
        return filtro == null ? "" : filtro.trim();
    }

    /** true si la consulta pide registros concretos por id. Rechaza listas demasiado largas. */
    static boolean hayIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        if (ids.size() > MAX_IDS) {
            throw new ReglaNegocioException("ids",
                    "Se pueden consultar como máximo " + MAX_IDS + " registros por petición.");
        }
        return true;
    }

    /** Un parámetro de texto vacío significa "sin filtro". */
    static String vacioANull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
