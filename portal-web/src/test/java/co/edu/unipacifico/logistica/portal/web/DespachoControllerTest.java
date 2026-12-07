package co.edu.unipacifico.logistica.portal.web;

import static co.edu.unipacifico.logistica.portal.DatosDePrueba.despacho;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.despachoEnLista;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.resumenDeDespachos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.formulario.DespachoForm;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Pantallas de despachos: qué le muestra el portal a la persona cuando una orden sale bien, cuando el servicio la
 * rechaza y cuando algo falla a mitad de camino (la parte de «fallas parciales» de la guía).
 *
 * Aquí no se prueba que el inventario se mueva una sola vez: eso es responsabilidad de despachos-service y se prueba
 * allí. Lo que se prueba es que el portal le cuente a la persona la verdad de lo ocurrido y no invente un éxito.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DespachoControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    UsuariosCliente usuarios;
    @MockitoBean
    CatalogoCliente catalogo;
    @MockitoBean
    InventarioCliente inventario;
    @MockitoBean
    DespachosCliente despachos;

    private static RequestPostProcessor coordinador() { return user("coord").roles("COORDINADOR"); }
    private static RequestPostProcessor auxiliar() { return user("aux").roles("AUXILIAR_BODEGA"); }
    private static RequestPostProcessor transportador() { return user("tomas").roles("TRANSPORTADOR"); }

    // ------------------------------------------------------------------ órdenes que salen bien

    @Test
    @DisplayName("Dar salida: el mensaje verde confirma que la mercancía salió y vuelve al detalle")
    void despacharConExito() throws Exception {
        when(despachos.darSalida(5)).thenReturn(despacho(5, "EN_RUTA"));

        mvc.perform(post("/despachos/5/despachar").with(auxiliar()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/despachos/5"))
                .andExpect(flash().attributeExists("mensaje"))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    @DisplayName("Entregar manda la nota que escribió el transportador")
    void entregarConNota() throws Exception {
        when(despachos.entregar(5, "Recibió Pedro")).thenReturn(despacho(5, "ENTREGADO"));

        mvc.perform(post("/despachos/5/entregar").param("nota", "Recibió Pedro").with(transportador()).with(csrf()))
                .andExpect(redirectedUrl("/despachos/5"))
                .andExpect(flash().attribute("mensaje", "Despacho DSP-00005 entregado a Supermercado La Bahía."));
        verify(despachos).entregar(5, "Recibió Pedro");
    }

    // ------------------------------------------------------------------ el servicio rechaza la orden

    @Test
    @DisplayName("Si el servicio rechaza la orden, la persona ve el motivo en rojo y el despacho no cambia")
    void ordenRechazadaPorElServicio() throws Exception {
        when(despachos.darSalida(5)).thenThrow(new ApiException(422, "REGLA_NEGOCIO",
                "Existencias insuficientes de Arroz en Bodega Puerto: disponible 3, solicitado 10.", null));

        mvc.perform(post("/despachos/5/despachar").with(auxiliar()).with(csrf()))
                .andExpect(redirectedUrl("/despachos/5"))
                .andExpect(flash().attribute("error", "Existencias insuficientes de Arroz en Bodega Puerto: disponible 3, solicitado 10."))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    @DisplayName("Un despacho que no existe muestra la página «no encontrado» con estado 404")
    void despachoInexistente() throws Exception {
        when(despachos.entregar(99, null)).thenThrow(new ApiException(404, "NO_ENCONTRADO", "No existe el despacho 99.", null));

        mvc.perform(post("/despachos/99/entregar").with(transportador()).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/no-encontrado"));
    }

    @Test
    @DisplayName("Si el servicio niega el permiso (segunda barrera), se muestra «acceso denegado» con estado 403")
    void permisoNegadoPorElServicio() throws Exception {
        when(despachos.entregar(5, null)).thenThrow(new ApiException(403, "SIN_PERMISO", "No tiene permiso.", null));

        mvc.perform(post("/despachos/5/entregar").with(transportador()).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/acceso-denegado"));
    }

    // ------------------------------------------------------------------ fallas parciales

    @Test
    @DisplayName("Se perdió la respuesta de despachos: se pide revisar el estado antes de repetir (y se explica que no se duplicará)")
    void respuestaPerdida() throws Exception {
        when(despachos.darSalida(5)).thenThrow(new ServicioNoDisponibleException("despachos", new HttpTimeoutException("sin respuesta")));

        mvc.perform(post("/despachos/5/despachar").with(auxiliar()).with(csrf()))
                .andExpect(redirectedUrl("/despachos/5"))
                .andExpect(flash().attribute("error", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("No recibimos la confirmación"),
                        org.hamcrest.Matchers.containsString("no se duplicará nada"))));
    }

    @Test
    @DisplayName("Despachos apagado (la orden nunca salió): se muestra la página «módulo no disponible» con estado 503")
    void moduloApagado() throws Exception {
        when(despachos.darSalida(5)).thenThrow(new ServicioNoDisponibleException("despachos", new ConnectException("rechazada")));

        mvc.perform(post("/despachos/5/despachar").with(auxiliar()).with(csrf()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(view().name("error/servicio-no-disponible"));
    }

    // ------------------------------------------------------------------ lista y formulario

    @Test
    @DisplayName("La lista ignora un estado inventado en la dirección y muestra todo")
    void estadoDesconocidoSeIgnora() throws Exception {
        when(despachos.listar(null)).thenReturn(List.of(despachoEnLista(1, "PENDIENTE", null)));
        when(despachos.resumen()).thenReturn(resumenDeDespachos(1, 0, 0, 0, 0, 0));

        mvc.perform(get("/despachos/").param("estado", "INVENTADO").with(coordinador()))
                .andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("estadoFiltro"))
                .andExpect(model().attribute("despachos", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    @DisplayName("La lista sigue funcionando si solo falla el conteo de la parte de arriba")
    void listaSinResumen() throws Exception {
        when(despachos.listar("EN_RUTA")).thenReturn(List.of(despachoEnLista(2, "EN_RUTA", null)));
        when(despachos.resumen()).thenThrow(new ServicioNoDisponibleException("despachos", new HttpTimeoutException("lento")));

        mvc.perform(get("/despachos/").param("estado", "EN_RUTA").with(coordinador()))
                .andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("resumen"))
                .andExpect(model().attribute("estadoFiltro", "EN_RUTA"));
    }

    @Test
    @DisplayName("Un envío del formulario con datos completos llega al servicio y lleva al detalle del despacho creado")
    void crearDespacho() throws Exception {
        when(despachos.crear(org.mockito.ArgumentMatchers.any(DespachoForm.class))).thenReturn(despacho(8, "PENDIENTE"));

        mvc.perform(post("/despachos/crear").with(coordinador()).with(csrf())
                        .param("clienteId", "1").param("bodegaId", "1").param("transportadorId", "4")
                        .param("direccionEntrega", "Calle 1 # 2-3")
                        .param("lineas[0].productoId", "1").param("lineas[0].cantidad", "5"))
                .andExpect(redirectedUrl("/despachos/8"));

        ArgumentCaptor<DespachoForm> enviado = ArgumentCaptor.forClass(DespachoForm.class);
        verify(despachos).crear(enviado.capture());
        assertThat(enviado.getValue().getLineas()).hasSize(1);
        assertThat(enviado.getValue().getLineas().get(0).getCantidad()).isEqualTo(5);
    }

    @Test
    @DisplayName("Sin existencias suficientes, el formulario se vuelve a mostrar con el motivo y sin perder lo escrito")
    void crearSinExistencias() throws Exception {
        when(despachos.crear(org.mockito.ArgumentMatchers.any(DespachoForm.class))).thenThrow(new ApiException(422, "REGLA_NEGOCIO",
                "Existencias insuficientes de Arroz en Bodega Puerto: disponible 3, solicitado 5.", null));

        String pagina = mvc.perform(post("/despachos/crear").with(coordinador()).with(csrf())
                        .param("clienteId", "1").param("bodegaId", "1").param("transportadorId", "4")
                        .param("direccionEntrega", "Calle 1 # 2-3")
                        .param("lineas[0].productoId", "1").param("lineas[0].cantidad", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name("despachos/formulario"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Existencias insuficientes de Arroz en Bodega Puerto: disponible 3, solicitado 5.")
                .contains("Calle 1 # 2-3");
    }

    @Test
    @DisplayName("El formulario incompleto no llega al servicio: se marcan los campos que faltan")
    void crearConDatosIncompletos() throws Exception {
        mvc.perform(post("/despachos/crear").with(coordinador()).with(csrf()).param("direccionEntrega", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("despachos/formulario"))
                .andExpect(model().attributeHasFieldErrors("despacho", "clienteId", "bodegaId", "transportadorId", "direccionEntrega"));
        org.mockito.Mockito.verifyNoInteractions(despachos);
    }
}
