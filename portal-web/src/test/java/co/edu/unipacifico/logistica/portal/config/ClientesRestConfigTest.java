package co.edu.unipacifico.logistica.portal.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.SesionExpiradaException;
import co.edu.unipacifico.logistica.portal.dto.DespachoDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenDespachosDto;
import co.edu.unipacifico.logistica.portal.seguridad.Roles;
import co.edu.unipacifico.logistica.portal.seguridad.UsuarioPortal;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestClient;

/**
 * Los clientes HTTP del portal contra un servidor de verdad (el servidor HTTP que trae el JDK, en un puerto libre).
 *
 * Aquí se prueban las decisiones de «comunicación entre servicios» de la guía, tal como ocurren en la red:
 *   - el token de quien tiene la sesión viaja en cada petición (relevo del token);
 *   - los errores del servicio se traducen a un mensaje para personas;
 *   - si el servicio no contesta a tiempo, o no está encendido, la llamada falla pronto y se distingue cuál de los dos
 *     casos fue (porque en una escritura cambia lo que hay que hacer);
 *   - jamás se reintenta una petición por cuenta propia.
 */
class ClientesRestConfigTest {

    private HttpServer servidor;
    private String url;

    // Lo que el servidor simulado responde; cada prueba lo ajusta.
    private volatile int estado = 200;
    private volatile String tipo = "application/json";
    private volatile String cuerpo = "{}";
    private volatile long demoraMs = 0;

    // Lo que el servidor simulado observó.
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicInteger peticiones = new AtomicInteger();

    @BeforeEach
    void iniciarServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        // Un hilo por petición: un handler dormido (prueba de tiempo agotado) no debe bloquear a los demás.
        servidor.setExecutor(Executors.newCachedThreadPool());
        servidor.createContext("/", intercambio -> {
            peticiones.incrementAndGet();
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            try {
                Thread.sleep(demoraMs);
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", tipo);
                intercambio.sendResponseHeaders(estado, bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    try (OutputStream salida = intercambio.getResponseBody()) {
                        salida.write(bytes);
                    }
                }
            }
            catch (InterruptedException | IOException e) {
                // El cliente ya se rindió (tiempo agotado): no hay a quién responder.
            }
            finally {
                intercambio.close();
            }
        });
        servidor.start();
        url = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void detenerTodo() {
        SecurityContextHolder.clearContext();
        servidor.stop(0);
    }

    /** El cliente de despachos construido por la configuración real del portal, apuntando al servidor simulado. */
    private DespachosCliente cliente(Duration lectura) {
        PropiedadesPortal propiedades = new PropiedadesPortal(url, url, url, url, Duration.ofMillis(500), lectura, lectura, true);
        return new DespachosCliente(new ClientesRestConfig().restDespachos(RestClient.builder(), propiedades));
    }

    private static void iniciarSesionComo(String token) {
        UsuarioPortal usuario = new UsuarioPortal(4L, "transportador", "Tomás Transportador", "t@ejemplo.test",
                List.of(Roles.TRANSPORTADOR), token, Instant.now().plusSeconds(600), null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null, AuthorityUtils.createAuthorityList(Roles.TRANSPORTADOR)));
    }

    // ------------------------------------------------------------------ relevo del token

    @Test
    @DisplayName("El token de quien tiene la sesión viaja en la cabecera Authorization de cada llamada")
    void relevaElToken() {
        cuerpo = "{\"total\":3,\"pendientes\":1,\"enRuta\":2,\"entregados\":0,\"devueltos\":0,\"cancelados\":0,\"porConfirmar\":0}";
        iniciarSesionComo("token-de-prueba");

        ResumenDespachosDto resumen = cliente(Duration.ofSeconds(2)).resumen();

        assertThat(autorizacion.get()).isEqualTo("Bearer token-de-prueba");
        assertThat(resumen.total()).isEqualTo(3);
        assertThat(resumen.enRuta()).isEqualTo(2);
    }

    @Test
    @DisplayName("Sin sesión no se envía ninguna credencial")
    void sinSesionNoEnviaToken() {
        cuerpo = "{\"total\":0,\"pendientes\":0,\"enRuta\":0,\"entregados\":0,\"devueltos\":0,\"cancelados\":0,\"porConfirmar\":0}";

        cliente(Duration.ofSeconds(2)).resumen();

        assertThat(autorizacion.get()).isNull();
    }

    // ------------------------------------------------------------------ errores del servicio

    @Test
    @DisplayName("Un error del servicio llega como ApiException con el mensaje redactado por el servicio")
    void traduceElErrorDelServicio() {
        estado = 422;
        tipo = "application/problem+json";
        cuerpo = "{\"status\":422,\"codigo\":\"REGLA_NEGOCIO\",\"detail\":\"Existencias insuficientes de Arroz en Bodega Puerto: disponible 3, solicitado 10.\"}";
        iniciarSesionComo("t");

        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).darSalida(5))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(422);
                    assertThat(e.getCodigo()).isEqualTo("REGLA_NEGOCIO");
                    assertThat(e.getMessage()).startsWith("Existencias insuficientes de Arroz");
                });
    }

    @Test
    @DisplayName("404 se reconoce como «no encontrado» y 403 SIN_PERMISO como «sin permiso»")
    void reconoceNoEncontradoYSinPermiso() {
        estado = 404;
        tipo = "application/problem+json";
        cuerpo = "{\"status\":404,\"codigo\":\"NO_ENCONTRADO\",\"detail\":\"No existe el despacho 99.\"}";
        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).despacho(99))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.esNoEncontrado()).isTrue());

        estado = 403;
        cuerpo = "{\"status\":403,\"codigo\":\"SIN_PERMISO\",\"detail\":\"No tiene permiso.\"}";
        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).despacho(1))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.esSinPermiso()).isTrue());
    }

    @Test
    @DisplayName("Un 401 sin detalle significa token vencido: se pide iniciar sesión de nuevo")
    void tokenVencido() {
        estado = 401;
        cuerpo = "";

        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).resumen()).isInstanceOf(SesionExpiradaException.class);
    }

    @Test
    @DisplayName("Un error sin cuerpo útil se cuenta con un mensaje genérico y claro, sin mostrar texto técnico")
    void errorSinCuerpo() {
        estado = 500;
        tipo = "text/plain";
        cuerpo = "boom";

        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).resumen())
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(500);
                    assertThat(e.getMessage()).isEqualTo("El módulo de despachos no pudo completar la operación (error 500).");
                });
    }

    // ------------------------------------------------------------------ servicio lento o apagado

    @Test
    @DisplayName("Si el servicio tarda más que el tiempo de espera, la llamada falla pronto y se sabe que la respuesta se perdió")
    void tiempoAgotado() {
        demoraMs = 2_000;
        iniciarSesionComo("t");
        long inicio = System.nanoTime();

        assertThatThrownBy(() -> cliente(Duration.ofMillis(300)).darSalida(5))
                .isInstanceOfSatisfying(ServicioNoDisponibleException.class, e -> {
                    // La petición llegó a enviarse: en una escritura, el servicio pudo haberla ejecutado.
                    assertThat(e.respuestaPerdida()).isTrue();
                    assertThat(e.getServicio()).isEqualTo("despachos");
                    assertThat(e.getMessage()).startsWith("No pudimos comunicarnos con el módulo de despachos");
                });

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("Si el servicio está apagado, la llamada falla de inmediato y se sabe que la orden nunca salió")
    void servicioApagado() {
        servidor.stop(0);

        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).darSalida(5))
                .isInstanceOfSatisfying(ServicioNoDisponibleException.class, e -> assertThat(e.respuestaPerdida()).isFalse());
    }

    // ------------------------------------------------------------------ nada de reintentos automáticos

    @Test
    @DisplayName("Una escritura que no se pudo confirmar se envía UNA sola vez: el portal no reintenta por su cuenta")
    void noReintentaEscrituras() {
        demoraMs = 1_000;

        assertThatThrownBy(() -> cliente(Duration.ofMillis(250)).darSalida(5)).isInstanceOf(ServicioNoDisponibleException.class);
        assertThat(peticiones.get()).isEqualTo(1);

        demoraMs = 0;
        estado = 500;
        assertThatThrownBy(() -> cliente(Duration.ofSeconds(2)).darSalida(5)).isInstanceOf(ApiException.class);
        assertThat(peticiones.get()).isEqualTo(2);   // una más por la segunda llamada, no dos
    }

    @Test
    @DisplayName("El cuerpo de un despacho se lee completo, con sus productos y su historial")
    void leeUnDespachoCompleto() {
        cuerpo = "{\"id\":5,\"numero\":\"DSP-00005\",\"estado\":\"EN_RUTA\",\"estadoEtiqueta\":\"En ruta\",\"total\":59500,"
                + "\"lineas\":[{\"productoId\":1,\"productoNombre\":\"Arroz\",\"cantidad\":10,\"precioUnitario\":2500,\"subtotal\":25000}],"
                + "\"seguimiento\":[{\"estado\":\"PENDIENTE\",\"detalle\":\"Creado\"}],\"campoNuevoQueNoConocemos\":true}";
        iniciarSesionComo("t");

        DespachoDto despacho = cliente(Duration.ofSeconds(2)).despacho(5);

        assertThat(despacho.numero()).isEqualTo("DSP-00005");
        assertThat(despacho.lineas()).hasSize(1);
        assertThat(despacho.lineas().get(0).cantidad()).isEqualTo(10);
        assertThat(despacho.seguimiento()).hasSize(1);
    }
}
