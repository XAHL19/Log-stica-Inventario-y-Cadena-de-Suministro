package co.edu.unipacifico.logistica.catalogo.web;

import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.ReglaNegocioException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Traduce cada excepción a una respuesta de error con el MISMO formato en todos los servicios:
 * RFC 9457 "problem+json" con estos campos:
 *
 *   title    título corto            status  código HTTP           detail  mensaje para mostrar al usuario
 *   codigo   identificador estable para programas (VALIDACION, REGLA_NEGOCIO, ...)
 *   campo    (opcional) campo del formulario al que se refiere el error
 *   errores  (solo validación) mapa campo -> mensaje
 *
 * El portal lee estos campos y muestra el mensaje junto al campo o arriba del formulario.
 */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    /** Falló una anotación de validación (@NotBlank, @Size, @Email...) del cuerpo de la petición. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        // Si un campo falla varias reglas, se muestra primero "obligatorio" y luego las demás.
        ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparingInt(e -> e.getCode() != null && e.getCode().startsWith("Not") ? 0 : 1))
                .forEach(e -> errores.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Datos inválidos",
                "Revise los campos marcados.", "VALIDACION");
        problema.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(problema);
    }

    /** El cuerpo no es un JSON válido o un valor no tiene el tipo esperado (por ejemplo, texto donde va un número). */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Cuerpo inválido",
                "El cuerpo de la petición no es un JSON válido.", "CUERPO_INVALIDO"));
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    ProblemDetail noEncontrado(RecursoNoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "No encontrado", e.getMessage(), "NO_ENCONTRADO");
    }

    @ExceptionHandler(RegistroDuplicadoException.class)
    ProblemDetail duplicado(RegistroDuplicadoException e) {
        ProblemDetail problema = problema(HttpStatus.CONFLICT, "Registro duplicado", e.getMessage(), "DUPLICADO");
        problema.setProperty("campo", e.getCampo());
        return problema;
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaDeNegocio(ReglaNegocioException e) {
        ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regla de negocio", e.getMessage(),
                "REGLA_NEGOCIO");
        if (e.getCampo() != null) {
            problema.setProperty("campo", e.getCampo());
        }
        return problema;
    }

    /** Dos peticiones simultáneas crearon el mismo dato único: la base de datos rechaza la segunda. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflictoDeDatos(DataIntegrityViolationException e) {
        log.warn("Violación de integridad: {}", e.getMostSpecificCause().getMessage());
        return problema(HttpStatus.CONFLICT, "Conflicto de datos",
                "El dato entra en conflicto con otro ya registrado. Revise e intente de nuevo.", "CONFLICTO");
    }

    /** Último recurso: se registra el detalle en el log del servicio y al cliente solo se le dice que falló. */
    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception e) {
        log.error("Error inesperado", e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado en el servicio de catálogo. Intente de nuevo.", "ERROR_INTERNO");
    }

    private static ProblemDetail problema(HttpStatus estado, String titulo, String detalle, String codigo) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
