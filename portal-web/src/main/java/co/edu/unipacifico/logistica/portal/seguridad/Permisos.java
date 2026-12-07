package co.edu.unipacifico.logistica.portal.seguridad;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Qué puede hacer el usuario con sesión. Las vistas lo usan para mostrar u ocultar menús y botones.
 *
 * La protección real está en dos lugares: SeguridadPortalConfig (rutas del portal) y la API de cada
 * microservicio (que revisa el rol dentro del token). Esto solo evita mostrar opciones que el usuario no puede usar.
 */
public class Permisos {

    private final boolean admin;
    private final boolean coordinador;
    private final boolean auxiliar;
    private final boolean transportador;

    public Permisos(Collection<String> roles) {
        this.admin = roles.contains(Roles.ADMIN);
        this.coordinador = roles.contains(Roles.COORDINADOR);
        this.auxiliar = roles.contains(Roles.AUXILIAR_BODEGA);
        this.transportador = roles.contains(Roles.TRANSPORTADOR);
    }

    /** Los permisos de quien tiene la sesión abierta (sin permisos de ningún tipo si no hay sesión). */
    public static Permisos de(Authentication autenticacion) {
        return new Permisos(autenticacion == null ? List.of()
                : autenticacion.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }

    public boolean isAdmin() { return admin; }
    public boolean isCoordinador() { return coordinador; }
    public boolean isAuxiliar() { return auxiliar; }
    public boolean isTransportador() { return transportador; }

    /** Crear, editar y eliminar catálogos. */
    public boolean isEditarCatalogos() { return admin || coordinador; }
    /** Consultar catálogos y trabajar en bodega: entradas, salidas, transferencias, inventario y reportes. */
    public boolean isBodega() { return admin || coordinador || auxiliar; }
    /** Anular entradas y salidas. */
    public boolean isAnular() { return admin || coordinador; }
    /** Crear, asignar y cancelar despachos. */
    public boolean isGestionDespachos() { return admin || coordinador; }
    /** Poner un despacho en ruta (sale de la bodega). */
    public boolean isDespachar() { return admin || coordinador || auxiliar; }
    /** Registrar entrega o devolución. */
    public boolean isEntregar() { return admin || coordinador || transportador; }
    /** Ver el módulo de despachos. */
    public boolean isVerDespachos() { return isBodega() || transportador; }
    /** Solo ve sus propios despachos. */
    public boolean isSoloTransportador() { return transportador && !isBodega(); }
    /** Cuenta registrada pero sin rol de trabajo asignado todavía. */
    public boolean isSinRol() { return !isBodega() && !transportador; }
}
