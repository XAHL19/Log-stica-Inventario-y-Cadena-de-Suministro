package co.edu.unipacifico.logistica.usuarios.servicio;

import co.edu.unipacifico.logistica.usuarios.dominio.Rol;
import co.edu.unipacifico.logistica.usuarios.dominio.Roles;
import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import co.edu.unipacifico.logistica.usuarios.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.usuarios.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.usuarios.repositorio.RolRepository;
import co.edu.unipacifico.logistica.usuarios.repositorio.UsuarioRepository;
import co.edu.unipacifico.logistica.usuarios.web.dto.ActualizarUsuarioSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioAdmin;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioBasico;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administración de cuentas: asignar roles, activar o desactivar, desbloquear y listar transportadores. */
@Service
public class UsuarioAdminService {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final Clock reloj;

    public UsuarioAdminService(UsuarioRepository usuarios, RolRepository roles, Clock reloj) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<UsuarioAdmin> listar() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return usuarios.findAllByOrderByLoginAsc().stream().map(u -> Conversor.admin(u, ahora)).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioAdmin buscar(Long id) {
        return Conversor.admin(obtener(id), LocalDateTime.now(reloj));
    }

    /**
     * Reemplaza los roles y el estado de una cuenta.
     *
     * Reglas:
     *  - Solo se aceptan los roles asignables (administrador, coordinador, auxiliar, transportador).
     *  - Un administrador no puede quitarse a sí mismo el rol ni desactivarse: el sistema no puede
     *    quedarse sin administrador.
     *  - Una cuenta sin ningún rol queda como ROLE_USER (registrada, pero sin permisos de trabajo).
     *
     * Los tokens ya emitidos siguen valiendo hasta su vencimiento: los cambios se notan por completo
     * en el próximo inicio de sesión.
     */
    @Transactional
    public UsuarioAdmin actualizar(Long id, ActualizarUsuarioSolicitud solicitud, String loginActual) {
        Usuario usuario = obtener(id);
        Set<String> elegidos = new LinkedHashSet<>(solicitud.roles());
        boolean activa = solicitud.enabled();

        elegidos.stream().filter(r -> !Roles.ASIGNABLES.contains(r)).findFirst().ifPresent(r -> {
            throw new ReglaNegocioException("roles", "El rol " + r + " no se puede asignar");
        });
        if (usuario.getLogin().equals(loginActual) && (!elegidos.contains(Roles.ADMIN) || !activa)) {
            throw new ReglaNegocioException(
                    "No puede quitarse el rol de administrador ni desactivar su propia cuenta.");
        }
        if (elegidos.isEmpty()) {
            elegidos.add(Roles.SIN_ROL);
        }

        usuario.getRoles().clear();
        for (String nombre : elegidos) {
            Rol rol = roles.findByNombre(nombre)
                    .orElseThrow(() -> new ReglaNegocioException("El rol " + nombre + " no existe en la base"));
            usuario.getRoles().add(rol);
        }
        usuario.setEnabled(activa);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        usuario.setFechaModificacion(ahora);
        return Conversor.admin(usuario, ahora);
    }

    /** Levanta el bloqueo por intentos fallidos sin esperar a que venza. */
    @Transactional
    public UsuarioAdmin desbloquear(Long id) {
        Usuario usuario = obtener(id);
        usuario.desbloquear();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        usuario.setFechaModificacion(ahora);
        return Conversor.admin(usuario, ahora);
    }

    /** Usuarios activos con rol Transportador: se ofrecen al crear un despacho. */
    @Transactional(readOnly = true)
    public List<UsuarioBasico> transportadores() {
        return usuarios.findActivosConRol(Roles.TRANSPORTADOR).stream().map(Conversor::basico).toList();
    }

    /**
     * Un transportador concreto. Responde 404 si no existe, está desactivado o no tiene el rol:
     * despachos-service usa esta consulta para validar antes de asignar un despacho.
     */
    @Transactional(readOnly = true)
    public UsuarioBasico transportador(Long id) {
        Usuario usuario = obtener(id);
        if (!usuario.isEnabled() || !usuario.tieneRol(Roles.TRANSPORTADOR)) {
            throw new RecursoNoEncontradoException("No hay un transportador activo con id " + id);
        }
        return Conversor.basico(usuario);
    }

    private Usuario obtener(Long id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario solicitado no existe"));
    }
}
