package co.edu.unipacifico.logistica.usuarios.servicio;

import co.edu.unipacifico.logistica.usuarios.config.PropiedadesSeguridad;
import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import co.edu.unipacifico.logistica.usuarios.excepcion.CredencialesInvalidasException;
import co.edu.unipacifico.logistica.usuarios.excepcion.CuentaBloqueadaException;
import co.edu.unipacifico.logistica.usuarios.excepcion.CuentaDeshabilitadaException;
import co.edu.unipacifico.logistica.usuarios.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.usuarios.repositorio.UsuarioRepository;
import co.edu.unipacifico.logistica.usuarios.web.dto.LoginSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.RespuestaLogin;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioResumen;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inicio de sesión con protección contra adivinar claves.
 *
 * Orden de las comprobaciones (importa):
 *  1. ¿Existe el usuario? Si no, se responde "usuario o contraseña incorrectos" (igual que si la clave fallara).
 *  2. ¿Está bloqueada? Se rechaza aunque la clave sea correcta, hasta que pase el tiempo de bloqueo.
 *  3. ¿La clave coincide? Si no, se cuenta el fallo; al llegar al máximo se bloquea la cuenta.
 *  4. ¿Está activa? Solo se revela que está desactivada a quien ya demostró conocer la clave.
 *  5. Todo bien: se borran los fallos, se anota el acceso y se emite el token.
 */
@Service
public class AutenticacionService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final EmisorTokens emisor;
    private final PropiedadesSeguridad propiedades;
    private final Clock reloj;

    /**
     * Hash de una clave que no pertenece a nadie. Cuando el login no existe también se hace una
     * comparación BCrypt contra él, para que la respuesta tarde igual y no se pueda adivinar,
     * midiendo el tiempo, qué logins existen.
     */
    private final String hashDeRelleno;

    public AutenticacionService(UsuarioRepository usuarios, PasswordEncoder codificador, EmisorTokens emisor,
                                PropiedadesSeguridad propiedades, Clock reloj) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.emisor = emisor;
        this.propiedades = propiedades;
        this.reloj = reloj;
        this.hashDeRelleno = codificador.encode("clave-que-no-pertenece-a-nadie");
    }

    /**
     * Los fallos de clave SÍ deben quedar guardados (el contador y el bloqueo), aunque la operación
     * termine lanzando una excepción; por eso estas dos no provocan rollback.
     */
    @Transactional(noRollbackFor = {CredencialesInvalidasException.class, CuentaBloqueadaException.class})
    public RespuestaLogin iniciarSesion(LoginSolicitud solicitud) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        Usuario usuario = usuarios.findByLogin(solicitud.login().trim()).orElse(null);

        if (usuario == null) {
            codificador.matches(solicitud.password(), hashDeRelleno);
            throw new CredencialesInvalidasException(null);
        }
        if (usuario.estaBloqueada(ahora)) {
            throw new CuentaBloqueadaException(minutosHasta(usuario.getBloqueadoHasta(), ahora));
        }
        if (!codificador.matches(solicitud.password(), usuario.getPassword())) {
            throw registrarFallo(usuario, ahora);
        }
        if (!usuario.isEnabled()) {
            throw new CuentaDeshabilitadaException();
        }

        LocalDateTime accesoAnterior = usuario.getUltimoAcceso();
        usuario.registrarAccesoExitoso(ahora);
        usuarios.save(usuario);

        EmisorTokens.TokenEmitido token = emisor.emitir(usuario, Instant.now(reloj));
        return new RespuestaLogin(token.valor(), "Bearer", token.expiraEn(),
                Conversor.resumen(usuario, accesoAnterior));
    }

    /** Datos del usuario que presenta el token (GET /api/usuarios/yo). */
    @Transactional(readOnly = true)
    public UsuarioResumen perfil(String login) {
        Usuario usuario = usuarios.findByLogin(login)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario del token ya no existe"));
        return Conversor.resumen(usuario, usuario.getUltimoAcceso());
    }

    /** Cuenta el fallo y devuelve la excepción que corresponde: bloqueo o "te quedan N intentos". */
    private RuntimeException registrarFallo(Usuario usuario, LocalDateTime ahora) {
        boolean quedoBloqueada = usuario.registrarFallo(
                propiedades.maxIntentos(), propiedades.duracionBloqueo(), ahora);
        usuarios.save(usuario);
        if (quedoBloqueada) {
            return new CuentaBloqueadaException(minutosHasta(usuario.getBloqueadoHasta(), ahora));
        }
        return new CredencialesInvalidasException(propiedades.maxIntentos() - usuario.getIntentosFallidos());
    }

    /** Minutos que faltan para el desbloqueo, redondeados hacia arriba (nunca menos de 1). */
    private static long minutosHasta(LocalDateTime hasta, LocalDateTime ahora) {
        long segundos = Duration.between(ahora, hasta).toSeconds();
        return Math.max(1, (segundos + 59) / 60);
    }
}
