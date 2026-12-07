package co.edu.unipacifico.logistica.usuarios.dominio;

import java.util.List;

/** Nombres de los roles del sistema, tal como se guardan en la tabla rol y viajan en el token. */
public final class Roles {

    public static final String ADMIN = "ROLE_ADMIN";
    public static final String COORDINADOR = "ROLE_COORDINADOR";
    public static final String AUXILIAR_BODEGA = "ROLE_AUXILIAR_BODEGA";
    public static final String TRANSPORTADOR = "ROLE_TRANSPORTADOR";
    /** Usuario recién registrado: todavía no tiene un rol de trabajo asignado por el administrador. */
    public static final String SIN_ROL = "ROLE_USER";

    /** Roles que el administrador puede asignar, en el orden en que se muestran. */
    public static final List<String> ASIGNABLES = List.of(ADMIN, COORDINADOR, AUXILIAR_BODEGA, TRANSPORTADOR);

    private Roles() {
    }
}
