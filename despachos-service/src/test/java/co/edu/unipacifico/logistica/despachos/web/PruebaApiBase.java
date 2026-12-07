package co.edu.unipacifico.logistica.despachos.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import co.edu.unipacifico.logistica.despachos.cliente.BodegaInventario;
import co.edu.unipacifico.logistica.despachos.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.despachos.cliente.ClienteCatalogo;
import co.edu.unipacifico.logistica.despachos.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.despachos.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.despachos.cliente.ResultadoOperacion;
import co.edu.unipacifico.logistica.despachos.cliente.SolicitudOperacion;
import co.edu.unipacifico.logistica.despachos.cliente.UsuarioTransportador;
import co.edu.unipacifico.logistica.despachos.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.despachos.config.Roles;
import co.edu.unipacifico.logistica.despachos.dominio.Consecutivo;
import co.edu.unipacifico.logistica.despachos.repositorio.ConsecutivoRepository;
import co.edu.unipacifico.logistica.despachos.repositorio.DespachoRepository;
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
 * Base común de las pruebas de integración de la API de despachos.
 *
 * Arranca el servicio completo (seguridad, JPA, validación, manejo de errores) sobre una base H2 en memoria. Lo
 * único que se sustituye son los TRES CLIENTES HTTP (catálogo, usuarios e inventario), porque son otros procesos:
 * así se decide qué clientes, productos, transportadores y existencias "existen" y, sobre todo, se puede simular
 * que inventario se cayó o que su respuesta se perdió, que es lo que más importa probar en este servicio.
 *
 * Antes de cada prueba la base queda vacía, salvo el contador de numeración.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class PruebaApiBase {

    // ------------------------------------------------------------------ lo que "existe" en los otros servicios

    static final ProductoCatalogo ARROZ = new ProductoCatalogo(1L, "ARR-500", "Arroz 500 g", "UND",
            new BigDecimal("2500.00"), true);
    static final ProductoCatalogo ACEITE = new ProductoCatalogo(2L, "ACE-1L", "Aceite 1 L", "LT",
            new BigDecimal("9800.00"), true);
    static final ProductoCatalogo DESCONTINUADO = new ProductoCatalogo(3L, "VIE-1", "Producto descontinuado", "UND",
            new BigDecimal("100.00"), false);

    static final UsuarioTransportador TOMAS = new UsuarioTransportador(4L, "tomas", "Tomás Transportador");
    static final UsuarioTransportador PAULA = new UsuarioTransportador(5L, "paula", "Paula Ruta");

    /** La bodega 1 tiene 100 de arroz y 50 de aceite; de lo demás no hay nada. */
    static final long BODEGA = 1L;

    // ------------------------------------------------------------------ usuarios simulados (token ya validado)

    static final RequestPostProcessor ADMIN = como("ana", Roles.ADMIN);
    static final RequestPostProcessor COORDINADOR = como("carlos", Roles.COORDINADOR);
    static final RequestPostProcessor AUXILIAR = como("laura", Roles.AUXILIAR_BODEGA);
    static final RequestPostProcessor TRANSPORTADOR = como("tomas", Roles.TRANSPORTADOR);
    static final RequestPostProcessor OTRO_TRANSPORTADOR = como("paula", Roles.TRANSPORTADOR);
    static final RequestPostProcessor SIN_ROL = como("nadie", "ROLE_USER");

    @Autowired protected MockMvc mvc;
    @Autowired protected DespachoRepository despachos;
    @Autowired protected ConsecutivoRepository consecutivos;

    /** Dobles de prueba de los clientes HTTP hacia los otros servicios. */
    @MockitoBean protected CatalogoCliente catalogo;
    @MockitoBean protected UsuariosCliente usuarios;
    @MockitoBean protected InventarioCliente inventario;

    @BeforeEach
    void prepararBase() {
        despachos.deleteAll();
        consecutivos.deleteAll();
        // El contador existe desde el principio, como en la base real (sql/despachos/02_datos_demo.sql).
        consecutivos.save(new Consecutivo("DSP"));
        configurarOtrosServicios();
    }

    /** El mundo de prueba: lo que responden catálogo, usuarios e inventario mientras nada falle. */
    protected void configurarOtrosServicios() {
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
        when(catalogo.cliente(anyLong())).thenAnswer(llamada -> switch (((Long) llamada.getArgument(0)).intValue()) {
            case 1 -> Optional.of(new ClienteCatalogo(1L, "Supermercado La Bahía", true));
            case 2 -> Optional.of(new ClienteCatalogo(2L, "Cliente suspendido", false));
            default -> Optional.empty();
        });
        when(usuarios.transportador(anyLong())).thenAnswer(llamada -> switch (((Long) llamada.getArgument(0)).intValue()) {
            case 4 -> Optional.of(TOMAS);
            case 5 -> Optional.of(PAULA);
            default -> Optional.empty();   // no existe, está deshabilitado o no es transportador
        });
        when(inventario.bodega(anyLong())).thenAnswer(llamada -> switch (((Long) llamada.getArgument(0)).intValue()) {
            case 1 -> Optional.of(new BodegaInventario(1L, "BOD-BUN", "Bodega Buenaventura", true));
            case 2 -> Optional.of(new BodegaInventario(2L, "BOD-CAL", "Bodega Cali (cerrada)", false));
            default -> Optional.empty();
        });
        when(inventario.existenciasDeBodega(anyLong())).thenReturn(Map.of(1L, 100, 2L, 50));
        when(inventario.registrarOperacion(any())).thenAnswer(PruebaApiBase::operacionExitosa);
    }

    /** Lo que responde inventario cuando todo sale bien: la operación se hizo ahora (no es repetida). */
    protected static ResultadoOperacion operacionExitosa(org.mockito.invocation.InvocationOnMock llamada) {
        SolicitudOperacion solicitud = llamada.getArgument(0);
        if (solicitud == null) {
            return null;   // Mockito invoca el doble con argumentos nulos cuando una prueba lo vuelve a programar con when(...)
        }
        return new ResultadoOperacion(solicitud.clave(), solicitud.concepto(), false);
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

    /** POST sin cuerpo (las órdenes sobre un despacho: salida, entrega, cancelación...). */
    protected ResultActions enviar(RequestPostProcessor quien, String url) throws Exception {
        return mvc.perform(post(url).with(quien));
    }

    protected ResultActions consultar(RequestPostProcessor quien, String url) throws Exception {
        return mvc.perform(get(url).with(quien));
    }

    /** Crea un despacho válido de 10 de arroz y 5 de aceite para Tomás y devuelve su id. */
    protected long crearDespacho() throws Exception {
        return crearDespacho(TOMAS.id());
    }

    protected long crearDespacho(long transportadorId) throws Exception {
        return idDe(enviar(COORDINADOR, "/api/despachos",
                despachoJson(1, BODEGA, transportadorId, linea(1, 10), linea(2, 5))));
    }

    /** Lee un campo del JSON de la respuesta como número entero largo (por ejemplo el "id" de lo recién creado). */
    protected static long idDe(ResultActions resultado) throws Exception {
        String cuerpo = resultado.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    /** Lee un campo de texto del JSON de la respuesta (puede ser null). */
    protected static String textoDe(ResultActions resultado, String ruta) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), ruta);
    }

    /** El despacho tal como lo ve la oficina ahora mismo. */
    protected ResultActions estadoActual(long id) throws Exception {
        return consultar(ADMIN, "/api/despachos/" + id);
    }

    // ------------------------------------------------------------------ cuerpos de petición

    static String linea(long productoId, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(productoId, cantidad);
    }

    static String lineaConPrecio(long productoId, int cantidad, String precio) {
        return "{\"productoId\":%d,\"cantidad\":%d,\"precioUnitario\":%s}".formatted(productoId, cantidad, precio);
    }

    static String despachoJson(long clienteId, long bodegaId, long transportadorId, String... lineas) {
        return """
                {"clienteId":%d,"bodegaId":%d,"direccionEntrega":"Calle 5 #4-12, Buenaventura",
                 "transportadorId":%d,"vehiculo":"SXA-482","observacion":"Prueba automática",
                 "lineas":[%s]}
                """.formatted(clienteId, bodegaId, transportadorId, String.join(",", lineas));
    }
}
