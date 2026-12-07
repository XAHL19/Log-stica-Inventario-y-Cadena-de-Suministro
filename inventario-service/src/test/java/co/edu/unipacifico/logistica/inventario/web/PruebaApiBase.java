package co.edu.unipacifico.logistica.inventario.web;

import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import co.edu.unipacifico.logistica.inventario.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.inventario.cliente.ClienteCatalogo;
import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.cliente.ProveedorCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.Consecutivo;
import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import co.edu.unipacifico.logistica.inventario.repositorio.BodegaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.ConsecutivoRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.EntradaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.ExistenciaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.MovimientoRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.OperacionRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.SalidaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.TransferenciaRepository;
import co.edu.unipacifico.logistica.inventario.config.Roles;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Base común de las pruebas de integración de la API de inventario.
 *
 * Arranca el servicio completo (seguridad, JPA, validación, manejo de errores) sobre una base H2 en memoria. Lo
 * único que se sustituye es el CLIENTE del catálogo (un doble de prueba), porque catalogo-service es otro proceso:
 * así se puede decidir qué productos, proveedores y clientes "existen" y también simular que el catálogo se cayó.
 *
 * Antes de cada prueba la base queda vacía, salvo dos bodegas y los contadores de numeración.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class PruebaApiBase {

    // ------------------------------------------------------------------ lo que "existe" en el catálogo de prueba

    static final ProductoCatalogo ARROZ = new ProductoCatalogo(1L, "ARR-500", "Arroz 500 g", "UND",
            new BigDecimal("1800.00"), 50, 500, true);
    static final ProductoCatalogo ACEITE = new ProductoCatalogo(2L, "ACE-1L", "Aceite 1 L", "LT",
            new BigDecimal("7500.00"), 30, 300, true);
    static final ProductoCatalogo DESCONTINUADO = new ProductoCatalogo(3L, "VIE-1", "Producto descontinuado", "UND",
            new BigDecimal("100.00"), 0, 0, false);

    // ------------------------------------------------------------------ usuarios simulados (token ya validado)

    static final RequestPostProcessor ADMIN = como("ana", Roles.ADMIN);
    static final RequestPostProcessor COORDINADOR = como("carlos", Roles.COORDINADOR);
    static final RequestPostProcessor AUXILIAR = como("laura", Roles.AUXILIAR_BODEGA);
    static final RequestPostProcessor TRANSPORTADOR = como("tomas", Roles.TRANSPORTADOR);

    @Autowired protected MockMvc mvc;
    @Autowired protected BodegaRepository bodegas;
    @Autowired protected ExistenciaRepository existencias;
    @Autowired protected MovimientoRepository movimientos;
    @Autowired protected EntradaRepository entradas;
    @Autowired protected SalidaRepository salidas;
    @Autowired protected TransferenciaRepository transferencias;
    @Autowired protected OperacionRepository operaciones;
    @Autowired protected ConsecutivoRepository consecutivos;

    /** Doble de prueba del cliente HTTP del catálogo. */
    @MockitoBean protected CatalogoCliente catalogo;

    protected Bodega buenaventura;
    protected Bodega cali;

    @BeforeEach
    void prepararBase() {
        // Se borra en el orden de las llaves foráneas: primero lo que apunta a las bodegas.
        movimientos.deleteAll();
        operaciones.deleteAll();
        entradas.deleteAll();
        salidas.deleteAll();
        transferencias.deleteAll();
        existencias.deleteAll();
        consecutivos.deleteAll();
        bodegas.deleteAll();

        // Los contadores existen desde el principio, como en la base real (sql/inventario/02_datos_demo.sql).
        for (String prefijo : List.of("ENT", "SAL", "TRF")) {
            consecutivos.save(new Consecutivo(prefijo));
        }
        buenaventura = bodegas.save(new Bodega("BOD-BUN", "Bodega Buenaventura", "Buenaventura", null, null, null));
        cali = bodegas.save(new Bodega("BOD-CAL", "Bodega Cali", "Cali", null, null, null));
        configurarCatalogo();
    }

    /** El catálogo de prueba: 2 productos activos y 1 inactivo, 1 proveedor y 1 cliente activos y uno inactivo de cada uno. */
    protected void configurarCatalogo() {
        when(catalogo.productos(anyCollection())).thenAnswer(llamada -> {
            Collection<?> ids = llamada.getArgument(0);
            Map<Long, ProductoCatalogo> encontrados = new LinkedHashMap<>();
            for (ProductoCatalogo p : List.of(ARROZ, ACEITE, DESCONTINUADO)) {
                if (ids.contains(p.id())) {
                    encontrados.put(p.id(), p);
                }
            }
            return encontrados;
        });
        when(catalogo.productosActivos()).thenReturn(List.of(ARROZ, ACEITE));
        when(catalogo.proveedor(anyLong())).thenAnswer(llamada -> switch (((Long) llamada.getArgument(0)).intValue()) {
            case 1 -> Optional.of(new ProveedorCatalogo(1L, "Distribuidora del Pacífico S.A.S.", true));
            case 2 -> Optional.of(new ProveedorCatalogo(2L, "Proveedor suspendido", false));
            default -> Optional.empty();
        });
        when(catalogo.cliente(anyLong())).thenAnswer(llamada -> switch (((Long) llamada.getArgument(0)).intValue()) {
            case 1 -> Optional.of(new ClienteCatalogo(1L, "Supermercado La Bahía", true));
            case 2 -> Optional.of(new ClienteCatalogo(2L, "Cliente suspendido", false));
            default -> Optional.empty();
        });
    }

    // ------------------------------------------------------------------ ayudantes

    /** Simula una petición con un token válido de este usuario y estos roles. */
    static RequestPostProcessor como(String usuario, String... roles) {
        return jwt().jwt(token -> token.subject(usuario)).authorities(AuthorityUtils.createAuthorityList(roles));
    }

    /** POST con cuerpo JSON. */
    protected ResultActions enviar(RequestPostProcessor quien, String url, String json) throws Exception {
        return mvc.perform(post(url).with(quien).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** POST sin cuerpo (las anulaciones). */
    protected ResultActions enviar(RequestPostProcessor quien, String url) throws Exception {
        return mvc.perform(post(url).with(quien));
    }

    /** Unidades que hay de un producto en una bodega (0 si nunca entró). */
    protected int stock(Bodega bodega, long productoId) {
        return existencias.buscar(bodega.getId(), productoId).stream().mapToInt(Existencia::getCantidad).sum();
    }

    /** Lee un campo del JSON de la respuesta como número entero largo (por ejemplo el "id" de lo recién creado). */
    protected static long idDe(ResultActions resultado) throws Exception {
        String cuerpo = resultado.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    // ------------------------------------------------------------------ cuerpos de petición

    static String lineaEntrada(long productoId, int cantidad, String costo) {
        return "{\"productoId\":%d,\"cantidad\":%d,\"costoUnitario\":%s}".formatted(productoId, cantidad, costo);
    }

    static String lineaCantidad(long productoId, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(productoId, cantidad);
    }

    static String entradaJson(long proveedorId, long bodegaId, String... lineas) {
        return """
                {"proveedorId":%d,"bodegaId":%d,"documentoProveedor":"FAC-100","observacion":"Pedido semanal",
                 "lineas":[%s]}
                """.formatted(proveedorId, bodegaId, String.join(",", lineas));
    }

    static String salidaJson(String tipo, long bodegaId, Long clienteId, String... lineas) {
        return """
                {"tipo":"%s","bodegaId":%d,"clienteId":%s,"motivo":"Prueba automática","lineas":[%s]}
                """.formatted(tipo, bodegaId, clienteId, String.join(",", lineas));
    }

    static String transferenciaJson(long origenId, long destinoId, String... lineas) {
        return """
                {"bodegaOrigenId":%d,"bodegaDestinoId":%d,"responsable":"Laura Pérez","observacion":"Reposición",
                 "lineas":[%s]}
                """.formatted(origenId, destinoId, String.join(",", lineas));
    }

    static String operacionJson(String clave, String concepto, long bodegaId, String... lineas) {
        return """
                {"clave":"%s","concepto":"%s","bodegaId":%d,"referencia":"Despacho DES-00001","lineas":[%s]}
                """.formatted(clave, concepto, bodegaId, String.join(",", lineas));
    }

    /** Deja stock en una bodega registrando una entrada real por la API (como lo haría el portal). */
    protected void ponerStock(Bodega bodega, long productoId, int cantidad) throws Exception {
        enviar(AUXILIAR, "/api/entradas", entradaJson(1, bodega.getId(), lineaEntrada(productoId, cantidad, "1800.00")))
                .andReturn();
    }
}
