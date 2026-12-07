package co.edu.unipacifico.logistica.usuarios.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipacifico.logistica.usuarios.config.PropiedadesSeguridad;
import co.edu.unipacifico.logistica.usuarios.dominio.Rol;
import co.edu.unipacifico.logistica.usuarios.dominio.Roles;
import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import co.edu.unipacifico.logistica.usuarios.excepcion.CredencialesInvalidasException;
import co.edu.unipacifico.logistica.usuarios.excepcion.CuentaBloqueadaException;
import co.edu.unipacifico.logistica.usuarios.excepcion.CuentaDeshabilitadaException;
import co.edu.unipacifico.logistica.usuarios.repositorio.UsuarioRepository;
import co.edu.unipacifico.logistica.usuarios.web.dto.LoginSolicitud;
import co.edu.unipacifico.logistica.usuarios.web.dto.RespuestaLogin;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Lógica del inicio de sesión con las dependencias simuladas: no usa Spring ni base de datos. */
@ExtendWith(MockitoExtension.class)
class AutenticacionServiceTest {

    @Mock private UsuarioRepository usuarios;
    @Mock private PasswordEncoder codificador;
    @Mock private EmisorTokens emisor;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-07T15:00:00Z"), ZoneOffset.UTC);
    /** Máximo 3 intentos para que las pruebas sean cortas. */
    private final PropiedadesSeguridad propiedades =
            new PropiedadesSeguridad("x".repeat(40), Duration.ofHours(8), 3, Duration.ofMinutes(15));

    private AutenticacionService servicio;
    private Usuario ana;

    @BeforeEach
    void preparar() {
        servicio = new AutenticacionService(usuarios, codificador, emisor, propiedades, reloj);
        ana = new Usuario("ana", "Ana", "Pérez", "ana@logistica.test", "hash-de-ana");
        ana.getRoles().add(new Rol(Roles.COORDINADOR));
        // "lenient": estas simulaciones comunes no las usa todas cada prueba, y eso no es un error.
        lenient().when(usuarios.findByLogin("ana")).thenReturn(Optional.of(ana));
        lenient().when(codificador.matches("Correcta123", "hash-de-ana")).thenReturn(true);
        lenient().when(codificador.matches("mala", "hash-de-ana")).thenReturn(false);
    }

    @Test
    @DisplayName("Con la clave correcta emite el token y devuelve el acceso anterior")
    void loginCorrecto() {
        LocalDateTime anterior = LocalDateTime.of(2026, 12, 1, 8, 30);
        ana.registrarAccesoExitoso(anterior);
        when(emisor.emitir(any(), any()))
                .thenReturn(new EmisorTokens.TokenEmitido("token-de-prueba", Instant.parse("2026-12-07T23:00:00Z")));

        RespuestaLogin respuesta = servicio.iniciarSesion(new LoginSolicitud("ana", "Correcta123"));

        assertEquals("token-de-prueba", respuesta.token());
        assertEquals("Bearer", respuesta.tipo());
        assertEquals(anterior, respuesta.usuario().ultimoAcceso(), "se informa el acceso ANTERIOR, no el actual");
        assertEquals(LocalDateTime.of(2026, 12, 7, 15, 0), ana.getUltimoAcceso());
    }

    @Test
    @DisplayName("Con clave incorrecta cuenta el fallo e informa cuántos intentos quedan")
    void claveIncorrectaInformaIntentosRestantes() {
        CredencialesInvalidasException e = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new LoginSolicitud("ana", "mala")));

        assertEquals(2, e.getIntentosRestantes());
        assertEquals(1, ana.getIntentosFallidos());
        verify(usuarios).save(ana);
    }

    @Test
    @DisplayName("El tercer fallo bloquea la cuenta y ya no se acepta ni la clave correcta")
    void tercerFalloBloquea() {
        LoginSolicitud mala = new LoginSolicitud("ana", "mala");
        assertThrows(CredencialesInvalidasException.class, () -> servicio.iniciarSesion(mala));
        assertThrows(CredencialesInvalidasException.class, () -> servicio.iniciarSesion(mala));

        CuentaBloqueadaException bloqueo = assertThrows(CuentaBloqueadaException.class,
                () -> servicio.iniciarSesion(mala));
        assertEquals(15, bloqueo.getMinutosRestantes());

        // Aunque ahora escriba la clave buena, mientras dure el bloqueo se rechaza sin ni siquiera compararla.
        assertThrows(CuentaBloqueadaException.class,
                () -> servicio.iniciarSesion(new LoginSolicitud("ana", "Correcta123")));
        verify(codificador, never()).matches(eq("Correcta123"), eq("hash-de-ana"));
    }

    @Test
    @DisplayName("Un login que no existe recibe el mismo error que una clave mala, sin contador")
    void usuarioInexistente() {
        when(usuarios.findByLogin("fantasma")).thenReturn(Optional.empty());

        CredencialesInvalidasException e = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new LoginSolicitud("fantasma", "lo-que-sea")));

        assertNull(e.getIntentosRestantes());
        assertEquals("Usuario o contraseña incorrectos.", e.getMessage());
    }

    @Test
    @DisplayName("Una cuenta desactivada solo se revela a quien conoce la clave")
    void cuentaDesactivada() {
        ana.setEnabled(false);

        assertThrows(CuentaDeshabilitadaException.class,
                () -> servicio.iniciarSesion(new LoginSolicitud("ana", "Correcta123")));
        assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new LoginSolicitud("ana", "mala")));
    }
}
