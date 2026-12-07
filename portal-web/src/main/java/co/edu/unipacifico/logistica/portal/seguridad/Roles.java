package co.edu.unipacifico.logistica.portal.seguridad;

import java.util.List;

/** Nombres de los roles (los mismos que guarda usuarios-service y viajan en el token). */
public final class Roles {

    public static final String ADMIN = "ROLE_ADMIN";
    public static final String COORDINADOR = "ROLE_COORDINADOR";
    public static final String AUXILIAR_BODEGA = "ROLE_AUXILIAR_BODEGA";
    public static final String TRANSPORTADOR = "ROLE_TRANSPORTADOR";
    /** Usuario registrado que todavía no tiene un rol asignado por el administrador. */
    public static final String SIN_ROL = "ROLE_USER";

    /** Roles que el administrador puede asignar, en el orden en que se muestran. */
    public static final List<String> ASIGNABLES = List.of(ADMIN, COORDINADOR, AUXILIAR_BODEGA, TRANSPORTADOR);

    private Roles() {
    }

    /** Nombre legible para las vistas. */
    public static String etiqueta(String rol) {
        return switch (rol) {
            case ADMIN -> "Administrador";
            case COORDINADOR -> "Coordinador logístico";
            case AUXILIAR_BODEGA -> "Auxiliar de bodega";
            case TRANSPORTADOR -> "Transportador";
            case SIN_ROL -> "Sin rol asignado";
            default -> rol;
        };
    }
}
