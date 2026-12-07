package co.edu.unipacifico.logistica.portal.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Guía de estilo: una página (solo administradores) que muestra todas las piezas del diseño juntas
 * (botones, formularios, etiquetas, tarjetas con cifras, tabla, pasos y gráfico) con DATOS DE EJEMPLO.
 *
 * Sirve de referencia para quien agregue pantallas nuevas: se copia el bloque que se necesita.
 */
@Controller
public class GuiaEstiloController {

    /** Datos inventados solo para dibujar el gráfico de muestra (formato que entiende js/grafico.js). */
    private static final String GRAFICO_EJEMPLO = """
            {"etiquetas":["Ene","Feb","Mar","Abr","May","Jun","Jul","Ago","Sep","Oct","Nov","Dic"],
             "tituloEje":"Unidades",
             "series":[
               {"nombre":"Entradas","tipo":"barra","valores":[42,18,31,47,20,33,29,55,41,24,36,28]},
               {"nombre":"Salidas","tipo":"area","valores":[31,24,38,26,45,30,52,37,44,33,29,40]},
               {"nombre":"Transferencias","tipo":"linea","valores":[12,9,15,11,18,10,14,20,13,16,12,17]}
             ]}
            """;

    @GetMapping("/guia-de-estilo")
    public String guia(Model model) {
        model.addAttribute("ejemploGrafico", GRAFICO_EJEMPLO);
        return "guia-estilo";
    }
}
