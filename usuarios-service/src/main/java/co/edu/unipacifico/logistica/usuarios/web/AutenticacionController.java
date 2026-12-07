package co.edu.unipacifico.logistica.usuarios.web;

import co.edu.unipacifico.logistica.usuarios.servicio.AutenticacionService;
import co.edu.unipacifico.logistica.usuarios.servicio.RegistroService;
import co.edu.unipacifico.logistica.usuarios.web.dto.LoginSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.RegistroSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.RespuestaLogin;
import co.edu.unipacifico.logistica.usuarios.web.dto.UsuarioResumen;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrato público de autenticación (no exige token).
 *
 *   POST /api/auth/login     {login, password}                          -> 200 RespuestaLogin
 *                                                                          400 datos inválidos · 401 credenciales
 *                                                                          403 cuenta desactivada · 423 cuenta bloqueada
 *   POST /api/auth/registro  {login, nombre, apellido, email, password} -> 201 UsuarioResumen
 *                                                                          400 datos inválidos · 409 login o correo repetido
 */
@RestController
@RequestMapping("/api/auth")
public class AutenticacionController {

    private final AutenticacionService autenticacion;
    private final RegistroService registro;

    public AutenticacionController(AutenticacionService autenticacion, RegistroService registro) {
        this.autenticacion = autenticacion;
        this.registro = registro;
    }

    @PostMapping("/login")
    public RespuestaLogin login(@Valid @RequestBody LoginSolicitud solicitud) {
        return autenticacion.iniciarSesion(solicitud);
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResumen registrar(@Valid @RequestBody RegistroSolicitud solicitud) {
        return registro.registrar(solicitud);
    }
}
