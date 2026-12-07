package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Cuerpo de error (problem+json) que devuelven todos los servicios. Aquí solo interesan el mensaje y el código
 * estable para decidir qué hacer; el resto de campos se ignora.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record ErrorRemoto(String detail, String codigo) {
}
