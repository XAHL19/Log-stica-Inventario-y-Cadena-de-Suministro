package co.edu.unipacifico.logistica.despachos.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.despachos.cliente.SolicitudOperacion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * El ciclo de vida de un despacho por la API: crear, reasignar, dar salida, entregar, devolver y cancelar.
 * Cada prueba dice qué se espera y lo comprueba contra la respuesta real del servicio completo.
 */
class DespachosApiTest extends PruebaApiBase {

    // ------------------------------------------------------------------ crear

    @Test
    @DisplayName("Crear: asigna número, calcula totales con IVA 19 % y queda PENDIENTE sin mover stock")
    void crearAsignaNumeroYTotales() throws Exception {
        // 10 de arroz al precio del catálogo (2.500) + 5 de aceite a un precio pactado de 10.000
        String cuerpo = despachoJson(1, BODEGA, 4, linea(1, 10), lineaConPrecio(2, 5, "10000"));

        enviar(COORDINADOR, "/api/despachos", cuerpo)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/despachos/")))
                .andExpect(jsonPath("$.numero").value("DSP-00001"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.clienteNombre").value("Supermercado La Bahía"))
                .andExpect(jsonPath("$.bodegaNombre").value("Bodega Buenaventura"))
                .andExpect(jsonPath("$.transportadorLogin").value("tomas"))
                .andExpect(jsonPath("$.transportadorNombre").value("Tomás Transportador"))
                .andExpect(jsonPath("$.lineas", hasSize(2)))
                .andExpect(jsonPath("$.lineas[0].precioUnitario").value(2500.00))
                .andExpect(jsonPath("$.lineas[1].subtotal").value(50000.00))
                .andExpect(jsonPath("$.subtotal").value(75000.00))
                .andExpect(jsonPath("$.iva").value(14250.00))
                .andExpect(jsonPath("$.total").value(89250.00))
                .andExpect(jsonPath("$.usuario").value("carlos"))
                .andExpect(jsonPath("$.seguimiento", hasSize(1)))
                .andExpect(jsonPath("$.seguimiento[0].estado").value("PENDIENTE"));

        // Crear el despacho NO toca el stock: eso ocurre al dar salida.
        verify(inventario, never()).registrarOperacion(any());
    }

    @Test
    @DisplayName("Crear dos despachos: los números son consecutivos")
    void numerosConsecutivos() throws Exception {
        long primero = crearDespacho();
        long segundo = crearDespacho();

        estadoActual(primero).andExpect(jsonPath("$.numero").value("DSP-00001"));
        estadoActual(segundo).andExpect(jsonPath("$.numero").value("DSP-00002"));
    }

    @Test
    @DisplayName("Crear con una fecha futura se rechaza con 400 y el mismo mensaje del formulario del portal")
    void fechaFuturaSeRechaza() throws Exception {
        String manana = java.time.LocalDate.now().plusDays(1).toString();
        String cuerpo = despachoJson(1, BODEGA, 4, linea(1, 1)).replace("{\"clienteId\"", "{\"fecha\":\"" + manana + "\",\"clienteId\"");

        enviar(COORDINADOR, "/api/despachos", cuerpo)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.fecha").value("La fecha no puede ser futura"));
    }

    @Test
    @DisplayName("Crear con la fecha de hoy se acepta")
    void fechaDeHoySeAcepta() throws Exception {
        String hoy = java.time.LocalDate.now().toString();
        String cuerpo = despachoJson(1, BODEGA, 4, linea(1, 1)).replace("{\"clienteId\"", "{\"fecha\":\"" + hoy + "\",\"clienteId\"");

        enviar(COORDINADOR, "/api/despachos", cuerpo).andExpect(status().isCreated());
    }

    // ------------------------------------------------------------------ dar salida

    @Test
    @DisplayName("Dar salida: pide a inventario el DESPACHO con su clave, y el despacho pasa a EN_RUTA")
    void darSalida() throws Exception {
        long id = crearDespacho();

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.pendienteConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.fechaSalida").isNotEmpty())
                .andExpect(jsonPath("$.seguimiento", hasSize(2)))
                .andExpect(jsonPath("$.seguimiento[1].detalle").value("Salió de Bodega Buenaventura"))
                .andExpect(jsonPath("$.seguimiento[1].usuario").value("laura"));

        ArgumentCaptor<SolicitudOperacion> captura = ArgumentCaptor.forClass(SolicitudOperacion.class);
        verify(inventario).registrarOperacion(captura.capture());
        SolicitudOperacion pedida = captura.getValue();
        org.junit.jupiter.api.Assertions.assertEquals("DSP-00001-SALIDA", pedida.clave());
        org.junit.jupiter.api.Assertions.assertEquals("DESPACHO", pedida.concepto());
        org.junit.jupiter.api.Assertions.assertEquals(BODEGA, pedida.bodegaId());
        org.junit.jupiter.api.Assertions.assertEquals("Despacho DSP-00001", pedida.referencia());
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.List.of(new SolicitudOperacion.Linea(1L, 10), new SolicitudOperacion.Linea(2L, 5)),
                pedida.lineas());
    }

    @Test
    @DisplayName("Dar salida dos veces: la segunda no vuelve a llamar a inventario (la orden es idempotente)")
    void darSalidaRepetida() throws Exception {
        long id = crearDespacho();

        enviar(ADMIN, "/api/despachos/" + id + "/salida").andExpect(status().isOk());
        enviar(ADMIN, "/api/despachos/" + id + "/salida")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_RUTA"))
                .andExpect(jsonPath("$.seguimiento", hasSize(2)));   // sin una segunda línea de "salió"

        verify(inventario, times(1)).registrarOperacion(any());
    }

    // ------------------------------------------------------------------ entregar

    @Test
    @DisplayName("Entregar: EN_RUTA pasa a ENTREGADO y queda la fecha y la observación")
    void entregar() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());

        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/entrega", "{\"nota\":\"Recibió el administrador\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENTREGADO"))
                .andExpect(jsonPath("$.fechaEntrega").isNotEmpty())
                .andExpect(jsonPath("$.seguimiento", hasSize(3)))
                .andExpect(jsonPath("$.seguimiento[2].detalle").value("Recibió el administrador"))
                .andExpect(jsonPath("$.seguimiento[2].usuario").value("tomas"));

        // Entregar no mueve stock: solo hubo la llamada de la salida.
        verify(inventario, times(1)).registrarOperacion(any());
    }

    @Test
    @DisplayName("Entregar sin observación deja el texto por defecto, y sin cuerpo en la petición")
    void entregarSinObservacion() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());

        enviar(COORDINADOR, "/api/despachos/" + id + "/entrega")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seguimiento[2].detalle").value("Entregado al cliente"));
    }

    @Test
    @DisplayName("Entregar un despacho que no ha salido: 422 con el motivo")
    void entregarPendiente() throws Exception {
        long id = crearDespacho();

        enviar(COORDINADOR, "/api/despachos/" + id + "/entrega")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"))
                .andExpect(jsonPath("$.detail").value(
                        "No se puede marcar como entregado: el despacho DSP-00001 está pendiente y debe estar en ruta."));
    }

    // ------------------------------------------------------------------ devolver

    @Test
    @DisplayName("Devolver: exige el motivo, pide la DEVOLUCION a inventario y el despacho queda DEVUELTO")
    void devolver() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());

        // Sin motivo no se puede: es el único dato que explica por qué la mercancía volvió.
        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/devolucion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("nota"));

        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"El cliente no estaba\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DEVUELTO"))
                .andExpect(jsonPath("$.motivoDevolucion").value("El cliente no estaba"))
                .andExpect(jsonPath("$.seguimiento[2].detalle").value(
                        "Devuelto: El cliente no estaba. La mercancía regresó a Bodega Buenaventura"));

        ArgumentCaptor<SolicitudOperacion> captura = ArgumentCaptor.forClass(SolicitudOperacion.class);
        verify(inventario, times(2)).registrarOperacion(captura.capture());
        SolicitudOperacion devolucion = captura.getAllValues().get(1);
        org.junit.jupiter.api.Assertions.assertEquals("DSP-00001-DEVOLUCION", devolucion.clave());
        org.junit.jupiter.api.Assertions.assertEquals("DEVOLUCION", devolucion.concepto());
        org.junit.jupiter.api.Assertions.assertEquals("Devolución despacho DSP-00001", devolucion.referencia());
    }

    @Test
    @DisplayName("Devolver un despacho pendiente: 422 (nada salió de la bodega, no hay qué devolver)")
    void devolverPendiente() throws Exception {
        long id = crearDespacho();

        enviar(COORDINADOR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"x\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("debe estar en ruta")));
        verify(inventario, never()).registrarOperacion(any());
    }

    // ------------------------------------------------------------------ cancelar

    @Test
    @DisplayName("Cancelar un despacho pendiente: queda CANCELADO y no toca inventario")
    void cancelar() throws Exception {
        long id = crearDespacho();

        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion", "{\"nota\":\"El cliente cambió el pedido\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"))
                .andExpect(jsonPath("$.seguimiento[1].detalle").value("El cliente cambió el pedido"));

        verify(inventario, never()).registrarOperacion(any());
    }

    @Test
    @DisplayName("Un despacho que ya salió no se puede cancelar; uno cancelado no se puede despachar")
    void transicionesProhibidas() throws Exception {
        long enRuta = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + enRuta + "/salida").andExpect(status().isOk());
        enviar(COORDINADOR, "/api/despachos/" + enRuta + "/cancelacion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(
                        "No se puede cancelar: el despacho DSP-00001 está en ruta y debe estar pendiente."));

        long cancelado = crearDespacho();
        enviar(COORDINADOR, "/api/despachos/" + cancelado + "/cancelacion").andExpect(status().isOk());
        enviar(AUXILIAR, "/api/despachos/" + cancelado + "/salida")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(
                        "No se puede dar salida: el despacho DSP-00002 está cancelado y debe estar pendiente."));
        // Solo se pidió la salida del primero: el segundo nunca llegó a inventario.
        verify(inventario, times(1)).registrarOperacion(any());
    }

    @Test
    @DisplayName("Un despacho entregado es final: no admite más cambios")
    void estadoFinal() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida");
        enviar(COORDINADOR, "/api/despachos/" + id + "/entrega").andExpect(status().isOk());

        enviar(COORDINADOR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"tarde\"}")
                .andExpect(status().isUnprocessableContent());
        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isUnprocessableContent());
        estadoActual(id).andExpect(jsonPath("$.estado").value("ENTREGADO"));
    }

    // ------------------------------------------------------------------ reasignar

    @Test
    @DisplayName("Reasignar el transportador mientras está pendiente; después de salir ya no")
    void reasignar() throws Exception {
        long id = crearDespacho();

        enviar(COORDINADOR, "/api/despachos/" + id + "/asignacion", "{\"transportadorId\":5,\"vehiculo\":\"ABC-123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transportadorLogin").value("paula"))
                .andExpect(jsonPath("$.vehiculo").value("ABC-123"))
                .andExpect(jsonPath("$.seguimiento[1].detalle").value("Asignado a Paula Ruta — vehículo ABC-123"));

        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());
        enviar(COORDINADOR, "/api/despachos/" + id + "/asignacion", "{\"transportadorId\":4}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("debe estar pendiente")));
    }

    @Test
    @DisplayName("Reasignar a alguien que no es un transportador activo: 422 sobre el campo")
    void reasignarAUsuarioInvalido() throws Exception {
        long id = crearDespacho();

        enviar(COORDINADOR, "/api/despachos/" + id + "/asignacion", "{\"transportadorId\":99}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("transportadorId"));
    }

    // ------------------------------------------------------------------ consultas

    @Test
    @DisplayName("Listar con filtro de estado y resumen por estado")
    void listarYResumen() throws Exception {
        long primero = crearDespacho();
        crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + primero + "/salida").andExpect(status().isOk());

        consultar(ADMIN, "/api/despachos")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].numero").value("DSP-00002"));   // el más reciente primero
        consultar(ADMIN, "/api/despachos?estado=EN_RUTA")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].numero").value("DSP-00001"))
                .andExpect(jsonPath("$[0].estadoEtiqueta").value("En ruta"));
        consultar(ADMIN, "/api/despachos?estado=PENDIENTE").andExpect(jsonPath("$", hasSize(1)));
        consultar(ADMIN, "/api/despachos?estado=ENTREGADO").andExpect(jsonPath("$", hasSize(0)));
        consultar(ADMIN, "/api/despachos?estado=inventado")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("estado"));

        consultar(ADMIN, "/api/despachos/resumen")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.pendientes").value(1))
                .andExpect(jsonPath("$.enRuta").value(1))
                .andExpect(jsonPath("$.entregados").value(0))
                .andExpect(jsonPath("$.porConfirmar").value(0));
    }

    @Test
    @DisplayName("Consultar un despacho que no existe: 404")
    void noExiste() throws Exception {
        consultar(ADMIN, "/api/despachos/9999")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_ENCONTRADO"));
    }

    // ------------------------------------------------------------------ validación al crear

    @Test
    @DisplayName("Crear con el cuerpo vacío: 400 con un error por cada campo obligatorio")
    void validacionDeCampos() throws Exception {
        enviar(COORDINADOR, "/api/despachos", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.clienteId").value("Seleccione el cliente"))
                .andExpect(jsonPath("$.errores.bodegaId").value("Seleccione la bodega de origen"))
                .andExpect(jsonPath("$.errores.direccionEntrega").value("La dirección de entrega es obligatoria"))
                .andExpect(jsonPath("$.errores.transportadorId").value("Asigne el transportador"))
                .andExpect(jsonPath("$.errores.lineas").value("Agregue al menos un producto al despacho"));
    }

    @Test
    @DisplayName("Crear con una línea inválida: el error dice qué fila y qué campo")
    void validacionDeLineas() throws Exception {
        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, "{\"cantidad\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores['lineas[0].productoId']").value("Seleccione el producto en cada fila"))
                .andExpect(jsonPath("$.errores['lineas[0].cantidad']").value("La cantidad debe ser mayor que cero"));
    }

    @Test
    @DisplayName("Crear con un JSON mal formado: 400 CUERPO_INVALIDO")
    void jsonMalFormado() throws Exception {
        enviar(COORDINADOR, "/api/despachos", "{esto no es json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CUERPO_INVALIDO"));
    }

    @Test
    @DisplayName("Crear con cliente, bodega, transportador o producto inválidos: 422 sobre el campo correcto")
    void referenciasInvalidas() throws Exception {
        enviar(COORDINADOR, "/api/despachos", despachoJson(2, BODEGA, 4, linea(1, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("clienteId"))
                .andExpect(jsonPath("$.detail").value("El cliente no existe o está inactivo"));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, 2, 4, linea(1, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("bodegaId"));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 99, linea(1, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("transportadorId"))
                .andExpect(jsonPath("$.detail").value("El usuario elegido no es un transportador activo"));

        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(1, 1), linea(3, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("lineas[1].productoId"))
                .andExpect(jsonPath("$.detail").value("El producto de la fila 2 no existe o está inactivo"));

        // Ninguno de los intentos fallidos dejó un despacho a medias ni gastó un número.
        org.junit.jupiter.api.Assertions.assertEquals(0, despachos.count());
        estadoActual(crearDespacho()).andExpect(jsonPath("$.numero").value("DSP-00001"));
    }

    @Test
    @DisplayName("Crear un pedido mayor que el stock de la bodega: 422 en la fila que se pasa, con las cifras")
    void existenciasInsuficientes() throws Exception {
        // La bodega tiene 100 de arroz: la segunda fila lleva el total pedido a 130.
        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(1, 80), linea(1, 50)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("lineas[1].cantidad"))
                .andExpect(jsonPath("$.detail").value(
                        "Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 100, solicitado 130."));

        // Un producto del que no hay nada (el aceite sí tiene 50, pero pedimos 51).
        enviar(COORDINADOR, "/api/despachos", despachoJson(1, BODEGA, 4, linea(2, 51)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("disponible 50, solicitado 51")));
    }
}
