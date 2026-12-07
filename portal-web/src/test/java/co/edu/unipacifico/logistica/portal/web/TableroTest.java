package co.edu.unipacifico.logistica.portal.web;

import static co.edu.unipacifico.logistica.portal.DatosDePrueba.despachoEnLista;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.existencia;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.producto;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.resumenDeDespachos;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.resumenDeStock;
import static co.edu.unipacifico.logistica.portal.DatosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.SesionExpiradaException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.SerieMensualDto;
import co.edu.unipacifico.logistica.portal.web.PrincipalController.Kpi;
import java.net.ConnectException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas del tablero (GET /principal).
 *
 * Se levanta el portal completo (seguridad, plantillas y controladores reales), pero con los cuatro clientes de los
 * servicios reemplazados por dobles de Mockito: así se prueba qué ve cada rol y qué pasa cuando un módulo no responde,
 * sin necesidad de tener los microservicios ni la base de datos encendidos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TableroTest {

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

    /** Un escenario normal: dos productos, dos bodegas, uno de los productos por debajo de su mínimo y un despacho en ruta. */
    @BeforeEach
    void escenarioNormal() {
        when(catalogo.productos(null, null, true)).thenReturn(List.of(producto(1, "ARR-500", "Arroz"), producto(2, "ACE-1L", "Aceite")));
        when(inventario.existencias(null, null)).thenReturn(List.of(existencia(1, 1, 400), existencia(1, 2, 200), existencia(2, 1, 50)));
        when(inventario.alertas()).thenReturn(List.of(resumenDeStock(2, "Aceite", 50, 100, 500)));
        when(inventario.mensual(6)).thenReturn(List.of(new SerieMensualDto("2026-11", 300, 120), new SerieMensualDto("2026-12", 350, 40)));
        when(despachos.resumen()).thenReturn(resumenDeDespachos(1, 2, 3, 0, 0, 0));
        when(despachos.listar(null)).thenReturn(List.of(despachoEnLista(7, "EN_RUTA", null), despachoEnLista(6, "ENTREGADO", null)));
        when(usuarios.listar()).thenReturn(List.of(usuario(1, "admin", true, false), usuario(2, "ana", true, false)));
    }

    @SuppressWarnings("unchecked")
    private static List<Kpi> cifras(MvcResult resultado) {
        return (List<Kpi>) resultado.getModelAndView().getModel().get("kpis");
    }

    private static Kpi cifra(MvcResult resultado, String titulo) {
        return cifras(resultado).stream().filter(k -> k.titulo().equals(titulo)).findFirst()
                .orElseThrow(() -> new AssertionError("No hay una cifra llamada '" + titulo + "'"));
    }

    // ------------------------------------------------------------------ lo que ve cada rol

    @Test
    @DisplayName("El administrador ve las cuatro cifras con datos reales, la gráfica, lo que hay que reponer y los despachos abiertos")
    void administradorVeElPulsoDeLaOperacion() throws Exception {
        MvcResult resultado = mvc.perform(get("/principal").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("principal"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Movimiento de inventario")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Despachos activos")))
                .andReturn();

        assertThat(cifra(resultado, "Productos activos").valor()).isEqualTo(2L);
        assertThat(cifra(resultado, "Unidades en bodega").valor()).isEqualTo(650L);
        assertThat(cifra(resultado, "Unidades en bodega").pie()).isEqualTo("repartidas en 2 bodegas");
        assertThat(cifra(resultado, "Por reponer").valor()).isEqualTo(1L);
        assertThat(cifra(resultado, "Por reponer").color()).isEqualTo("rojo");
        assertThat(cifra(resultado, "Despachos en ruta").valor()).isEqualTo(2L);
        assertThat(cifra(resultado, "Despachos en ruta").pie()).isEqualTo("1 pendiente por salir");

        // Solo se listan los despachos abiertos: el entregado no aparece.
        String pagina = resultado.getResponse().getContentAsString();
        assertThat(pagina).contains("DSP-00007").doesNotContain("DSP-00006");
        // El administrador tiene además el acceso a usuarios, con su resumen.
        assertThat(pagina).contains("Usuarios y roles").contains("2 activos");
    }

    @Test
    @DisplayName("La gráfica recibe los meses en español y las unidades de entradas y salidas")
    void laGraficaTraeLosDatosDeLosMeses() throws Exception {
        MvcResult resultado = mvc.perform(get("/principal").with(user("coord").roles("COORDINADOR"))).andReturn();

        String json = (String) resultado.getModelAndView().getModel().get("grafico");
        assertThat(json).contains("\"etiquetas\":[\"Nov\",\"Dic\"]")
                .contains("\"nombre\":\"Entradas\"").contains("\"valores\":[300,350]")
                .contains("\"nombre\":\"Salidas\"").contains("\"valores\":[120,40]");
    }

    @Test
    @DisplayName("El auxiliar de bodega ve las cifras y los accesos de bodega, pero no «Nuevo despacho» ni usuarios")
    void auxiliarNoVeLoQueNoPuedeUsar() throws Exception {
        String pagina = mvc.perform(get("/principal").with(user("aux").roles("AUXILIAR_BODEGA")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Registrar entrada").contains("Transferir stock")
                .doesNotContain("Nuevo despacho").doesNotContain("Usuarios y roles");
        verifyNoInteractions(usuarios);
    }

    @Test
    @DisplayName("El transportador solo ve sus despachos: no se consulta catálogo, inventario ni usuarios")
    void transportadorSoloVeLoSuyo() throws Exception {
        when(despachos.resumen()).thenReturn(resumenDeDespachos(1, 1, 5, 2, 0, 0));

        MvcResult resultado = mvc.perform(get("/principal").with(user("tomas").roles("TRANSPORTADOR")))
                .andExpect(status().isOk()).andReturn();

        assertThat(cifras(resultado)).extracting(Kpi::titulo).containsExactly("Por recoger", "En ruta", "Entregados", "Devueltos");
        assertThat(cifra(resultado, "Entregados").valor()).isEqualTo(5L);
        assertThat(cifra(resultado, "Devueltos").color()).isEqualTo("rojo");
        assertThat(resultado.getResponse().getContentAsString()).contains("Mis entregas activas").contains("Mis despachos");
        verifyNoInteractions(catalogo, inventario, usuarios);
    }

    @Test
    @DisplayName("Una cuenta sin rol ve el aviso para pedir uno y no dispara ninguna consulta")
    void cuentaSinRolVeElAviso() throws Exception {
        String pagina = mvc.perform(get("/principal").with(user("nuevo").roles("USER")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("todavía no tiene un rol asignado");
        verifyNoInteractions(catalogo, inventario, despachos, usuarios);
    }

    @Test
    @DisplayName("El administrador ve un aviso cuando hay cuentas bloqueadas")
    void avisoDeCuentasBloqueadas() throws Exception {
        when(usuarios.listar()).thenReturn(List.of(usuario(1, "admin", true, false), usuario(2, "ana", true, true)));

        String pagina = mvc.perform(get("/principal").with(user("admin").roles("ADMIN")))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("1 cuenta está bloqueada");
    }

    @Test
    @DisplayName("Un despacho a medias (por confirmar) se avisa en el tablero")
    void avisoDeDespachosPorConfirmar() throws Exception {
        when(despachos.listar(null)).thenReturn(List.of(despachoEnLista(7, "PENDIENTE", "SALIDA")));

        String pagina = mvc.perform(get("/principal").with(user("coord").roles("COORDINADOR")))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("1 despacho está").contains("Por confirmar");
    }

    // ------------------------------------------------------------------ cuando un módulo no responde

    @Test
    @DisplayName("Si inventario no responde, solo se apagan sus bloques: las demás cifras siguen y no se insiste con inventario")
    void inventarioCaidoNoTumbaElTablero() throws Exception {
        when(inventario.existencias(null, null)).thenThrow(new ServicioNoDisponibleException("inventario", new ConnectException("rechazada")));

        MvcResult resultado = mvc.perform(get("/principal").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andReturn();

        // Lo que depende de inventario queda apagado (valor nulo = "no se pudo saber", no cero)...
        assertThat(cifra(resultado, "Unidades en bodega").valor()).isNull();
        assertThat(cifra(resultado, "Por reponer").valor()).isNull();
        Map<String, Object> modelo = resultado.getModelAndView().getModel();
        assertThat(modelo).containsKeys("graficoError", "reponerError").doesNotContainKeys("grafico", "reponer");
        // ...y lo demás sigue funcionando.
        assertThat(cifra(resultado, "Productos activos").valor()).isEqualTo(2L);
        assertThat(cifra(resultado, "Despachos en ruta").valor()).isEqualTo(2L);
        assertThat(modelo).containsKey("despachosActivos");
        // Tras el primer fallo no se vuelve a llamar a inventario durante esta carga: un módulo lento no multiplica la espera.
        verify(inventario, never()).alertas();
        verify(inventario, never()).mensual(anyInt());
    }

    @Test
    @DisplayName("Si despachos devuelve un error, solo se apaga su cifra y su tabla")
    void despachosConErrorSoloApagaSuBloque() throws Exception {
        when(despachos.resumen()).thenThrow(new ApiException(503, "SERVICIO_NO_DISPONIBLE", "Inventario no responde.", null));
        when(despachos.listar(null)).thenThrow(new ApiException(503, "SERVICIO_NO_DISPONIBLE", "Inventario no responde.", null));

        MvcResult resultado = mvc.perform(get("/principal").with(user("coord").roles("COORDINADOR")))
                .andExpect(status().isOk()).andReturn();

        assertThat(cifra(resultado, "Despachos en ruta").valor()).isNull();
        assertThat(resultado.getModelAndView().getModel()).containsKey("despachosError");
        assertThat(cifra(resultado, "Unidades en bodega").valor()).isEqualTo(650L);
    }

    @Test
    @DisplayName("Una sesión vencida no se confunde con un módulo caído: lleva al inicio de sesión")
    void sesionVencidaVuelveAlLogin() throws Exception {
        when(catalogo.productos(null, null, true)).thenThrow(new SesionExpiradaException());

        mvc.perform(get("/principal").with(user("admin").roles("ADMIN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expirada"));
    }

    // ------------------------------------------------------------------ la gráfica por sí sola

    @Test
    @DisplayName("graficoDeMovimientos arma el JSON que lee js/grafico.js: barras de entradas y área de salidas")
    void jsonDeLaGrafica() {
        String json = PrincipalController.graficoDeMovimientos(List.of(new SerieMensualDto("2026-01", 10, 4)));

        assertThat(json).isEqualTo("{\"etiquetas\":[\"Ene\"],\"tituloEje\":\"Unidades\","
                + "\"vacio\":\"Todavía no hay movimientos en estos meses\","
                + "\"series\":[{\"nombre\":\"Entradas\",\"tipo\":\"barra\",\"valores\":[10]},"
                + "{\"nombre\":\"Salidas\",\"tipo\":\"area\",\"valores\":[4]}]}");
    }
}
