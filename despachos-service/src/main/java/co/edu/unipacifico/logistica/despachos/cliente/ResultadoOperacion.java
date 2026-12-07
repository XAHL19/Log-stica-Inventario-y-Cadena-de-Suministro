package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Respuesta de inventario a una operación.
 *
 * @param repetida true si esa clave ya se había procesado antes: el stock NO se movió ahora (se había movido en el
 *                 primer intento, cuya respuesta se perdió)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResultadoOperacion(String clave, String concepto, boolean repetida) {
}
