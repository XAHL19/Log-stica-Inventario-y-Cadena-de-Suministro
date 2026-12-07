package co.edu.unipacifico.logistica.inventario.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.ServicioNoDisponibleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;

/**
 * Pruebas de la API de documentos: bodegas, entradas, salidas, transferencias y sus anulaciones.
 * Cada prueba dice qué se espera y comprueba tanto la respuesta como lo que quedó en la base de datos.
 */
class DocumentosApiTest extends PruebaApiBase {

    // ================================================================== bodegas

    @Test
    @DisplayName("Crear una bodega: 201, código en mayúsculas y duplicado rechazado con 409")
    void crearBodega() throws Exception {
        String cuerpo = """
                {"codigo":"bod-tum","nombre":"Bodega Tumaco","ciudad":"Tumaco","direccion":"Av. Principal 1",
                 "responsable":"Marta Caicedo","telefono":"3001234567"}
                """;
        enviar(COORDINADOR, "/api/bodegas", cuerpo)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/bodegas/")))
                .andExpect(jsonPath("$.codigo").value("BOD-TUM"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.unidades").value(0));

        enviar(COORDINADOR, "/api/bodegas", cuerpo.replace("bod-tum", "BOD-BUN"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DUPLICADO"))
                .andExpect(jsonPath("$.campo").value("codigo"));
    }

    @Test
    @DisplayName("Una bodega sin nombre ni ciudad se rechaza con 400 y un mensaje por campo")
    void bodegaInvalida() throws Exception {
        enviar(COORDINADOR, "/api/bodegas", "{\"codigo\":\"X\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.nombre").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errores.ciudad").value("La ciudad es obligatoria"));
    }

    @Test
    @DisplayName("Editar una bodega no deja usar el código de otra")
    void editarBodega() throws Exception {
        String cuerpo = """
                {"codigo":"BOD-CAL","nombre":"Bodega Buenaventura Norte","ciudad":"Buenaventura"}
                """;
        mvc.perform(put("/api/bodegas/" + buenaventura.getId()).with(COORDINADOR)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.campo").value("codigo"));

        mvc.perform(put("/api/bodegas/" + buenaventura.getId()).with(COORDINADOR)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo.replace("BOD-CAL", "BOD-BUN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Bodega Buenaventura Norte"));
    }

    @Test
    @DisplayName("Una bodega con mercancía no se puede desactivar; una vacía sí")
    void desactivarBodega() throws Exception {
        ponerStock(buenaventura, 1, 10);

        mvc.perform(patch("/api/bodegas/" + buenaventura.getId() + "/estado").with(COORDINADOR)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"))
                .andExpect(jsonPath("$.detail").value(containsString("10 unidades")));

        mvc.perform(patch("/api/bodegas/" + cali.getId() + "/estado").with(COORDINADOR)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @DisplayName("El auxiliar de bodega consulta bodegas pero no las crea; sin rol de trabajo no entra a nada")
    void permisosDeBodegas() throws Exception {
        mvc.perform(get("/api/bodegas").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        enviar(AUXILIAR, "/api/bodegas", "{\"codigo\":\"B\",\"nombre\":\"B\",\"ciudad\":\"C\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));

        mvc.perform(get("/api/bodegas").with(como("sinrol", "ROLE_USER")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/bodegas"))
                .andExpect(status().isUnauthorized());
    }

    // ================================================================== entradas

    @Test
    @DisplayName("Registrar una entrada: 201, número del servidor, totales con IVA y stock sumado")
    void registrarEntrada() throws Exception {
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(),
                lineaEntrada(1, 100, "1800.00"), lineaEntrada(2, 20, "7500.00")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/entradas/")))
                .andExpect(jsonPath("$.numero").value("ENT-00001"))
                .andExpect(jsonPath("$.estado").value("REGISTRADA"))
                .andExpect(jsonPath("$.proveedorNombre").value("Distribuidora del Pacífico S.A.S."))
                .andExpect(jsonPath("$.subtotal").value(330000.00))
                .andExpect(jsonPath("$.iva").value(62700.00))
                .andExpect(jsonPath("$.total").value(392700.00))
                .andExpect(jsonPath("$.usuario").value("laura"))
                .andExpect(jsonPath("$.lineas", hasSize(2)));

        assertThat(stock(buenaventura, 1)).isEqualTo(100);
        assertThat(stock(buenaventura, 2)).isEqualTo(20);

        // El kardex tiene una fila por línea, con el saldo y el usuario.
        var kardex = movimientos.buscar(null, buenaventura.getId(), null, null, null, null, PageRequest.of(0, 10));
        assertThat(kardex).hasSize(2);
        assertThat(kardex).allSatisfy(m -> {
            assertThat(m.getTipo()).isEqualTo(Movimiento.ENTRADA);
            assertThat(m.getConcepto()).isEqualTo(Movimiento.ENTRADA_PROVEEDOR);
            assertThat(m.getReferencia()).isEqualTo("Entrada ENT-00001");
            assertThat(m.getUsuario()).isEqualTo("laura");
        });
    }

    @Test
    @DisplayName("Los números de las entradas son consecutivos y el listado no trae las líneas")
    void consecutivosYListado() throws Exception {
        ponerStock(buenaventura, 1, 10);
        long segunda = idDe(enviar(AUXILIAR, "/api/entradas",
                entradaJson(1, buenaventura.getId(), lineaEntrada(2, 5, "7500.00")))
                .andExpect(jsonPath("$.numero").value("ENT-00002")));

        mvc.perform(get("/api/entradas").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].numero").value("ENT-00002"))
                .andExpect(jsonPath("$[0].lineas").doesNotExist());

        mvc.perform(get("/api/entradas/" + segunda).with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas", hasSize(1)))
                .andExpect(jsonPath("$.lineas[0].productoCodigo").value("ACE-1L"))
                .andExpect(jsonPath("$.lineas[0].subtotal").value(37500.00));

        mvc.perform(get("/api/entradas/999999").with(AUXILIAR))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_ENCONTRADO"));
    }

    @Test
    @DisplayName("Una entrada sin productos, con cantidad cero o costo negativo se rechaza con 400")
    void entradaInvalida() throws Exception {
        enviar(AUXILIAR, "/api/entradas", """
                {"proveedorId":1,"bodegaId":%d,"lineas":[]}
                """.formatted(buenaventura.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.lineas").value("Agregue al menos un producto"));

        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(), lineaEntrada(1, 0, "-5.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores['lineas[0].cantidad']").value("La cantidad debe ser mayor que cero"))
                .andExpect(jsonPath("$.errores['lineas[0].costoUnitario']").value("El costo unitario no puede ser negativo"));

        enviar(AUXILIAR, "/api/entradas", "{\"bodegaId\":1,\"lineas\":[{\"productoId\":1,\"cantidad\":1,\"costoUnitario\":1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.proveedorId").value("Seleccione el proveedor"));

        assertThat(entradas.count()).isZero();
    }

    @Test
    @DisplayName("Una entrada con un producto inactivo se rechaza con 422, dice la fila y no guarda nada")
    void entradaConProductoInactivo() throws Exception {
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(),
                lineaEntrada(1, 5, "1800.00"), lineaEntrada(3, 5, "100.00")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"))
                .andExpect(jsonPath("$.campo").value("lineas[1].productoId"))
                .andExpect(jsonPath("$.detail").value("El producto de la fila 2 no existe o está inactivo"));

        assertThat(entradas.count()).isZero();
        assertThat(existencias.count()).isZero();
        assertThat(movimientos.count()).isZero();
    }

    @Test
    @DisplayName("Una entrada con proveedor inactivo o bodega inactiva se rechaza y NO gasta el número")
    void entradaConReferenciasInvalidas() throws Exception {
        enviar(AUXILIAR, "/api/entradas", entradaJson(2, buenaventura.getId(), lineaEntrada(1, 5, "1800.00")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("proveedorId"));

        cali.cambiarEstado(false);
        bodegas.save(cali);
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, cali.getId(), lineaEntrada(1, 5, "1800.00")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("bodegaId"));

        // Los intentos fallidos no consumieron números: la primera entrada buena es la 00001.
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(), lineaEntrada(1, 5, "1800.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("ENT-00001"));
    }

    @Test
    @DisplayName("Si el catálogo no responde, la entrada se rechaza con 503, no guarda nada y se puede repetir")
    void catalogoCaido() throws Exception {
        when(catalogo.productos(anyCollection()))
                .thenThrow(new ServicioNoDisponibleException("catalogo", "El módulo de catálogo no responde.", null));

        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(), lineaEntrada(1, 5, "1800.00")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.servicio").value("catalogo"));
        assertThat(entradas.count()).isZero();
        assertThat(existencias.count()).isZero();

        // El catálogo vuelve (se borra el fallo simulado y se restablece su respuesta normal): la misma petición
        // funciona y la numeración empieza en 00001.
        reset(catalogo);
        configurarCatalogo();
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, buenaventura.getId(), lineaEntrada(1, 5, "1800.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("ENT-00001"));
    }

    @Test
    @DisplayName("Anular una entrada devuelve el stock; anularla otra vez se rechaza")
    void anularEntrada() throws Exception {
        long id = idDe(enviar(AUXILIAR, "/api/entradas",
                entradaJson(1, buenaventura.getId(), lineaEntrada(1, 40, "1800.00"))));

        // El auxiliar de bodega no puede anular: es decisión de ADMIN o COORDINADOR.
        enviar(AUXILIAR, "/api/entradas/" + id + "/anulacion").andExpect(status().isForbidden());

        enviar(COORDINADOR, "/api/entradas/" + id + "/anulacion")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
        assertThat(stock(buenaventura, 1)).isZero();

        enviar(COORDINADOR, "/api/entradas/" + id + "/anulacion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("La entrada ya está anulada."));
        assertThat(stock(buenaventura, 1)).isZero();
    }

    @Test
    @DisplayName("No se puede anular una entrada si parte de esa mercancía ya salió: no cambia nada")
    void anularEntradaConMercanciaVendida() throws Exception {
        long id = idDe(enviar(AUXILIAR, "/api/entradas",
                entradaJson(1, buenaventura.getId(), lineaEntrada(1, 40, "1800.00"))));
        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 30)))
                .andExpect(status().isCreated());

        enviar(COORDINADOR, "/api/entradas/" + id + "/anulacion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("ya salió de la bodega")));

        assertThat(stock(buenaventura, 1)).isEqualTo(10);
        mvc.perform(get("/api/entradas/" + id).with(AUXILIAR))
                .andExpect(jsonPath("$.estado").value("REGISTRADA"));
    }

    // ================================================================== salidas

    @Test
    @DisplayName("Registrar una salida baja el stock, deja el saldo en el kardex y usa el tipo como concepto")
    void registrarSalida() throws Exception {
        ponerStock(buenaventura, 1, 100);

        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 15)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("SAL-00001"))
                .andExpect(jsonPath("$.tipo").value("MERMA"))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(15))
                .andExpect(jsonPath("$.lineas[0].costoUnitario").doesNotExist());

        assertThat(stock(buenaventura, 1)).isEqualTo(85);
        var kardex = movimientos.buscar(1L, buenaventura.getId(), Movimiento.SALIDA, "MERMA", null, null,
                PageRequest.of(0, 5));
        assertThat(kardex).singleElement().satisfies(m -> {
            assertThat(m.getCantidad()).isEqualTo(15);
            assertThat(m.getSaldo()).isEqualTo(85);
            assertThat(m.getReferencia()).isEqualTo("Salida SAL-00001");
        });
    }

    @Test
    @DisplayName("Sin existencias suficientes la salida se rechaza con 422, el stock no cambia y el número no se gasta")
    void salidaSinStock() throws Exception {
        ponerStock(buenaventura, 1, 10);

        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 50)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(
                        "Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 10, solicitado 50."));

        assertThat(stock(buenaventura, 1)).isEqualTo(10);
        assertThat(salidas.count()).isZero();

        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("SAL-00001"));
    }

    @Test
    @DisplayName("Salida de varios productos: si uno no alcanza, no sale NINGUNO (todo o nada)")
    void salidaAtomica() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 3);

        enviar(AUXILIAR, "/api/salidas", salidaJson("CONSUMO_INTERNO", buenaventura.getId(), null,
                lineaCantidad(1, 10), lineaCantidad(2, 8)))
                .andExpect(status().isUnprocessableContent());

        assertThat(stock(buenaventura, 1)).isEqualTo(100);   // el primer producto tampoco salió
        assertThat(stock(buenaventura, 2)).isEqualTo(3);
        assertThat(movimientos.buscar(null, null, Movimiento.SALIDA, null, null, null, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    @DisplayName("Una venta exige un cliente activo; una merma no necesita cliente")
    void salidaPorVenta() throws Exception {
        ponerStock(buenaventura, 1, 100);

        enviar(AUXILIAR, "/api/salidas", salidaJson("VENTA", buenaventura.getId(), null, lineaCantidad(1, 5)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("clienteId"))
                .andExpect(jsonPath("$.detail").value("Una salida por venta debe indicar el cliente"));

        enviar(AUXILIAR, "/api/salidas", salidaJson("VENTA", buenaventura.getId(), 2L, lineaCantidad(1, 5)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("El cliente no existe o está inactivo"));

        enviar(AUXILIAR, "/api/salidas", salidaJson("VENTA", buenaventura.getId(), 1L, lineaCantidad(1, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteNombre").value("Supermercado La Bahía"));

        enviar(AUXILIAR, "/api/salidas", salidaJson("AJUSTE", buenaventura.getId(), null, lineaCantidad(1, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").doesNotExist());
    }

    @Test
    @DisplayName("Un tipo de salida desconocido se rechaza con 400")
    void tipoDeSalidaInvalido() throws Exception {
        enviar(AUXILIAR, "/api/salidas", salidaJson("REGALO", buenaventura.getId(), null, lineaCantidad(1, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.tipo").value("El tipo de salida no es válido"));
    }

    @Test
    @DisplayName("Anular una salida devuelve la mercancía a la bodega de la que salió")
    void anularSalida() throws Exception {
        ponerStock(buenaventura, 1, 100);
        long id = idDe(enviar(AUXILIAR, "/api/salidas",
                salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 30))));
        assertThat(stock(buenaventura, 1)).isEqualTo(70);

        enviar(COORDINADOR, "/api/salidas/" + id + "/anulacion")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
        assertThat(stock(buenaventura, 1)).isEqualTo(100);

        enviar(COORDINADOR, "/api/salidas/" + id + "/anulacion")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("La salida ya está anulada."));
        assertThat(stock(buenaventura, 1)).isEqualTo(100);
    }

    // ================================================================== transferencias

    @Test
    @DisplayName("Una transferencia saca de la bodega de origen, mete en la de destino y deja dos filas por producto")
    void transferir() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 20);

        enviar(AUXILIAR, "/api/transferencias", transferenciaJson(buenaventura.getId(), cali.getId(),
                lineaCantidad(1, 30), lineaCantidad(2, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("TRF-00001"))
                .andExpect(jsonPath("$.bodegaOrigenNombre").value("Bodega Buenaventura"))
                .andExpect(jsonPath("$.bodegaDestinoNombre").value("Bodega Cali"))
                .andExpect(jsonPath("$.lineas", hasSize(2)));

        assertThat(stock(buenaventura, 1)).isEqualTo(70);
        assertThat(stock(cali, 1)).isEqualTo(30);
        assertThat(stock(buenaventura, 2)).isEqualTo(15);
        assertThat(stock(cali, 2)).isEqualTo(5);

        var traslados = movimientos.buscar(null, null, null, Movimiento.TRANSFERENCIA, null, null, PageRequest.of(0, 20));
        assertThat(traslados).hasSize(4);
        assertThat(traslados).allSatisfy(m -> assertThat(m.getReferencia()).isEqualTo("Transferencia TRF-00001"));
    }

    @Test
    @DisplayName("Una transferencia es todo o nada: si un producto no alcanza, ninguno se mueve")
    void transferenciaAtomica() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 3);

        enviar(AUXILIAR, "/api/transferencias", transferenciaJson(buenaventura.getId(), cali.getId(),
                lineaCantidad(1, 30), lineaCantidad(2, 10)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("Aceite 1 L")));

        assertThat(stock(buenaventura, 1)).isEqualTo(100);
        assertThat(stock(cali, 1)).isZero();
        assertThat(transferencias.count()).isZero();
    }

    @Test
    @DisplayName("Transferir a la misma bodega o a una inactiva se rechaza con 422")
    void transferenciaInvalida() throws Exception {
        ponerStock(buenaventura, 1, 10);

        enviar(AUXILIAR, "/api/transferencias",
                transferenciaJson(buenaventura.getId(), buenaventura.getId(), lineaCantidad(1, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("bodegaDestinoId"));

        cali.cambiarEstado(false);
        bodegas.save(cali);
        enviar(AUXILIAR, "/api/transferencias",
                transferenciaJson(buenaventura.getId(), cali.getId(), lineaCantidad(1, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("bodegaDestinoId"));
    }
}
