package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import org.springframework.validation.BindingResult;

/**
 * Muestra en el formulario un error que devolvió un microservicio: junto al campo correspondiente
 * o, si no es de un campo, como mensaje general arriba del formulario.
 */
final class ErroresFormulario {

    private ErroresFormulario() {
    }

    static void aplicar(BindingResult resultado, ApiException e) {
        if (!e.getErrores().isEmpty()) {
            e.getErrores().forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
        }
        else if (e.getCampo() != null) {
            rechazar(resultado, e.getCampo(), e.getMessage());
        }
        else {
            resultado.reject("servicio", e.getMessage());
        }
    }

    /**
     * Un servicio no respondió al enviar el formulario. Se muestra el aviso sin perder lo que el usuario escribió.
     * Si la petición pudo haber llegado (solo faltó la respuesta), se le pide revisar el listado antes de reintentar:
     * así no se duplican documentos.
     *
     * @param documentos cómo se llama en plural lo que se estaba registrando ("entradas", "salidas", "despachos"...)
     */
    static void aplicar(BindingResult resultado, ServicioNoDisponibleException e, String documentos) {
        if (e.respuestaPerdida()) {
            resultado.reject("servicio", "No recibimos la respuesta del módulo de "
                    + ServicioNoDisponibleException.nombreLegible(e.getServicio()) + ". Antes de intentarlo de nuevo, "
                    + "revise la lista de " + documentos + ": es posible que el documento sí se haya registrado.");
        }
        else {
            resultado.reject("servicio", e.getMessage());
        }
    }

    /** Si el formulario no tiene ese campo, el mensaje se muestra como general para que no se pierda. */
    private static void rechazar(BindingResult resultado, String campo, String mensaje) {
        if (resultado.getFieldType(campo) != null) {
            resultado.rejectValue(campo, "servicio", mensaje);
        }
        else {
            resultado.reject("servicio", mensaje);
        }
    }
}
