package co.edu.unipacifico.logistica.despachos.dominio;

/**
 * Estados por los que pasa un despacho. Es una MÁQUINA DE ESTADOS: solo se permiten estas transiciones.
 *
 * <pre>
 *                  dar salida                 entregar
 *   PENDIENTE ----------------> EN_RUTA ----------------> ENTREGADO
 *       |                          |
 *       | cancelar                 | registrar devolución
 *       v                          v
 *   CANCELADO                   DEVUELTO
 * </pre>
 *
 * ENTREGADO, DEVUELTO y CANCELADO son finales: de ahí no se sale. Un despacho que salió de la bodega ya no se puede
 * cancelar; si no llegó al cliente, se registra como devuelto y la mercancía vuelve al inventario.
 */
public enum EstadoDespacho {

    PENDIENTE("Pendiente"),
    EN_RUTA("En ruta"),
    ENTREGADO("Entregado"),
    DEVUELTO("Devuelto"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoDespacho(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Nombre para mostrar a las personas ("En ruta"). */
    public String etiqueta() {
        return etiqueta;
    }

    /** ¿Se permite pasar de este estado al destino? */
    public boolean puedePasarA(EstadoDespacho destino) {
        return switch (this) {
            case PENDIENTE -> destino == EN_RUTA || destino == CANCELADO;
            case EN_RUTA -> destino == ENTREGADO || destino == DEVUELTO;
            case ENTREGADO, DEVUELTO, CANCELADO -> false;
        };
    }

    /** Un estado final no admite más cambios. */
    public boolean esFinal() {
        return this == ENTREGADO || this == DEVUELTO || this == CANCELADO;
    }
}
