package co.edu.unipacifico.logistica.portal.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.YearMonth;
import java.util.Locale;

/** Unidades que entraron y salieron en un mes (GET /api/movimientos/mensual). El mes llega como "2026-12". */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SerieMensualDto(String mes, long entradas, long salidas) {

    /** Nombre corto del mes para el eje de la gráfica: "dic", "nov"... */
    public String etiqueta() {
        return YearMonth.parse(mes).getMonth()
                .getDisplayName(java.time.format.TextStyle.SHORT, Locale.forLanguageTag("es-CO"))
                .replace(".", "");
    }
}
