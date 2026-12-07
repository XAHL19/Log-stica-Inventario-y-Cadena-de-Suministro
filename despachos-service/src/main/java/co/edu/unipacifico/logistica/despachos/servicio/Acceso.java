package co.edu.unipacifico.logistica.despachos.servicio;

import co.edu.unipacifico.logistica.despachos.config.Roles;
import java.util.Collection;

/**
 * Quién pregunta o actúa, según su token. Algunas reglas dependen de la persona y no solo de la ruta:
 * un transportador únicamente ve y maneja los despachos que le asignaron a él.
 *
 * @param usuario      login del token
 * @param soloPropios  true si es transportador y no tiene un rol de oficina (administrador, coordinador, auxiliar)
 */
public record Acceso(String usuario, boolean soloPropios) {

    public static Acceso de(String usuario, Collection<String> roles) {
        boolean transportador = roles.contains(Roles.TRANSPORTADOR);
        boolean oficina = roles.contains(Roles.ADMIN) || roles.contains(Roles.COORDINADOR)
                || roles.contains(Roles.AUXILIAR_BODEGA);
        return new Acceso(usuario, transportador && !oficina);
    }
}
