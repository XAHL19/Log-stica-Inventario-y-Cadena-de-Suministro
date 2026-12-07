package co.edu.unipacifico.logistica.despachos.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Quién puede hacer qué. La API no confía en el portal: cada petición trae su token y el servicio decide por rol.
 * Lo que depende de la persona y no solo del rol (un transportador solo toca SUS despachos) se prueba aquí también.
 */
class SeguridadApiTest extends PruebaApiBase {

    // ------------------------------------------------------------------ sin token / sin rol

    @Test
    @DisplayName("Sin token: 401 en todas las rutas de la API")
    void sinToken() throws Exception {
        mvc.perform(get("/api/despachos")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        mvc.perform(post("/api/despachos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/despachos/1/salida")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El estado de salud es público (lo usan los scripts de arranque y el portal)")
    void saludPublica() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un usuario sin rol de trabajo no puede ni consultar: 403")
    void sinRol() throws Exception {
        consultar(SIN_ROL, "/api/despachos").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        consultar(SIN_ROL, "/api/despachos/resumen").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Una ruta que no existe en la API es 403 para todos, nunca una página de error con detalles")
    void rutaDesconocida() throws Exception {
        consultar(ADMIN, "/api/otra-cosa").andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ por rol

    @Test
    @DisplayName("Crear, reasignar y cancelar son de ADMIN y COORDINADOR; el auxiliar y el transportador reciben 403")
    void gestion() throws Exception {
        String cuerpo = despachoJson(1, BODEGA, 4, linea(1, 1));
        enviar(AUXILIAR, "/api/despachos", cuerpo).andExpect(status().isForbidden());
        enviar(TRANSPORTADOR, "/api/despachos", cuerpo).andExpect(status().isForbidden());

        long id = idDe(enviar(ADMIN, "/api/despachos", cuerpo).andExpect(status().isCreated()));
        enviar(AUXILIAR, "/api/despachos/" + id + "/asignacion", "{\"transportadorId\":5}").andExpect(status().isForbidden());
        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isForbidden());
        enviar(AUXILIAR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isForbidden());
        enviar(COORDINADOR, "/api/despachos/" + id + "/cancelacion").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Dar salida es de bodega (ADMIN, COORDINADOR, AUXILIAR); el transportador recibe 403")
    void salida() throws Exception {
        long id = crearDespacho();
        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/salida").andExpect(status().isForbidden());
        enviar(SIN_ROL, "/api/despachos/" + id + "/salida").andExpect(status().isForbidden());
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Entregar y devolver: el auxiliar de bodega no puede; el transportador sí")
    void entregaYDevolucion() throws Exception {
        long id = crearDespacho();
        enviar(AUXILIAR, "/api/despachos/" + id + "/salida").andExpect(status().isOk());
        enviar(AUXILIAR, "/api/despachos/" + id + "/entrega").andExpect(status().isForbidden());
        enviar(AUXILIAR, "/api/despachos/" + id + "/devolucion", "{\"nota\":\"x\"}").andExpect(status().isForbidden());
        enviar(TRANSPORTADOR, "/api/despachos/" + id + "/entrega").andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ el transportador solo ve lo suyo

    @Test
    @DisplayName("El transportador solo ve los despachos asignados a él; los de otro 'no existen' (404)")
    void transportadorSoloVeLosSuyos() throws Exception {
        long deTomas = crearDespacho(4);
        long dePaula = crearDespacho(5);

        consultar(TRANSPORTADOR, "/api/despachos")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].transportadorNombre").value("Tomás Transportador"));
        consultar(OTRO_TRANSPORTADOR, "/api/despachos").andExpect(jsonPath("$", hasSize(1)));
        consultar(ADMIN, "/api/despachos").andExpect(jsonPath("$", hasSize(2)));

        consultar(TRANSPORTADOR, "/api/despachos/" + deTomas).andExpect(status().isOk());
        consultar(TRANSPORTADOR, "/api/despachos/" + dePaula).andExpect(status().isNotFound());

        // El resumen también cuenta solo lo propio.
        consultar(TRANSPORTADOR, "/api/despachos/resumen").andExpect(jsonPath("$.total").value(1));
        consultar(ADMIN, "/api/despachos/resumen").andExpect(jsonPath("$.total").value(2));
    }

    @Test
    @DisplayName("El transportador no puede entregar ni devolver el despacho de otro: 404 y nada cambia")
    void transportadorNoTocaLosAjenos() throws Exception {
        long dePaula = crearDespacho(5);
        enviar(AUXILIAR, "/api/despachos/" + dePaula + "/salida").andExpect(status().isOk());

        enviar(TRANSPORTADOR, "/api/despachos/" + dePaula + "/entrega").andExpect(status().isNotFound());
        enviar(TRANSPORTADOR, "/api/despachos/" + dePaula + "/devolucion", "{\"nota\":\"x\"}")
                .andExpect(status().isNotFound());
        estadoActual(dePaula).andExpect(jsonPath("$.estado").value("EN_RUTA"));

        enviar(OTRO_TRANSPORTADOR, "/api/despachos/" + dePaula + "/entrega")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENTREGADO"));
    }

    @Test
    @DisplayName("Un coordinador que además es transportador conserva la vista completa de la oficina")
    void rolesCombinados() throws Exception {
        crearDespacho(4);
        crearDespacho(5);
        consultar(como("mixto", "ROLE_COORDINADOR", "ROLE_TRANSPORTADOR"), "/api/despachos")
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
