package co.edu.unipacifico.logistica.usuarios.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reglas de bloqueo de la entidad Usuario. No necesitan Spring ni base de datos. */
class UsuarioTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 7, 10, 0);
    private static final Duration BLOQUEO = Duration.ofMinutes(15);

    private Usuario nuevo() {
        return new Usuario("ana", "Ana", "Pérez", "ana@logistica.test", "hash");
    }

    @Test
    @DisplayName("Una cuenta nueva no está bloqueada")
    void cuentaNuevaNoEstaBloqueada() {
        assertFalse(nuevo().estaBloqueada(AHORA));
    }

    @Test
    @DisplayName("El quinto fallo seguido bloquea la cuenta 15 minutos")
    void quintoFalloBloquea() {
        Usuario usuario = nuevo();
        for (int i = 1; i <= 4; i++) {
            assertFalse(usuario.registrarFallo(5, BLOQUEO, AHORA), "el fallo " + i + " todavía no bloquea");
        }
        assertTrue(usuario.registrarFallo(5, BLOQUEO, AHORA), "el quinto fallo bloquea");

        assertTrue(usuario.estaBloqueada(AHORA));
        assertTrue(usuario.estaBloqueada(AHORA.plusMinutes(14)));
        assertFalse(usuario.estaBloqueada(AHORA.plusMinutes(16)), "pasado el tiempo, la cuenta se libera sola");
        assertEquals(0, usuario.getIntentosFallidos(), "al bloquear se reinicia el contador");
    }

    @Test
    @DisplayName("Un acceso correcto borra los fallos acumulados y anota la fecha")
    void accesoExitosoReiniciaElContador() {
        Usuario usuario = nuevo();
        usuario.registrarFallo(5, BLOQUEO, AHORA);
        usuario.registrarFallo(5, BLOQUEO, AHORA);

        usuario.registrarAccesoExitoso(AHORA.plusMinutes(1));

        assertEquals(0, usuario.getIntentosFallidos());
        assertEquals(AHORA.plusMinutes(1), usuario.getUltimoAcceso());
    }

    @Test
    @DisplayName("El administrador puede desbloquear sin esperar")
    void desbloquearLimpiaElBloqueo() {
        Usuario usuario = nuevo();
        for (int i = 0; i < 5; i++) {
            usuario.registrarFallo(5, BLOQUEO, AHORA);
        }
        usuario.desbloquear();

        assertFalse(usuario.estaBloqueada(AHORA));
        assertNull(usuario.getBloqueadoHasta());
    }

    @Test
    @DisplayName("El nombre completo usa el login si no hay nombre")
    void nombreCompleto() {
        assertEquals("Ana Pérez", nuevo().nombreCompleto());
        assertEquals("sinnombre", new Usuario("sinnombre", null, null, "s@x.test", "h").nombreCompleto());
    }

    @Test
    @DisplayName("Los roles se listan ordenados y se pueden consultar")
    void roles() {
        Usuario usuario = nuevo();
        usuario.getRoles().add(new Rol(Roles.TRANSPORTADOR));
        usuario.getRoles().add(new Rol(Roles.ADMIN));

        assertEquals(java.util.List.of(Roles.ADMIN, Roles.TRANSPORTADOR), usuario.nombresDeRoles());
        assertTrue(usuario.tieneRol(Roles.ADMIN));
        assertFalse(usuario.tieneRol(Roles.COORDINADOR));
    }
}
