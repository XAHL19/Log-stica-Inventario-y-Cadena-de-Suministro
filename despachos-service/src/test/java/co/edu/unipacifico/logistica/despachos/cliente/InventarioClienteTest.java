package co.edu.unipacifico.logistica.despachos.cliente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import co.edu.unipacifico.logistica.despachos.excepcion.ConflictoException;
import co.edu.unipacifico.logistica.despachos.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.despachos.excepcion.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.despachos.excepcion.SinPermisoException;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Cómo despachos interpreta cada cosa que le puede pasar a una orden hacia inventario. Se prueba el cliente HTTP real
 * contra un servidor simulado: así se ve, caso por caso, si la excepción resultante dice "no se hizo nada" o "no se sabe".
 */
class InventarioClienteTest {

    private static final SolicitudOperacion ORDEN = new SolicitudOperacion("DSP-00001-SALIDA", "DESPACHO", 1L,
            "Despacho DSP-00001", List.of(new SolicitudOperacion.Linea(1L, 10)));

    private MockRestServiceServer servidor;
    private InventarioCliente cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder constructor = RestClient.builder().baseUrl("http://inventario.prueba");
        servidor = MockRestServiceServer.bindTo(constructor).build();
        cliente = new InventarioCliente(constructor.build());
    }

    private static String problema(int estado, String codigo, String detalle) {
        return "{\"status\":%d,\"codigo\":\"%s\",\"detail\":\"%s\"}".formatted(estado, codigo, detalle);
    }

    private void responder(HttpStatus estado, String cuerpo) {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(estado).contentType(MediaType.APPLICATION_JSON).body(cuerpo));
    }

    // ------------------------------------------------------------------ lo que sale bien

    @Test
    @DisplayName("Envía la clave, el concepto y las líneas tal como las espera inventario")
    void enviaLaOrden() {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.clave").value("DSP-00001-SALIDA"))
                .andExpect(jsonPath("$.concepto").value("DESPACHO"))
                .andExpect(jsonPath("$.bodegaId").value(1))
                .andExpect(jsonPath("$.lineas[0].productoId").value(1))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(10))
                .andRespond(withSuccess("{\"clave\":\"DSP-00001-SALIDA\",\"concepto\":\"DESPACHO\",\"repetida\":false}",
                        MediaType.APPLICATION_JSON));

        ResultadoOperacion resultado = cliente.registrarOperacion(ORDEN);

        assertFalse(resultado.repetida());
        servidor.verify();
    }

    @Test
    @DisplayName("201 nueva y 200 repetida son ambas éxito; solo cambia la marca 'repetida'")
    void repetidaEsExito() {
        responder(HttpStatus.OK, "{\"clave\":\"DSP-00001-SALIDA\",\"concepto\":\"DESPACHO\",\"repetida\":true,\"extra\":1}");
        assertTrue(cliente.registrarOperacion(ORDEN).repetida());
    }

    // ------------------------------------------------------------------ inventario contestó "no hice nada"

    @Test
    @DisplayName("422 (sin existencias u otra regla): ReglaNegocio con el mensaje de inventario")
    void reglaDeNegocio() {
        responder(HttpStatus.UNPROCESSABLE_CONTENT, problema(422, "REGLA_NEGOCIO", "No hay existencias suficientes"));
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> cliente.registrarOperacion(ORDEN));
        assertEquals("No hay existencias suficientes", e.getMessage());
    }

    @Test
    @DisplayName("403: SinPermiso")
    void sinPermiso() {
        responder(HttpStatus.FORBIDDEN, problema(403, "SIN_PERMISO", "Solo el personal de bodega puede sacar mercancía"));
        assertThrows(SinPermisoException.class, () -> cliente.registrarOperacion(ORDEN));
    }

    @Test
    @DisplayName("409 CONFLICTO (existencias ocupadas): Conflicto, no se movió nada")
    void conflictoDeBloqueo() {
        responder(HttpStatus.CONFLICT, problema(409, "CONFLICTO", "Otra operación estaba modificando las existencias"));
        assertThrows(ConflictoException.class, () -> cliente.registrarOperacion(ORDEN));
    }

    @Test
    @DisplayName("503 de inventario (su catálogo cayó): no se hizo nada, respuestaPerdida = false")
    void inventarioDiceQueNoHizoNada() {
        responder(HttpStatus.SERVICE_UNAVAILABLE, problema(503, "SERVICIO_NO_DISPONIBLE", "El catálogo no responde"));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertFalse(e.respuestaPerdida());
        assertEquals("El catálogo no responde", e.getMessage());
    }

    // ------------------------------------------------------------------ no se sabe

    @Test
    @DisplayName("500 de inventario: puede haber fallado antes o después de mover el stock, respuestaPerdida = true")
    void errorInternoDeInventario() {
        responder(HttpStatus.INTERNAL_SERVER_ERROR, problema(500, "ERROR_INTERNO", "Error interno"));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertTrue(e.respuestaPerdida());
    }

    @Test
    @DisplayName("Una respuesta de error sin cuerpo JSON también se trata con cuidado (502: no se sabe)")
    void errorSinCuerpo() {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertTrue(e.respuestaPerdida());
    }

    @Test
    @DisplayName("Tiempo de LECTURA agotado: la orden salió y no volvió respuesta, respuestaPerdida = true")
    void tiempoDeLectura() {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andRespond(withException(new HttpTimeoutException("request timed out")));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertTrue(e.respuestaPerdida());
        assertTrue(e.getMessage().contains("no confirmó"));
    }

    // ------------------------------------------------------------------ la orden nunca llegó

    @Test
    @DisplayName("Conexión rechazada (inventario apagado): la orden nunca salió, respuestaPerdida = false")
    void conexionRechazada() {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andRespond(withException(new ConnectException("Connection refused")));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertFalse(e.respuestaPerdida());
        assertTrue(e.getMessage().contains("No se movió ninguna mercancía"));
    }

    @Test
    @DisplayName("Tiempo de CONEXIÓN agotado: tampoco llegó, respuestaPerdida = false")
    void tiempoDeConexion() {
        servidor.expect(requestTo("http://inventario.prueba/api/operaciones"))
                .andRespond(withException(new HttpConnectTimeoutException("connect timed out")));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> cliente.registrarOperacion(ORDEN));
        assertFalse(e.respuestaPerdida());
    }

    // ------------------------------------------------------------------ lecturas

    @Test
    @DisplayName("Las existencias de una bodega se suman por producto")
    void existencias() {
        servidor.expect(requestTo("http://inventario.prueba/api/existencias?bodegaId=1"))
                .andRespond(withSuccess("[{\"productoId\":1,\"cantidad\":40,\"otro\":\"x\"},{\"productoId\":2,\"cantidad\":7}]",
                        MediaType.APPLICATION_JSON));
        assertEquals(Map.of(1L, 40, 2L, 7), cliente.existenciasDeBodega(1L));
    }

    @Test
    @DisplayName("Una bodega que no existe (404) viene vacía: no es un fallo del servicio")
    void bodegaInexistente() {
        servidor.expect(requestTo("http://inventario.prueba/api/bodegas/9"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertTrue(cliente.bodega(9L).isEmpty());
    }

    @Test
    @DisplayName("Si inventario no responde al leer una bodega: 503 sin duda (una lectura no cambia nada)")
    void bodegaConLecturaFallida() {
        servidor.expect(requestTo("http://inventario.prueba/api/bodegas/1"))
                .andRespond(withException(new ConnectException("Connection refused")));
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class, () -> cliente.bodega(1L));
        assertFalse(e.respuestaPerdida());
    }
}
