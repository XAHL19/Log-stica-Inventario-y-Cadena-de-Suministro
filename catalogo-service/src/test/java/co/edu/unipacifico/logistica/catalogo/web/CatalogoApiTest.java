package co.edu.unipacifico.logistica.catalogo.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.catalogo.config.Roles;
import co.edu.unipacifico.logistica.catalogo.dominio.Categoria;
import co.edu.unipacifico.logistica.catalogo.dominio.Producto;
import co.edu.unipacifico.logistica.catalogo.repositorio.CategoriaRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ClienteRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProductoRepository;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProveedorRepository;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Prueba de integración de la API de catálogo: arranca el servicio completo (seguridad, JPA, validación,
 * manejo de errores) sobre una base H2 en memoria y llama a los endpoints como lo haría el portal.
 *
 * Casi todas las pruebas simulan al usuario con jwt() (un token ya validado con los roles indicados).
 * Las pruebas de "token real" firman un JWT con HS256 y lo mandan en la cabecera Authorization para
 * comprobar también la verificación de la firma.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogoApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ProductoRepository productos;
    @Autowired private CategoriaRepository categorias;
    @Autowired private ProveedorRepository proveedores;
    @Autowired private ClienteRepository clientes;
    @Autowired private SecretKey claveJwt;

    @BeforeEach
    void baseLimpia() {
        productos.deleteAll();     // primero los productos: tienen llave foránea a la categoría
        categorias.deleteAll();
        proveedores.deleteAll();
        clientes.deleteAll();
    }

    // ------------------------------------------------------------------ ayudantes

    /** Simula una petición con un token válido que trae estos roles. */
    private static RequestPostProcessor como(String... roles) {
        return jwt().authorities(AuthorityUtils.createAuthorityList(roles));
    }

    private static final RequestPostProcessor ADMIN = como(Roles.ADMIN);
    private static final RequestPostProcessor COORDINADOR = como(Roles.COORDINADOR);
    private static final RequestPostProcessor TRANSPORTADOR = como(Roles.TRANSPORTADOR);

    private Categoria categoria(String nombre) {
        return categorias.save(new Categoria(nombre, "Descripción de " + nombre));
    }

    private Producto producto(String codigo, String nombre, Categoria categoria) {
        return productos.save(new Producto(codigo, nombre, null, categoria, "UND",
                new BigDecimal("1000.00"), new BigDecimal("1500.00"), 10, 100));
    }

    private static String productoJson(String codigo, long categoriaId) {
        return """
                {"codigo":"%s","nombre":"Arroz 500 g","descripcion":"Paquete","categoriaId":%d,"unidadMedida":"und",
                 "precioCompra":1800.00,"precioVenta":2500.00,"stockMinimo":50,"stockMaximo":500}
                """.formatted(codigo, categoriaId);
    }

    /** Firma un token HS256 como lo haría usuarios-service. */
    private String token(SecretKey clave, String rol, Instant vence) {
        NimbusJwtEncoder codificador = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        JwtClaimsSet datos = JwtClaimsSet.builder()
                .subject("prueba")
                .issuedAt(vence.minusSeconds(3600))
                .expiresAt(vence)
                .claim("roles", List.of(rol))
                .build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), datos))
                .getTokenValue();
    }

    // ------------------------------------------------------------------ seguridad

    @Test
    @DisplayName("Sin token la API responde 401 con el formato común de errores")
    void sinToken() throws Exception {
        mvc.perform(get("/api/productos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    @DisplayName("Un token firmado con la clave compartida y vigente permite consultar")
    void tokenRealValido() throws Exception {
        String valido = token(claveJwt, Roles.AUXILIAR_BODEGA, Instant.now().plusSeconds(600));

        mvc.perform(get("/api/categorias").header(HttpHeaders.AUTHORIZATION, "Bearer " + valido))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un token firmado con otra clave se rechaza con 401")
    void tokenConOtraClave() throws Exception {
        SecretKey ajena = new SecretKeySpec("otra-clave-distinta-de-al-menos-32-caracteres!".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        String falso = token(ajena, Roles.ADMIN, Instant.now().plusSeconds(600));

        mvc.perform(get("/api/categorias").header(HttpHeaders.AUTHORIZATION, "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un token vencido se rechaza con 401")
    void tokenVencido() throws Exception {
        String vencido = token(claveJwt, Roles.ADMIN, Instant.now().minusSeconds(600));

        mvc.perform(get("/api/categorias").header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El transportador puede consultar el catálogo pero no modificarlo (403)")
    void transportadorSoloConsulta() throws Exception {
        Categoria alimentos = categoria("Alimentos");

        mvc.perform(get("/api/productos").with(TRANSPORTADOR)).andExpect(status().isOk());
        mvc.perform(post("/api/productos").with(TRANSPORTADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("ARR-500", alimentos.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
    }

    @Test
    @DisplayName("Un usuario sin rol de trabajo ni siquiera puede consultar")
    void usuarioSinRol() throws Exception {
        mvc.perform(get("/api/productos").with(como("ROLE_USER"))).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ productos

    @Test
    @DisplayName("El coordinador crea un producto: 201, Location y datos normalizados")
    void crearProducto() throws Exception {
        Categoria alimentos = categoria("Alimentos");

        String cuerpo = mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("arr-500", alimentos.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/productos/")))
                .andExpect(jsonPath("$.codigo").value("ARR-500"))
                .andExpect(jsonPath("$.unidadMedida").value("UND"))
                .andExpect(jsonPath("$.categoriaNombre").value("Alimentos"))
                .andExpect(jsonPath("$.activo").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

        mvc.perform(get("/api/productos/" + id).with(TRANSPORTADOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Arroz 500 g"))
                .andExpect(jsonPath("$.precioVenta").value(2500.00));
    }

    @Test
    @DisplayName("Datos inválidos devuelven 400 con un mensaje por campo")
    void productoInvalido() throws Exception {
        mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"","nombre":"","categoriaId":null,"unidadMedida":"UND",
                                 "precioCompra":-5,"precioVenta":10,"stockMinimo":0,"stockMaximo":10}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.codigo").value("El código (SKU) es obligatorio"))
                .andExpect(jsonPath("$.errores.nombre").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errores.categoriaId").value("Seleccione la categoría"))
                .andExpect(jsonPath("$.errores.precioCompra").value("El precio de compra no puede ser negativo"));
    }

    @Test
    @DisplayName("Un código repetido devuelve 409 señalando el campo")
    void codigoRepetido() throws Exception {
        Categoria alimentos = categoria("Alimentos");
        producto("ARR-500", "Arroz", alimentos);

        mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("arr-500", alimentos.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DUPLICADO"))
                .andExpect(jsonPath("$.campo").value("codigo"));
    }

    @Test
    @DisplayName("Un stock máximo menor que el mínimo devuelve 422")
    void stockInvertido() throws Exception {
        Categoria alimentos = categoria("Alimentos");

        mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"ARR-500","nombre":"Arroz","categoriaId":%d,"unidadMedida":"UND",
                                 "precioCompra":1,"precioVenta":2,"stockMinimo":100,"stockMaximo":10}"""
                                .formatted(alimentos.getId())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"))
                .andExpect(jsonPath("$.campo").value("stockMaximo"));
    }

    @Test
    @DisplayName("Una categoría que no existe devuelve 422 sobre el campo categoriaId")
    void categoriaInexistente() throws Exception {
        mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("ARR-500", 9999)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("categoriaId"));
    }

    @Test
    @DisplayName("Un cuerpo que no es JSON devuelve 400 CUERPO_INVALIDO")
    void cuerpoNoJson() throws Exception {
        mvc.perform(post("/api/productos").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("esto no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CUERPO_INVALIDO"));
    }

    @Test
    @DisplayName("Un producto inexistente devuelve 404")
    void productoNoExiste() throws Exception {
        mvc.perform(get("/api/productos/987654").with(ADMIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_ENCONTRADO"));
    }

    @Test
    @DisplayName("Editar cambia los datos y conserva el id")
    void editarProducto() throws Exception {
        Categoria alimentos = categoria("Alimentos");
        Producto existente = producto("ARR-500", "Arroz", alimentos);

        mvc.perform(put("/api/productos/" + existente.getId()).with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(productoJson("ARR-500", alimentos.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(existente.getId()))
                .andExpect(jsonPath("$.nombre").value("Arroz 500 g"))
                .andExpect(jsonPath("$.stockMinimo").value(50));
    }

    @Test
    @DisplayName("Un producto desactivado sale de la lista de activos pero se sigue consultando por id")
    void desactivarProducto() throws Exception {
        Categoria alimentos = categoria("Alimentos");
        Producto activo = producto("ARR-500", "Arroz", alimentos);
        Producto desactivado = producto("ACE-1L", "Aceite", alimentos);

        mvc.perform(patch("/api/productos/" + desactivado.getId() + "/estado").with(COORDINADOR)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(get("/api/productos?soloActivos=true").with(TRANSPORTADOR))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("ARR-500"));
        mvc.perform(get("/api/productos?ids=" + activo.getId() + "," + desactivado.getId()).with(TRANSPORTADOR))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("El filtro busca por código o nombre sin distinguir mayúsculas, y por categoría")
    void filtros() throws Exception {
        Categoria alimentos = categoria("Alimentos");
        Categoria aseo = categoria("Aseo");
        producto("ARR-500", "Arroz 500 g", alimentos);
        producto("DET-1K", "Detergente 1 kg", aseo);

        mvc.perform(get("/api/productos?filtro=arr").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("ARR-500"));
        mvc.perform(get("/api/productos?filtro=DETERG").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("DET-1K"));
        mvc.perform(get("/api/productos?categoriaId=" + aseo.getId()).with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/productos").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    // ------------------------------------------------------------------ categorías

    @Test
    @DisplayName("Una categoría con productos no se elimina (422) y una vacía sí (204)")
    void eliminarCategoria() throws Exception {
        Categoria conProductos = categoria("Alimentos");
        Categoria vacia = categoria("Papelería");
        producto("ARR-500", "Arroz", conProductos);

        mvc.perform(delete("/api/categorias/" + conProductos.getId()).with(COORDINADOR))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("1 producto")));

        mvc.perform(delete("/api/categorias/" + vacia.getId()).with(COORDINADOR))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/categorias/" + vacia.getId()).with(ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El listado de categorías informa cuántos productos tiene cada una")
    void categoriasConConteo() throws Exception {
        Categoria alimentos = categoria("Alimentos");
        categoria("Aseo");
        producto("ARR-500", "Arroz", alimentos);
        producto("ACE-1L", "Aceite", alimentos);

        mvc.perform(get("/api/categorias").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Alimentos"))
                .andExpect(jsonPath("$[0].productos").value(2))
                .andExpect(jsonPath("$[1].productos").value(0));
    }

    @Test
    @DisplayName("Una categoría con el nombre repetido devuelve 409")
    void categoriaRepetida() throws Exception {
        categoria("Alimentos");

        mvc.perform(post("/api/categorias").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"alimentos\",\"descripcion\":\"otra\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.campo").value("nombre"));
    }

    // ------------------------------------------------------------------ proveedores y clientes

    @Test
    @DisplayName("Proveedores: crear, rechazar un documento repetido y desactivar")
    void proveedores() throws Exception {
        String json = """
                {"tipoDocumento":"nit","numeroDocumento":"900100200-1","razonSocial":"Distribuidora del Pacífico S.A.S.",
                 "contacto":"Área comercial","telefono":"6022411111","correo":"VENTAS@Pacifico.test",
                 "direccion":"Calle 1 #2-3","ciudad":"Buenaventura"}""";

        String cuerpo = mvc.perform(post("/api/proveedores").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoDocumento").value("NIT"))
                .andExpect(jsonPath("$.correo").value("ventas@pacifico.test"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

        mvc.perform(post("/api/proveedores").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.campo").value("numeroDocumento"));

        mvc.perform(patch("/api/proveedores/" + id + "/estado").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(jsonPath("$.activo").value(false));
        mvc.perform(get("/api/proveedores?soloActivos=true").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("Clientes: un correo mal escrito devuelve 400 y un cliente válido se crea y se edita")
    void clientes() throws Exception {
        mvc.perform(post("/api/clientes").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CC\",\"numeroDocumento\":\"1112223334\",\"nombres\":\"Tienda Don Pedro\","
                                + "\"correo\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.correo").value("El correo no es válido"));

        String cuerpo = mvc.perform(post("/api/clientes").with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CC\",\"numeroDocumento\":\"1112223334\",\"nombres\":\"Tienda Don Pedro\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

        mvc.perform(put("/api/clientes/" + id).with(COORDINADOR).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"CC\",\"numeroDocumento\":\"1112223334\",\"nombres\":\"Tienda Don Pedro\","
                                + "\"ciudad\":\"Buenaventura\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ciudad").value("Buenaventura"));
    }
}
