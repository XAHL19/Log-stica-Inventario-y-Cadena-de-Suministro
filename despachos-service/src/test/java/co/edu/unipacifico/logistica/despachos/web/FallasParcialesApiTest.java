package co.edu.unipacifico.logistica.despachos.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.despachos.cliente.ResultadoOperacion;
import co.edu.unipacifico.logistica.despachos.cliente.SolicitudOperacion;
import co.edu.unipacifico.logistica.despachos.excepcion.ConflictoException;
import co.edu.unipacifico.logistica.despachos.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.despachos.excepcion.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.despachos.excepcion.SinPermisoException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * FALLAS PARCIALES: qué pasa cuando inventario (o el catálogo, o usuarios) no responde a mitad de una orden.
 *
 * Son las pruebas más importantes de este servicio, porque dar salida mueve stock en OTRO servicio y no hay una
 * transacción que cubra los dos. Lo que se demuestra:
 *   1. Si inventario dice que NO hizo nada, el despacho queda exactamente como estaba.
 *   2. Si no se sabe si lo hizo (respuesta perdida), el despacho queda "pendiente de confirmar" y solo admite repetir
 *      la MISMA orden, con la MISMA clave: así el stock se mueve una sola vez.
 *   3. Nunca hay reintentos automáticos: cada intento es una orden explícita de una persona.
 */
class FallasParcialesApiTest extends PruebaApiBase {

    private static ServicioNoDisponibleException inventarioNoRespondio(boolean respuestaPerdida) {
        return new ServicioNoDisponibleException("inventario", "El módulo de inventario no responde.",
                new HttpTimeoutException("request timed out"), respuestaPerdida);
    }

    // ------------------------------------------------------------------ inventario dice "no hice nada"

    @Test
    @DisplayName("Sin existencias al dar salida: 422, y el despacho queda PENDIENTE y sin marcas")
    void sinExistencias() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any())).thenThrow(new ReglaNegocioException(
                "Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 3, solicitado 10."));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("disponible 3, solicitado 10")));

        estadoActual(id)
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.seguimiento", hasSize(1)));
        // Como se sabe que no se movió nada, el despacho todavía se puede cancelar.
        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Inventario apagado (la orden ni siquiera llegó): 503, sin duda y sin marcas")
    void inventarioApagado() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any())).thenThrow(new ServicioNoDisponibleException("inventario",
                "El módulo de inventario no responde en este momento. No se movió ninguna mercancía.",
                new java.net.ConnectException("Connection refused")));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.servicio").value("inventario"))
                .andExpect(jsonPath("$.respuestaPerdida").value(false));

        estadoActual(id)
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()));
    }

    @Test
    @DisplayName("Inventario ocupado con las mismas existencias (409): no se movió nada, el despacho sigue igual")
    void inventarioOcupado() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any())).thenThrow(new ConflictoException(
                "Otra operación estaba modificando las mismas existencias. No se hizo ningún cambio: intente de nuevo."));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO"));
        estadoActual(id).andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()));
    }

    @Test
    @DisplayName("Inventario rechaza el permiso (403): el despacho sigue igual")
    void inventarioSinPermiso() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any())).thenThrow(new SinPermisoException("Su rol no permite mover mercancía."));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        estadoActual(id).andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()));
    }

    // ------------------------------------------------------------------ la respuesta se perdió: hay duda

    @Test
    @DisplayName("Respuesta perdida al dar salida: queda 'pendiente de confirmar'; repetir la orden la completa con la MISMA clave")
    void respuestaPerdidaYReintento() throws Exception {
        long id = crearDespacho();
        // Primer intento: no llega respuesta (¿inventario movió el stock? no se sabe). Segundo intento: funciona.
        when(inventario.registrarOperacion(any()))
                .thenThrow(inventarioNoRespondio(true))
                .thenAnswer(PruebaApiBase::operacionExitosa);

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.respuestaPerdida").value(true))
                .andExpect(jsonPath("$.detail").value(containsString("pendiente de confirmar")));

        // El despacho NO avanzó, pero dejó anotado que la salida quedó en el aire.
        estadoActual(id)
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.pendienteConfirmar").value("SALIDA"));
        consultar(ADMIN, "/api/despachos/resumen").andExpect(jsonPath("$.porConfirmar").value(1));

        // Mientras haya duda, solo se admite repetir ESA orden: no se puede cancelar ni reasignar.
        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("quedó sin confirmar")))
                .andExpect(jsonPath("$.detail").value(containsString("«Dar salida»")));
        enviar(COORDINADOR, "/api/despachos/" + id + "/asignacion", "{\"transportadorId\":5}")
                .andExpect(status().isUnprocessableContent());

        // Se repite la orden: ahora sí hay respuesta y todo queda consistente.
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.seguimiento", hasSize(2)));

        // Los dos intentos usaron EXACTAMENTE la misma clave: por eso inventario no puede mover el stock dos veces.
        ArgumentCaptor<SolicitudOperacion> captura = ArgumentCaptor.forClass(SolicitudOperacion.class);
        verify(inventario, times(2)).registrarOperacion(captura.capture());
        assertEquals("DSP-00001-SALIDA", captura.getAllValues().get(0).clave());
        assertEquals(captura.getAllValues().get(0), captura.getAllValues().get(1));
    }

    @Test
    @DisplayName("El reintento encuentra que inventario YA había movido el stock (repetida): el despacho se completa igual")
    void reintentoEncuentraLaOperacionYaHecha() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any()))
                .thenThrow(inventarioNoRespondio(true))
                .thenAnswer(llamada -> {
                    SolicitudOperacion s = llamada.getArgument(0);
                    return new ResultadoOperacion(s.clave(), s.concepto(), true);   // "ya lo hice la primera vez"
                });

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isServiceUnavailable());
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()));
    }

    @Test
    @DisplayName("Un 'sin existencias' en el REINTENTO borra la marca: ahora se sabe con certeza que no se movió nada")
    void reintentoRechazadoLimpiaLaMarca() throws Exception {
        long id = crearDespacho();
        when(inventario.registrarOperacion(any()))
                .thenThrow(inventarioNoRespondio(true))
                .thenThrow(new ReglaNegocioException("Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 2, solicitado 10."));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isServiceUnavailable());
        estadoActual(id).andExpect(jsonPath("$.pendienteConfirmar").value("SALIDA"));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isUnprocessableContent());
        estadoActual(id).andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()));
        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Respuesta perdida en la DEVOLUCIÓN: queda pendiente; entregar no se permite; repetir la devolución la completa")
    void devolucionConRespuestaPerdida() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());
        when(inventario.registrarOperacion(any()))
                .thenThrow(inventarioNoRespondio(true))
                .thenAnswer(PruebaApiBase::operacionExitosa);

        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"Local cerrado\"}")
                .andExpect(status().isServiceUnavailable());
        estadoActual(id)
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.pendienteConfirmar").value("DEVOLUCION"))
                .andExpect(jsonPath("$.motivoDevolucion").value(nullValue()));   // el motivo solo se guarda al confirmar

        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/entrega")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("«Registrar devolución»")));

        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"Local cerrado\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DEVUELTO"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.motivoDevolucion").value("Local cerrado"));
    }

    // ------------------------------------------------------------------ otros servicios caídos al crear

    @Test
    @DisplayName("Catálogo caído al crear: 503, no se guarda nada y el número no se gasta")
    void catalogoCaido() throws Exception {
        when(catalogo.cliente(anyLong())).thenThrow(new ServicioNoDisponibleException("catalogo",
                "El módulo de catálogo no responde en este momento. No se guardó nada.", null, false));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(1, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.servicio").value("catalogo"));
        assertEquals(0, despachos.count());

        // Cuando el catálogo vuelve, el primer despacho conserva el número 1.
        org.mockito.Mockito.reset(catalogo);
        configurarOtrosServicios();
        estadoActual(crearDespacho()).andExpect(jsonPath("$.numero").value("DSP-00001"));
    }

    @Test
    @DisplayName("Usuarios caído al crear: 503 y no se guarda nada")
    void usuariosCaido() throws Exception {
        when(usuarios.transportador(anyLong())).thenThrow(new ServicioNoDisponibleException("usuarios",
                "El módulo de usuarios y accesos no responde.", null, false));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(1, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.servicio").value("usuarios"));
        assertEquals(0, despachos.count());
    }

    @Test
    @DisplayName("Inventario caído al crear (no puede confirmar bodega ni existencias): 503 y no se guarda nada")
    void inventarioCaidoAlCrear() throws Exception {
        when(inventario.existenciasDeBodega(anyLong())).thenThrow(new ServicioNoDisponibleException("inventario",
                "El módulo de inventario no responde.", null, false));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(1, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.servicio").value("inventario"));
        assertEquals(0, despachos.count());
    }

    @Test
    @DisplayName("Los despachos ya creados se pueden CONSULTAR aunque los otros servicios estén caídos")
    void consultarConTodoCaido() throws Exception {
        long id = crearDespacho();
        when(catalogo.cliente(anyLong())).thenThrow(new ServicioNoDisponibleException("catalogo", "caído", null, false));
        when(usuarios.transportador(anyLong())).thenThrow(new ServicioNoDisponibleException("usuarios", "caído", null, false));
        when(inventario.bodega(anyLong())).thenThrow(new ServicioNoDisponibleException("inventario", "caído", null, false));

        // Las consultas solo usan la copia de los nombres que guarda este servicio en su propia base.
        consultar(ADMIN, "/api/despachos").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        estadoActual(id).andExpect(status().isOk()).andExpect(jsonPath("$.clienteNombre").value("Supermercado La Bahía"));
    }

    // ------------------------------------------------------------------ dos personas a la vez

    @Test
    @DisplayName("Dos personas dan salida al mismo despacho a la vez: una sola salida efectiva y ambas reciben EN_RUTA")
    void dosSalidasSimultaneas() throws Exception {
        long id = crearDespacho();
        // Se frena la llamada a inventario un instante para que las dos órdenes se solapen de verdad.
        doAnswer(llamada -> {
            Thread.sleep(150);
            return operacionExitosa(llamada);
        }).when(inventario).registrarOperacion(any());

        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Callable<String> orden = () -> {
                salida.await();
                return enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andReturn().getResponse().getContentAsString();
            };
            Future<String> primera = hilos.submit(orden);
            Future<String> segunda = hilos.submit(orden);
            salida.countDown();
            assertTrue(primera.get().contains("\"estado\":\"EN_RUTA\""), primera.get());
            assertTrue(segunda.get().contains("\"estado\":\"EN_RUTA\""), segunda.get());
        }
        finally {
            hilos.shutdownNow();
        }

        // Pase lo que pase en la red, el despacho solo salió una vez: un solo "Salió de..." en el seguimiento.
        estadoActual(id)
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.seguimiento", hasSize(2)));
        List<SolicitudOperacion> pedidas = capturarPedidos();
        // Si inventario recibió la orden dos veces, las dos llevaban la misma clave (y la segunda sería "repetida").
        assertEquals(1, pedidas.stream().map(SolicitudOperacion::clave).distinct().count());
    }

    private List<SolicitudOperacion> capturarPedidos() {
        ArgumentCaptor<SolicitudOperacion> captura = ArgumentCaptor.forClass(SolicitudOperacion.class);
        verify(inventario, org.mockito.Mockito.atLeastOnce()).registrarOperacion(captura.capture());
        return captura.getAllValues();
    }
}
