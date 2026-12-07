package co.edu.unipacifico.logistica.portal.seguridad;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.RespuestaLogin;
import co.edu.unipacifico.logistica.portal.dto.UsuarioResumen;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Valida el inicio de sesión del formulario preguntándole a usuarios-service.
 *
 * El portal no tiene tabla de usuarios ni compara claves: envía login y contraseña a
 * POST /api/auth/login del servicio de usuarios. Si es correcto, recibe un token JWT y los datos del usuario,
 * y con ellos arma la sesión. Cada tipo de fallo del servicio se traduce a la excepción de Spring Security
 * que corresponde, y ManejadorFalloLogin la convierte en el mensaje que ve el usuario.
 */
@Component
public class ProveedorAutenticacionApi implements AuthenticationProvider {

    private static final Logger log = LoggerFactory.getLogger(ProveedorAutenticacionApi.class);

    private final UsuariosCliente usuarios;

    public ProveedorAutenticacionApi(UsuariosCliente usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Authentication authenticate(Authentication solicitud) throws AuthenticationException {
        String login = solicitud.getName();
        String clave = solicitud.getCredentials() == null ? "" : solicitud.getCredentials().toString();
        if (login == null || login.isBlank() || clave.isEmpty()) {
            throw new BadCredentialsException("Escriba su usuario y su contraseña.");
        }

        RespuestaLogin respuesta;
        try {
            respuesta = usuarios.iniciarSesion(login.trim(), clave);
        }
        catch (ApiException e) {
            throw traducir(e);
        }
        catch (ServicioNoDisponibleException e) {
            log.warn("Inicio de sesión imposible: {}", e.getMessage());
            throw new AuthenticationServiceException(
                    "No pudimos verificar sus datos en este momento. Espere unos segundos e intente de nuevo.", e);
        }

        UsuarioResumen datos = respuesta.usuario();
        UsuarioPortal principal = new UsuarioPortal(datos.id(), datos.login(), datos.nombreCompleto(),
                datos.email(), datos.roles(), respuesta.token(), respuesta.expiraEn(), datos.ultimoAcceso());
        List<GrantedAuthority> autoridades = datos.roles().stream()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new).toList();
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, autoridades);
    }

    /** Cada código de error del servicio de usuarios se vuelve una excepción con un mensaje claro. */
    private static AuthenticationException traducir(ApiException e) {
        return switch (e.getCodigo()) {
            case "CREDENCIALES_INVALIDAS" -> {
                String aviso = e.getIntentosRestantes() == null ? ""
                        : " Le " + (e.getIntentosRestantes() == 1 ? "queda 1 intento" : "quedan " + e.getIntentosRestantes() + " intentos")
                          + " antes de que la cuenta se bloquee temporalmente.";
                yield new BadCredentialsException("Usuario o contraseña incorrectos." + aviso, e);
            }
            case "CUENTA_BLOQUEADA" -> new LockedException(e.getMessage(), e);
            case "CUENTA_DESHABILITADA" -> new DisabledException(e.getMessage(), e);
            default -> new AuthenticationServiceException(e.getMessage(), e);
        };
    }

    @Override
    public boolean supports(Class<?> tipo) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(tipo);
    }
}
