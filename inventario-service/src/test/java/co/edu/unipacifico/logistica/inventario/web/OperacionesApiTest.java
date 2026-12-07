package co.edu.unipacifico.logistica.inventario.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.inventario.config.Roles;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.excepcion.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.inventario.servicio.OperacionService;
import co.edu.unipacifico.logistica.inventario.servicio.SalidaService;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.SalidaSolicitud;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

/**
 * Pruebas de POST /api/operaciones (lo que despachos-service le pide a inventario) y de la concurrencia.
 *
 * Lo que se demuestra aquí es la parte "de sistemas distribuidos" del servicio: repetir una petición no mueve el
 * stock dos veces (idempotencia), una operación fallida no deja rastro y, aunque lleguen muchas peticiones a la
 * vez, nunca se entrega más mercancía de la que hay.
 */
class OperacionesApiTest extends PruebaApiBase {

    @Autowired private OperacionService operacionService;
    @Autowired private SalidaService salidaService;

    @Test
    @DisplayName("Un despacho saca la mercancía; repetir la MISMA petición devuelve el mismo resultado sin sacarla otra vez")
    void despachoEsIdempotente() throws Exception {
        ponerStock(buenaventura, 1, 100);
        String peticion = operacionJson("DESP-1-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 30));

        enviar(AUXILIAR, "/api/operaciones", peticion)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repetida").value(false))
                .andExpect(jsonPath("$.bodegaNombre").value("Bodega Buenaventura"))
                .andExpect(jsonPath("$.lineas[0].productoCodigo").value("ARR-500"))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(30))
                .andExpect(jsonPath("$.lineas[0].saldo").value(70));
        assertThat(stock(buenaventura, 1)).isEqualTo(70);

        // Segunda vez, misma clave: 200 y el mismo resultado; el stock no se toca.
        enviar(AUXILIAR, "/api/operaciones", peticion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repetida").value(true))
                .andExpect(jsonPath("$.lineas[0].saldo").value(70));
        assertThat(stock(buenaventura, 1)).isEqualTo(70);

        // En el kardex quedó UNA sola fila de despacho, marcada con la clave.
        var kardex = movimientos.buscar(1L, null, null, Movimiento.DESPACHO, null, null, PageRequest.of(0, 10));
        assertThat(kardex).singleElement().satisfies(m -> {
            assertThat(m.getOperacionClave()).isEqualTo("DESP-1-SALIDA");
            assertThat(m.getReferencia()).isEqualTo("Despacho DES-00001");
        });
        assertThat(operaciones.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Reusar una clave para pedir algo distinto se rechaza con 409 (no se devuelve un resultado ajeno)")
    void claveReutilizada() throws Exception {
        ponerStock(buenaventura, 1, 100);
        enviar(AUXILIAR, "/api/operaciones",
                operacionJson("DESP-2-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 10)))
                .andExpect(status().isCreated());

        enviar(AUXILIAR, "/api/operaciones",
                operacionJson("DESP-2-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 99)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DUPLICADO"))
                .andExpect(jsonPath("$.campo").value("clave"));

        enviar(AUXILIAR, "/api/operaciones",
                operacionJson("DESP-2-SALIDA", "DEVOLUCION", buenaventura.getId(), lineaCantidad(1, 10)))
                .andExpect(status().isConflict());

        assertThat(stock(buenaventura, 1)).isEqualTo(90);   // solo se aplicó la primera
    }

    @Test
    @DisplayName("Si no hay stock la operación falla con 422, no deja rastro y la clave queda libre para reintentar")
    void operacionSinStock() throws Exception {
        ponerStock(buenaventura, 1, 10);
        String peticion = operacionJson("DESP-3-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 50));

        enviar(AUXILIAR, "/api/operaciones", peticion)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(
                        "Existencias insuficientes de Arroz 500 g en Bodega Buenaventura: disponible 10, solicitado 50."));
        assertThat(stock(buenaventura, 1)).isEqualTo(10);
        assertThat(operaciones.count()).isZero();   // la clave NO se consumió

        // Llega más mercancía y se reintenta con la misma clave: ahora sí.
        ponerStock(buenaventura, 1, 100);
        enviar(AUXILIAR, "/api/operaciones", peticion)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas[0].saldo").value(60));
    }

    @Test
    @DisplayName("El transportador puede reportar una devolución, pero no sacar mercancía de la bodega")
    void permisosPorConcepto() throws Exception {
        ponerStock(buenaventura, 1, 10);

        enviar(TRANSPORTADOR, "/api/operaciones",
                operacionJson("DESP-4-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 5)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        assertThat(stock(buenaventura, 1)).isEqualTo(10);

        enviar(TRANSPORTADOR, "/api/operaciones",
                operacionJson("DESP-4-DEVOLUCION", "DEVOLUCION", buenaventura.getId(), lineaCantidad(1, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas[0].saldo").value(15));
        assertThat(stock(buenaventura, 1)).isEqualTo(15);

        // Un usuario sin rol de trabajo ni siquiera llega al servicio.
        enviar(como("sinrol", "ROLE_USER"), "/api/operaciones",
                operacionJson("DESP-4-X", "DEVOLUCION", buenaventura.getId(), lineaCantidad(1, 1)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Una operación ya hecha se reconoce aunque el catálogo esté caído; una nueva espera al catálogo (503)")
    void catalogoCaidoEnOperacion() throws Exception {
        ponerStock(buenaventura, 1, 100);
        String hecha = operacionJson("DESP-5-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 10));
        enviar(AUXILIAR, "/api/operaciones", hecha).andExpect(status().isCreated());

        when(catalogo.productos(anyCollection()))
                .thenThrow(new ServicioNoDisponibleException("catalogo", "El módulo de catálogo no responde.", null));

        // Repetir lo que ya se hizo no necesita al catálogo.
        enviar(AUXILIAR, "/api/operaciones", hecha)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repetida").value(true));

        // Una operación nueva sí lo necesita: se rechaza sin mover nada y se puede repetir después.
        enviar(AUXILIAR, "/api/operaciones",
                operacionJson("DESP-6-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(1, 10)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        assertThat(stock(buenaventura, 1)).isEqualTo(90);
        assertThat(operaciones.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Datos mal formados se rechazan con 400; un producto que no existe, con 422")
    void validacion() throws Exception {
        enviar(AUXILIAR, "/api/operaciones", """
                {"clave":" ","concepto":"REGALO","lineas":[]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.clave").value("La clave de la operación es obligatoria"))
                .andExpect(jsonPath("$.errores.concepto").value("El concepto debe ser DESPACHO o DEVOLUCION"))
                .andExpect(jsonPath("$.errores.bodegaId").value("Indique la bodega"))
                .andExpect(jsonPath("$.errores.lineas").value("Agregue al menos un producto"));

        enviar(AUXILIAR, "/api/operaciones",
                operacionJson("DESP-7-SALIDA", "DESPACHO", buenaventura.getId(), lineaCantidad(99, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("lineas[0].productoId"));
    }

    // ================================================================== concurrencia

    @Test
    @DisplayName("8 salidas simultáneas de 1 unidad con 5 en stock: salen exactamente 5 y el stock queda en 0")
    void salidasSimultaneasNoVendenDeMas() throws Exception {
        ponerStock(buenaventura, 1, 5);
        int hilos = 8;

        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch largada = new CountDownLatch(1);   // todos arrancan a la vez
        List<Future<Boolean>> resultados = new ArrayList<>();
        for (int i = 0; i < hilos; i++) {
            resultados.add(pool.submit(() -> {
                largada.await();
                try {
                    salidaService.registrar(new SalidaSolicitud("MERMA", buenaventura.getId(), null, "Prueba", null,
                            List.of(new LineaSolicitud(1L, 1))), "hilo");
                    return true;
                }
                catch (ReglaNegocioException sinStock) {
                    return false;
                }
            }));
        }
        largada.countDown();
        long exitosas = 0;
        for (Future<Boolean> resultado : resultados) {
            if (resultado.get(60, TimeUnit.SECONDS)) {
                exitosas++;
            }
        }
        pool.shutdown();

        assertThat(exitosas).isEqualTo(5);
        assertThat(stock(buenaventura, 1)).isZero();
        assertThat(salidas.count()).isEqualTo(5);
        // Los números de documento no se repitieron: SAL-00001 ... SAL-00005
        assertThat(salidas.findAll()).extracting("numero")
                .containsExactlyInAnyOrder("SAL-00001", "SAL-00002", "SAL-00003", "SAL-00004", "SAL-00005");
    }

    @Test
    @DisplayName("6 peticiones simultáneas con la MISMA clave: el stock se mueve una sola vez y todas reciben respuesta")
    void mismaClaveSimultanea() throws Exception {
        ponerStock(buenaventura, 1, 100);
        OperacionSolicitud solicitud = new OperacionSolicitud("DESP-8-SALIDA", "DESPACHO", buenaventura.getId(),
                "Despacho DES-00008", List.of(new LineaSolicitud(1L, 10)));
        int hilos = 6;

        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<OperacionRespuesta>> resultados = new ArrayList<>();
        for (int i = 0; i < hilos; i++) {
            resultados.add(pool.submit(() -> {
                largada.await();
                return operacionService.registrar(solicitud, "hilo", List.of(Roles.AUXILIAR_BODEGA));
            }));
        }
        largada.countDown();
        List<OperacionRespuesta> respuestas = new ArrayList<>();
        for (Future<OperacionRespuesta> resultado : resultados) {
            respuestas.add(resultado.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(stock(buenaventura, 1)).isEqualTo(90);                              // se sacó UNA vez
        assertThat(respuestas).filteredOn(r -> !r.repetida()).hasSize(1);              // una ejecutó...
        assertThat(respuestas).filteredOn(OperacionRespuesta::repetida).hasSize(hilos - 1);   // ...y el resto la reconoció
        assertThat(respuestas).allSatisfy(r -> assertThat(r.lineas().get(0).saldo()).isEqualTo(90));
        assertThat(operaciones.count()).isEqualTo(1);
    }
}
