package co.edu.unipacifico.logistica.usuarios.web;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.usuarios.dominio.Rol;
import co.edu.unipacifico.logistica.usuarios.dominio.Roles;
import co.edu.unipacifico.logistica.usuarios.repositorio.RolRepository;
import co.edu.unipacifico.logistica.usuarios.repositorio.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Prueba de integración de la API de usuarios: arranca el servicio completo (seguridad, JPA, validación,
 * manejo de errores) sobre una base H2 en memoria y llama a los endpoints como lo haría el portal.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsuariosApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private RolRepository roles;
    @Autowired private UsuarioRepository usuarios;

    @BeforeEach
    void baseLimpia() {
        usuarios.deleteAll();
        if (roles.count() == 0) {
            List.of(Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR, Roles.SIN_ROL)
                    .forEach(nombre -> roles.save(new Rol(nombre)));
        }
    }

    // ------------------------------------------------------------------ ayudantes

    private String json(String... paresClaveValor) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < paresClaveValor.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(paresClaveValor[i]).append("\":\"").append(paresClaveValor[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }

    /** Registra un usuario y devuelve su id. */
    private long registrar(String login, String clave) throws Exception {
        String cuerpo = mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", login, "nombre", "Nombre", "apellido", "Apellido",
                                "email", login + "@logistica.test", "password", clave)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    /** Inicia sesión y devuelve el token JWT. */
    private String token(String login, String clave) throws Exception {
        String cuerpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", login, "password", clave)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.token");
    }

    // ------------------------------------------------------------------ registro

    @Test
    @DisplayName("El primer registro queda como administrador y los siguientes sin rol de trabajo")
    void primerRegistroEsAdministrador() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "ana", "email", "ana@logistica.test", "password", "Clave2026")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles", containsInAnyOrder(Roles.ADMIN)));

        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "beto", "email", "beto@logistica.test", "password", "Clave2026")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles", containsInAnyOrder(Roles.SIN_ROL)));
    }

    @Test
    @DisplayName("Datos inválidos devuelven 400 con un mensaje por campo")
    void registroInvalidoDevuelveErroresPorCampo() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "a b", "email", "no-es-correo", "password", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.login").exists())
                .andExpect(jsonPath("$.errores.email").exists())
                .andExpect(jsonPath("$.errores.password").exists());
    }

    @Test
    @DisplayName("Un login repetido devuelve 409 señalando el campo")
    void loginRepetido() throws Exception {
        registrar("ana", "Clave2026");

        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "ana", "email", "otro@logistica.test", "password", "Clave2026")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.campo").value("login"));
    }

    // ------------------------------------------------------------------ inicio de sesión y protección

    @Test
    @DisplayName("El token abre la API; sin token es 401 y con un rol sin permiso es 403")
    void tokenYPermisos() throws Exception {
        registrar("ana", "Clave2026");     // administradora
        registrar("beto", "Clave2026");    // sin rol de trabajo

        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer token-inventado"))
                .andExpect(status().isUnauthorized());

        String tokenBeto = token("beto", "Clave2026");
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + tokenBeto))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios/yo").header("Authorization", "Bearer " + tokenBeto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("beto"));

        String tokenAna = token("ana", "Clave2026");
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].login", hasItem("ana")));
    }

    @Test
    @DisplayName("Cinco claves incorrectas seguidas bloquean la cuenta (423) aunque luego se escriba la correcta")
    void bloqueoPorIntentosFallidos() throws Exception {
        registrar("ana", "Clave2026");

        for (int restantes = 4; restantes >= 1; restantes--) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(json("login", "ana", "password", "incorrecta1")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"))
                    .andExpect(jsonPath("$.intentosRestantes").value(restantes));
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "ana", "password", "incorrecta1")))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigo").value("CUENTA_BLOQUEADA"))
                .andExpect(jsonPath("$.minutosRestantes").value(15));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "ana", "password", "Clave2026")))
                .andExpect(status().isLocked());
    }

    // ------------------------------------------------------------------ administración

    @Test
    @DisplayName("El administrador asigna roles; no puede quitarse a sí mismo el rol de administrador")
    void administracionDeRoles() throws Exception {
        long idAna = registrar("ana", "Clave2026");
        long idBeto = registrar("beto", "Clave2026");
        String tokenAna = token("ana", "Clave2026");

        mvc.perform(put("/api/usuarios/" + idBeto).header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_TRANSPORTADOR\"],\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", containsInAnyOrder(Roles.TRANSPORTADOR)));

        // Un transportador activo es visible para otros servicios...
        mvc.perform(get("/api/usuarios/transportadores/" + idBeto).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("beto"));
        // ...pero la administradora (que no es transportadora) no.
        mvc.perform(get("/api/usuarios/transportadores/" + idAna).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/usuarios/" + idAna).header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_COORDINADOR\"],\"enabled\":true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("REGLA_NEGOCIO"));

        mvc.perform(put("/api/usuarios/" + idBeto).header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_SUPERHEROE\"],\"enabled\":true}"))
                .andExpect(status().isUnprocessableEntity());
    }
}
