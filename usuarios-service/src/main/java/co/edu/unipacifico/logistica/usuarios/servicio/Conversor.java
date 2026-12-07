package co.edu.unipacifico.logistica.usuarios.servicio;

import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioAdmin;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioBasico;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioResumen;
import java.time.LocalDateTime;

/** Convierte la entidad Usuario en los objetos que viajan por la API (nunca se expone la entidad ni el hash). */
final class Conversor {

    private Conversor() {
    }

    static UsuarioResumen resumen(Usuario u, LocalDateTime ultimoAcceso) {
        return new UsuarioResumen(u.getId(), u.getLogin(), u.nombreCompleto(), u.getEmail(),
                u.nombresDeRoles(), ultimoAcceso);
    }

    static UsuarioAdmin admin(Usuario u, LocalDateTime ahora) {
        return new UsuarioAdmin(u.getId(), u.getLogin(), u.nombreCompleto(), u.getEmail(), u.isEnabled(),
                u.nombresDeRoles(), u.getUltimoAcceso(), u.estaBloqueada(ahora));
    }

    static UsuarioBasico basico(Usuario u) {
        return new UsuarioBasico(u.getId(), u.getLogin(), u.nombreCompleto());
    }
}
