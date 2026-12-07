package co.edu.unipacifico.logistica.portal.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

/**
 * Cuerpo de error que devuelven TODOS los servicios (formato RFC 9457 "problem+json" con campos propios).
 * Es el contrato de errores compartido: ver ManejadorErrores en cada servicio.
 *
 * @param title            título corto
 * @param status           código HTTP
 * @param detail           mensaje para mostrar al usuario
 * @param codigo           identificador estable para programas (VALIDACION, REGLA_NEGOCIO, CUENTA_BLOQUEADA...)
 * @param campo            campo del formulario al que se refiere el error, si aplica
 * @param errores          errores de validación: campo -> mensaje
 * @param intentosRestantes (solo inicio de sesión) intentos antes del bloqueo
 * @param minutosRestantes  (solo inicio de sesión) minutos que faltan para el desbloqueo
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ErrorApi(
        String title,
        Integer status,
        String detail,
        String codigo,
        String campo,
        Map<String, String> errores,
        Integer intentosRestantes,
        Long minutosRestantes) {
}
