package co.edu.unipacifico.logistica.usuarios.web;

import co.edu.unipacifico.logistica.usuarios.servicio.AutenticacionService;
import co.edu.unipacifico.logistica.usuarios.servicio.UsuarioAdminService;
import co.edu.unipacifico.logistica.usuarios.web.dto.ActualizarUsuarioSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioAdmin;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioBasico;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioResumen;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrato de gestión de usuarios. Todas las rutas exigen token.
 *
 *   GET  /api/usuarios/yo                       cualquier usuario   -> 200 UsuarioResumen
 *   GET  /api/usuarios/transportadores          cualquier usuario   -> 200 [UsuarioBasico]  (activos con rol transportador)
 *   GET  /api/usuarios/transportadores/{id}     cualquier usuario   -> 200 UsuarioBasico · 404 si no es transportador activo
 *   GET  /api/usuarios                          ROLE_ADMIN          -> 200 [UsuarioAdmin]
 *   GET  /api/usuarios/{id}                     ROLE_ADMIN          -> 200 UsuarioAdmin · 404
 *   PUT  /api/usuarios/{id}   {roles, enabled}  ROLE_ADMIN          -> 200 UsuarioAdmin · 400 · 404 · 422 regla de negocio
 *   POST /api/usuarios/{id}/desbloquear         ROLE_ADMIN          -> 200 UsuarioAdmin · 404
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioAdminService servicio;
    private final AutenticacionService autenticacion;

    public UsuarioController(UsuarioAdminService servicio, AutenticacionService autenticacion) {
        this.servicio = servicio;
        this.autenticacion = autenticacion;
    }

    @GetMapping("/yo")
    public UsuarioResumen yo(@AuthenticationPrincipal Jwt token) {
        return autenticacion.perfil(token.getSubject());
    }

    @GetMapping("/transportadores")
    public List<UsuarioBasico> transportadores() {
        return servicio.transportadores();
    }

    @GetMapping("/transportadores/{id}")
    public UsuarioBasico transportador(@PathVariable Long id) {
        return servicio.transportador(id);
    }

    @GetMapping
    public List<UsuarioAdmin> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public UsuarioAdmin buscar(@PathVariable Long id) {
        return servicio.buscar(id);
    }

    @PutMapping("/{id}")
    public UsuarioAdmin actualizar(@PathVariable Long id,
                                   @Valid @RequestBody ActualizarUsuarioSolicitud solicitud,
                                   @AuthenticationPrincipal Jwt token) {
        return servicio.actualizar(id, solicitud, token.getSubject());
    }

    @PostMapping("/{id}/desbloquear")
    public UsuarioAdmin desbloquear(@PathVariable Long id) {
        return servicio.desbloquear(id);
    }
}
