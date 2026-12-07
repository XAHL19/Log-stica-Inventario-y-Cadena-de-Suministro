package co.edu.unipacifico.logistica.usuarios.servicio;

import co.edu.unipacifico.logistica.usuarios.dominio.Rol;
import co.edu.unipacifico.logistica.usuarios.dominio.Roles;
import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import co.edu.unipacifico.logistica.usuarios.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.usuarios.repositorio.RolRepository;
import co.edu.unipacifico.logistica.usuarios.repositorio.UsuarioRepository;
import co.edu.unipacifico.logistica.usuarios.web.dto.RegistroSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioResumen;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registro público de cuentas nuevas. */
@Service
public class RegistroService {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder codificador;

    public RegistroService(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.codificador = codificador;
    }

    /**
     * El formulario público nunca elige privilegios. Si el sistema todavía no tiene administrador,
     * el primer usuario registrado lo es; los demás quedan sin rol de trabajo (ROLE_USER) hasta que
     * el administrador les asigne uno desde el módulo Usuarios.
     */
    @Transactional
    public UsuarioResumen registrar(RegistroSolicitud solicitud) {
        String login = solicitud.login().trim();
        String email = solicitud.email().trim().toLowerCase();

        if (usuarios.existsByLogin(login)) {
            throw new RegistroDuplicadoException("login", "El login ya está registrado");
        }
        if (usuarios.existsByEmail(email)) {
            throw new RegistroDuplicadoException("email", "El correo ya está registrado");
        }

        String nombreRol = usuarios.existeConRol(Roles.ADMIN) ? Roles.SIN_ROL : Roles.ADMIN;
        Rol rol = roles.findByNombre(nombreRol).orElseThrow(() -> new IllegalStateException(
                "Los roles no están cargados. Ejecute sql/usuarios/01_esquema.sql"));

        Usuario usuario = new Usuario(login, texto(solicitud.nombre()), texto(solicitud.apellido()), email,
                codificador.encode(solicitud.password()));
        usuario.getRoles().add(rol);
        return Conversor.resumen(usuarios.save(usuario), null);
    }

    /** Un nombre en blanco se guarda como nulo. */
    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
