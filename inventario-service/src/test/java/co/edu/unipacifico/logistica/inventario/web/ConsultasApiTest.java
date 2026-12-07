package co.edu.unipacifico.logistica.inventario.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipacifico.logistica.inventario.config.Roles;
import co.edu.unipacifico.logistica.inventario.excepcion.ServicioNoDisponibleException;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Pruebas de las consultas (existencias, alertas, kardex, serie mensual, reportes CSV) y de la verificación
 * de tokens reales firmados con la clave compartida.
 */
class ConsultasApiTest extends PruebaApiBase {

    @Autowired private SecretKey claveJwt;

    // ================================================================== existencias y alertas

    @Test
    @DisplayName("Las existencias muestran cantidad, costo y valor, y se pueden filtrar por bodega y producto")
    void existencias() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 20);
        ponerStock(cali, 1, 7);

        mvc.perform(get("/api/existencias").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mvc.perform(get("/api/existencias").param("bodegaId", String.valueOf(buenaventura.getId()))
                        .param("productoId", "1").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].productoCodigo").value("ARR-500"))
                .andExpect(jsonPath("$[0].bodegaNombre").value("Bodega Buenaventura"))
                .andExpect(jsonPath("$[0].cantidad").value(100))
                .andExpect(jsonPath("$[0].costoUnitario").value(1800.00))
                .andExpect(jsonPath("$[0].valorTotal").value(180000.00));
    }

    @Test
    @DisplayName("El resumen compara el stock TOTAL con el mínimo y el máximo del catálogo y sugiere cuánto comprar")
    void resumenYAlertas() throws Exception {
        ponerStock(buenaventura, 1, 100);   // arroz: mínimo 50, máximo 500 -> NORMAL
        ponerStock(buenaventura, 2, 20);    // aceite: mínimo 30, máximo 300 -> BAJO

        mvc.perform(get("/api/existencias/resumen").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.codigo=='ARR-500')].nivel").value("NORMAL"))
                .andExpect(jsonPath("$[?(@.codigo=='ARR-500')].sugeridoComprar").value(0))
                .andExpect(jsonPath("$[?(@.codigo=='ACE-1L')].nivel").value("BAJO"))
                .andExpect(jsonPath("$[?(@.codigo=='ACE-1L')].sugeridoComprar").value(280));

        mvc.perform(get("/api/existencias/alertas").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("ACE-1L"));
    }

    @Test
    @DisplayName("Sin catálogo no hay resumen (503), pero las existencias propias de inventario siguen disponibles")
    void degradacionSinCatalogo() throws Exception {
        ponerStock(buenaventura, 1, 100);
        when(catalogo.productosActivos())
                .thenThrow(new ServicioNoDisponibleException("catalogo", "El módulo de catálogo no responde.", null));

        mvc.perform(get("/api/existencias/resumen").with(AUXILIAR))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        mvc.perform(get("/api/existencias").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("El transportador consulta bodegas (para sus rutas) pero no el stock")
    void transportadorNoVeStock() throws Exception {
        mvc.perform(get("/api/bodegas").with(TRANSPORTADOR)).andExpect(status().isOk());
        mvc.perform(get("/api/existencias").with(TRANSPORTADOR)).andExpect(status().isForbidden());
        mvc.perform(get("/api/movimientos").with(TRANSPORTADOR)).andExpect(status().isForbidden());
    }

    // ================================================================== kardex

    @Test
    @DisplayName("El kardex lista lo más reciente primero y admite filtros por producto, concepto y fechas")
    void kardex() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 20);
        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 10)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/movimientos").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].concepto").value("MERMA"))
                .andExpect(jsonPath("$[0].tipo").value("SALIDA"))
                .andExpect(jsonPath("$[0].saldo").value(90))
                .andExpect(jsonPath("$[0].usuario").value("laura"));

        mvc.perform(get("/api/movimientos").param("concepto", "MERMA").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/movimientos").param("productoId", "2").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/movimientos").param("tipo", "ENTRADA").param("limite", "1").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/movimientos").param("desde", "2099-01-01").with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(0)));
        // "hasta" es inclusivo: un rango que termina hoy incluye lo de hoy.
        String hoy = java.time.LocalDate.now().toString();
        mvc.perform(get("/api/movimientos").param("desde", hoy).param("hasta", hoy).with(AUXILIAR))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    @DisplayName("Un rango de fechas al revés se rechaza con 422")
    void fechasInvertidas() throws Exception {
        mvc.perform(get("/api/movimientos").param("desde", "2026-12-31").param("hasta", "2026-12-01").with(AUXILIAR))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.campo").value("hasta"));
    }

    @Test
    @DisplayName("La serie mensual trae los últimos meses (en cero si no hubo movimiento) y no cuenta las transferencias")
    void serieMensual() throws Exception {
        ponerStock(buenaventura, 1, 100);
        enviar(AUXILIAR, "/api/salidas", salidaJson("MERMA", buenaventura.getId(), null, lineaCantidad(1, 10)))
                .andExpect(status().isCreated());
        enviar(AUXILIAR, "/api/transferencias",
                transferenciaJson(buenaventura.getId(), cali.getId(), lineaCantidad(1, 40)))
                .andExpect(status().isCreated());

        String actual = YearMonth.now().toString();
        mvc.perform(get("/api/movimientos/mensual").param("meses", "6").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].mes").value(actual))
                .andExpect(jsonPath("$[5].entradas").value(100))
                .andExpect(jsonPath("$[5].salidas").value(10))
                .andExpect(jsonPath("$[0].entradas").value(0))
                .andExpect(jsonPath("$[0].salidas").value(0));
    }

    // ================================================================== reportes CSV

    @Test
    @DisplayName("El reporte de inventario es un CSV para Excel: BOM, punto y coma y decimales con coma")
    void reporteInventario() throws Exception {
        ponerStock(buenaventura, 1, 100);

        byte[] contenido = mvc.perform(get("/api/reportes/inventario.csv").with(AUXILIAR))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();

        String csv = new String(contenido, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Bodega;Código;Producto;Unidad;Cantidad;Costo unitario;Valor total\r\n");
        assertThat(csv).contains("Bodega Buenaventura;ARR-500;Arroz 500 g;UND;100;1800,00;180000,00\r\n");
    }

    @Test
    @DisplayName("El reporte de movimientos respeta los filtros")
    void reporteMovimientos() throws Exception {
        ponerStock(buenaventura, 1, 100);
        ponerStock(buenaventura, 2, 20);

        String csv = mvc.perform(get("/api/reportes/movimientos.csv").param("productoId", "2").with(AUXILIAR))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv).startsWith("﻿Fecha;Tipo;Concepto;Código;Producto;Bodega;Cantidad;Saldo;Referencia;Usuario");
        assertThat(csv).contains("ACE-1L").doesNotContain("ARR-500");
    }

    // ================================================================== tokens reales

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

    @Test
    @DisplayName("Sin token la API responde 401 con el formato común de errores")
    void sinToken() throws Exception {
        mvc.perform(get("/api/existencias"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    @DisplayName("Un token firmado con la clave compartida y vigente permite consultar")
    void tokenRealValido() throws Exception {
        String valido = token(claveJwt, Roles.AUXILIAR_BODEGA, Instant.now().plusSeconds(600));

        mvc.perform(get("/api/existencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + valido))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un token firmado con otra clave o ya vencido se rechaza con 401")
    void tokenInvalido() throws Exception {
        SecretKey ajena = new SecretKeySpec("otra-clave-distinta-de-al-menos-32-caracteres!".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        String falso = token(ajena, Roles.ADMIN, Instant.now().plusSeconds(600));
        String vencido = token(claveJwt, Roles.ADMIN, Instant.now().minusSeconds(600));

        mvc.perform(get("/api/existencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + falso))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/existencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized());
    }
}
