package co.edu.unipacifico.logistica.despachos.servicio;

/** Pequeñas utilidades para limpiar lo que escribe el usuario antes de guardarlo. */
final class Normalizacion {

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
}
