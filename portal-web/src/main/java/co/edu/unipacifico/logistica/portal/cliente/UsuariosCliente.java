package co.edu.unipacifico.logistica.portal.cliente;

import co.edu.unipacifico.logistica.portal.dto.RespuestaLogin;
import co.edu.unipacifico.logistica.portal.dto.UsuarioAdmin;
import co.edu.unipacifico.logistica.portal.dto.UsuarioBasico;
import co.edu.unipacifico.logistica.portal.dto.UsuarioResumen;
import co.edu.unipacifico.logistica.portal.formulario.RegistroForm;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a usuarios-service (puerto 8091). Contrato completo en UsuarioController y AutenticacionController
 * de ese servicio.
 */
@Component
public class UsuariosCliente extends ClienteBase {

    public UsuariosCliente(@Qualifier("restUsuarios") RestClient rest) {
        super(rest, "usuarios");
    }

    /** POST /api/auth/login. Lanza ApiException con CREDENCIALES_INVALIDAS, CUENTA_BLOQUEADA o CUENTA_DESHABILITADA. */
    public RespuestaLogin iniciarSesion(String login, String clave) {
        return enviar(HttpMethod.POST, "/api/auth/login", Map.of("login", login, "password", clave),
                RespuestaLogin.class);
    }

    /** POST /api/auth/registro. */
    public UsuarioResumen registrar(RegistroForm formulario) {
        return enviar(HttpMethod.POST, "/api/auth/registro", formulario, UsuarioResumen.class);
    }

    /** GET /api/usuarios (solo administrador). */
    public List<UsuarioAdmin> listar() {
        return obtener("/api/usuarios", new ParameterizedTypeReference<List<UsuarioAdmin>>() { });
    }

    /** GET /api/usuarios/{id} (solo administrador). */
    public UsuarioAdmin buscar(long id) {
        return obtener("/api/usuarios/{id}", UsuarioAdmin.class, id);
    }

    /** PUT /api/usuarios/{id}: reemplaza los roles y el estado de la cuenta. */
    public UsuarioAdmin actualizar(long id, List<String> roles, boolean activa) {
        return enviar(HttpMethod.PUT, "/api/usuarios/{id}", Map.of("roles", roles, "enabled", activa),
                UsuarioAdmin.class, id);
    }

    /** POST /api/usuarios/{id}/desbloquear. */
    public UsuarioAdmin desbloquear(long id) {
        return enviar(HttpMethod.POST, "/api/usuarios/{id}/desbloquear", null, UsuarioAdmin.class, id);
    }

    /** GET /api/usuarios/transportadores: usuarios activos con rol de transportador. */
    public List<UsuarioBasico> transportadores() {
        return obtener("/api/usuarios/transportadores", new ParameterizedTypeReference<List<UsuarioBasico>>() { });
    }
}
