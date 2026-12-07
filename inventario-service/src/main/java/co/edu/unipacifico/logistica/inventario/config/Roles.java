package co.edu.unipacifico.logistica.inventario.config;

/**
 * Nombres de los roles tal como vienen en el claim "roles" del token (los define usuarios-service).
 * Se repiten aquí como constantes para no escribir cadenas sueltas en las reglas de seguridad.
 */
public final class Roles {

    public static final String ADMIN = "ROLE_ADMIN";
    public static final String COORDINADOR = "ROLE_COORDINADOR";
    public static final String AUXILIAR_BODEGA = "ROLE_AUXILIAR_BODEGA";
    public static final String TRANSPORTADOR = "ROLE_TRANSPORTADOR";

    private Roles() {
    }
}
