package co.edu.unipacifico.logistica.portal.web;

import static co.edu.unipacifico.logistica.portal.DatosDePrueba.despacho;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.RespuestaLogin;
import co.edu.unipacifico.logistica.portal.dto.UsuarioResumen;
import co.edu.unipacifico.logistica.portal.seguridad.Roles;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Quién puede entrar a qué página. Es la primera barrera de seguridad (la segunda está en la API de cada servicio),
 * así que se prueba con la matriz de roles completa: lo que debe abrirse y, sobre todo, lo que debe negarse.
 *
 * Cuando la regla de seguridad niega el paso, la petición se reenvía a /acceso-denegado con estado 403; por eso las
 * negaciones se comprueban con status 403 y forward a esa página.
 *
 * También se comprueba a dónde lleva el inicio de sesión: siempre al tablero, sin importar qué pidió antes el navegador.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SeguridadPortalTest {

    @Autowired
    MockMvc mvc;

    // Los clientes no se usan en estas pruebas (las páginas permitidas se piden y no importa su contenido), pero sin
    // ellos el portal intentaría conectarse a los servicios reales.
    @MockitoBean
    UsuariosCliente usuarios;
    @MockitoBean
    CatalogoCliente catalogo;
    @MockitoBean
    InventarioCliente inventario;
    @MockitoBean
    DespachosCliente despachos;

    /** Las órdenes permitidas llegan hasta el servicio (simulado): deben responder algo para que el controlador arme su mensaje. */
    @BeforeEach
    void ordenesDelServicio() {
        when(despachos.darSalida(1)).thenReturn(despacho(1, "EN_RUTA"));
        when(despachos.entregar(1, null)).thenReturn(despacho(1, "ENTREGADO"));
        when(despachos.devolver(1, null)).thenReturn(despacho(1, "DEVUELTO"));
        when(despachos.cancelar(1, null)).thenReturn(despacho(1, "CANCELADO"));
    }

    private static RequestPostProcessor admin() { return user("admin").roles("ADMIN"); }
    private static RequestPostProcessor coordinador() { return user("coord").roles("COORDINADOR"); }
    private static RequestPostProcessor auxiliar() { return user("aux").roles("AUXILIAR_BODEGA"); }
    private static RequestPostProcessor transportador() { return user("tomas").roles("TRANSPORTADOR"); }
    private static RequestPostProcessor sinRol() { return user("nuevo").roles("USER"); }

    /** Lo que respondería usuarios-service a un inicio de sesión correcto de la coordinadora (el portal no guarda claves). */
    private static RespuestaLogin respuestaDeLogin() {
        UsuarioResumen datos = new UsuarioResumen(2L, "coord", "Coordinadora de prueba", "coord@ejemplo.test",
                List.of(Roles.COORDINADOR), null);
        return new RespuestaLogin("token-de-prueba", "Bearer", Instant.now().plusSeconds(600), datos);
    }

    // ------------------------------------------------------------------ sin sesión

    @Test
    @DisplayName("Sin sesión, una página protegida lleva al inicio de sesión")
    void sinSesionVaAlLogin() throws Exception {
        mvc.perform(get("/principal")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/despachos/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("Las páginas públicas se abren sin sesión")
    void paginasPublicas() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/home")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ a dónde lleva el inicio de sesión

    @Test
    @DisplayName("Al entrar se llega al tablero")
    void alEntrarVaAlTablero() throws Exception {
        when(usuarios.iniciarSesion("coord", "clave-de-prueba")).thenReturn(respuestaDeLogin());

        mvc.perform(post("/login").with(csrf()).param("username", "coord").param("password", "clave-de-prueba"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/principal"));
    }

    /**
     * Regresión del «404 después de iniciar sesión». Con las herramientas de desarrollador abiertas, el navegador pide
     * por su cuenta direcciones que el portal no tiene (Chrome pide /.well-known/appspecific/com.chrome.devtools.json).
     * Como todo lo que no es público exige sesión, esa petición quedaba guardada como «la página que la persona quería»
     * y, al entrar, la llevaba a un «404 Página no encontrada» con la dirección terminada en ?continue.
     */
    @Test
    @DisplayName("Al entrar se llega al tablero aunque el navegador haya pedido antes una dirección que el portal no tiene")
    void alEntrarNoSeVuelveAUnaDireccionInexistente() throws Exception {
        when(usuarios.iniciarSesion("coord", "clave-de-prueba")).thenReturn(respuestaDeLogin());
        MockHttpSession sesion = new MockHttpSession();

        // Sin sesión, el navegador pide en segundo plano una dirección inexistente: el portal lo manda al inicio de sesión.
        mvc.perform(get("/.well-known/appspecific/com.chrome.devtools.json").session(sesion).accept(MediaType.ALL))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        // La persona entra con su usuario y su clave: debe ir al tablero, no a lo que pidió el navegador.
        mvc.perform(post("/login").session(sesion).with(csrf()).param("username", "coord").param("password", "clave-de-prueba"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/principal"));
    }

    // ------------------------------------------------------------------ lectura de páginas por rol

    @Test
    @DisplayName("Usuarios y guía de estilo: solo el administrador")
    void soloElAdministradorGestionaUsuarios() throws Exception {
        mvc.perform(get("/usuarios/").with(admin())).andExpect(status().isOk());
        for (RequestPostProcessor rol : new RequestPostProcessor[] {coordinador(), auxiliar(), transportador(), sinRol()}) {
            mvc.perform(get("/usuarios/").with(rol)).andExpect(status().isForbidden()).andExpect(forwardedUrl("/acceso-denegado"));
        }
        mvc.perform(get("/guia-de-estilo").with(coordinador())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Inventario y movimientos: administrador, coordinador y auxiliar; nunca el transportador ni quien no tiene rol")
    void inventarioNoEsParaElTransportador() throws Exception {
        for (RequestPostProcessor rol : new RequestPostProcessor[] {admin(), coordinador(), auxiliar()}) {
            mvc.perform(get("/existencias/").with(rol)).andExpect(status().isOk());
            mvc.perform(get("/entradas/").with(rol)).andExpect(status().isOk());
        }
        for (RequestPostProcessor rol : new RequestPostProcessor[] {transportador(), sinRol()}) {
            mvc.perform(get("/existencias/").with(rol)).andExpect(status().isForbidden());
            mvc.perform(get("/entradas/crear").with(rol)).andExpect(status().isForbidden());
            mvc.perform(get("/salidas/").with(rol)).andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("Catálogos: editar es de administrador y coordinador; el auxiliar solo consulta")
    void catalogosElAuxiliarSoloConsulta() throws Exception {
        mvc.perform(get("/productos/").with(auxiliar())).andExpect(status().isOk());
        mvc.perform(get("/productos/crear").with(auxiliar())).andExpect(status().isForbidden());
        mvc.perform(get("/productos/crear").with(coordinador())).andExpect(status().isOk());
        mvc.perform(get("/productos/").with(transportador())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Despachos: el transportador ve la lista pero no crea; el auxiliar y el coordinador no entran a lo que no les toca")
    void despachosPorRol() throws Exception {
        mvc.perform(get("/despachos/").with(transportador())).andExpect(status().isOk());
        mvc.perform(get("/despachos/crear").with(transportador())).andExpect(status().isForbidden());
        mvc.perform(get("/despachos/crear").with(auxiliar())).andExpect(status().isForbidden());
        mvc.perform(get("/despachos/crear").with(coordinador())).andExpect(status().isOk());
        mvc.perform(get("/despachos/").with(sinRol())).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ órdenes (POST) por rol

    @Test
    @DisplayName("Dar salida a un despacho: no puede el transportador")
    void despacharNoEsDelTransportador() throws Exception {
        mvc.perform(post("/despachos/1/despachar").with(transportador()).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/despachos/1/despachar").with(auxiliar()).with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Registrar la entrega o la devolución: no puede el auxiliar")
    void entregarNoEsDelAuxiliar() throws Exception {
        mvc.perform(post("/despachos/1/entregar").with(auxiliar()).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/despachos/1/devolver").with(auxiliar()).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/despachos/1/entregar").with(transportador()).with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Cancelar y reasignar: solo administrador y coordinador")
    void cancelarYAsignar() throws Exception {
        for (String orden : new String[] {"cancelar", "asignar"}) {
            mvc.perform(post("/despachos/1/" + orden).with(auxiliar()).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post("/despachos/1/" + orden).with(transportador()).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post("/despachos/1/" + orden).with(coordinador()).with(csrf())).andExpect(status().is3xxRedirection());
        }
    }

    @Test
    @DisplayName("Un envío sin el token CSRF del formulario no se ejecuta: se trata como sesión vencida y lleva al inicio de sesión")
    void sinTokenCsrfNoSeEjecuta() throws Exception {
        mvc.perform(post("/despachos/1/despachar").with(admin()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expirada"));
        verifyNoInteractions(despachos);
    }

    @Test
    @DisplayName("Un token CSRF falso se rechaza con 403 aunque la persona tenga permiso")
    void conTokenCsrfFalsoSeRechaza() throws Exception {
        mvc.perform(post("/despachos/1/despachar").with(admin()).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(despachos);
    }

    // ------------------------------------------------------------------ la página de acceso denegado

    @Test
    @DisplayName("La página de acceso denegado acepta también POST: un formulario rechazado ve la página, no un error 405")
    void accesoDenegadoAceptaPost() throws Exception {
        mvc.perform(post("/acceso-denegado").with(csrf())).andExpect(status().isOk()).andExpect(view().name("error/acceso-denegado"));
        mvc.perform(get("/acceso-denegado")).andExpect(status().isOk()).andExpect(view().name("error/acceso-denegado"));
    }
}
