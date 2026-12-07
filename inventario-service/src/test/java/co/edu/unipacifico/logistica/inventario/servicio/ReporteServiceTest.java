package co.edu.unipacifico.logistica.inventario.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipacifico.logistica.inventario.web.dto.ExistenciaRespuesta;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias del formato CSV (no necesitan Spring ni base de datos). */
class ReporteServiceTest {

    private final ReporteService reportes = new ReporteService();

    @Test
    @DisplayName("Un texto normal queda igual; null queda vacío")
    void textoNormal() {
        assertThat(ReporteService.texto("Arroz 500 g")).isEqualTo("Arroz 500 g");
        assertThat(ReporteService.texto(null)).isEmpty();
    }

    @Test
    @DisplayName("Los textos con punto y coma, comillas o saltos de línea se entrecomillan")
    void textoConSeparadores() {
        assertThat(ReporteService.texto("Pan; integral")).isEqualTo("\"Pan; integral\"");
        assertThat(ReporteService.texto("Dice \"hola\"")).isEqualTo("\"Dice \"\"hola\"\"\"");
        assertThat(ReporteService.texto("línea 1\nlínea 2")).isEqualTo("\"línea 1\nlínea 2\"");
    }

    @Test
    @DisplayName("Un texto que empieza por = + - @ se neutraliza para que Excel no lo ejecute como fórmula")
    void proteccionContraFormulas() {
        assertThat(ReporteService.texto("=1+1")).isEqualTo("'=1+1");
        assertThat(ReporteService.texto("+57 300")).isEqualTo("'+57 300");
        assertThat(ReporteService.texto("-5")).isEqualTo("'-5");
        assertThat(ReporteService.texto("@suma")).isEqualTo("'@suma");
    }

    @Test
    @DisplayName("Los números llevan coma decimal")
    void numeros() {
        assertThat(ReporteService.numero(new BigDecimal("1234.50"))).isEqualTo("1234,50");
        assertThat(ReporteService.numero(null)).isEmpty();
    }

    @Test
    @DisplayName("El CSV de inventario empieza con BOM y la cabecera, y cada fila termina en CRLF")
    void csvDeInventario() {
        ExistenciaRespuesta fila = new ExistenciaRespuesta(1L, 1L, "ARR-500", "=Arroz", "UND", 1L, "BOD-BUN",
                "Bodega Buenaventura", 100, new BigDecimal("1800.00"), new BigDecimal("180000.00"), null);

        String csv = new String(reportes.inventarioCsv(List.of(fila)), StandardCharsets.UTF_8);

        assertThat(csv).isEqualTo("﻿Bodega;Código;Producto;Unidad;Cantidad;Costo unitario;Valor total\r\n"
                + "Bodega Buenaventura;ARR-500;'=Arroz;UND;100;1800,00;180000,00\r\n");
    }
}
