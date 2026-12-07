package co.edu.unipacifico.logistica.portal.cliente;

import java.util.Map;

/**
 * Un servicio respondió, pero con un error (HTTP 4xx o 5xx). El mensaje ya viene redactado para el usuario.
 *
 * Los controladores del portal la capturan para mostrar el mensaje junto al formulario;
 * las que no se capturan las muestra ControladorGlobal en una página de error.
 */
public class ApiException extends RuntimeException {

    private final int estado;
    private final String codigo;
    private final String campo;
    private final Map<String, String> errores;
    private final Integer intentosRestantes;
    private final Long minutosRestantes;

    public ApiException(int estado, String codigo, String mensaje, ErrorApi detalle) {
        super(mensaje);
        this.estado = estado;
        this.codigo = codigo;
        this.campo = detalle == null ? null : detalle.campo();
        this.errores = detalle == null || detalle.errores() == null ? Map.of() : detalle.errores();
        this.intentosRestantes = detalle == null ? null : detalle.intentosRestantes();
        this.minutosRestantes = detalle == null ? null : detalle.minutosRestantes();
    }

    /** Código HTTP de la respuesta. */
    public int getEstado() { return estado; }

    /** Identificador estable del error (VALIDACION, REGLA_NEGOCIO, DUPLICADO...). */
    public String getCodigo() { return codigo; }

    /** Campo del formulario al que se refiere el error; null si es un error general. */
    public String getCampo() { return campo; }

    /** Errores de validación por campo (vacío si no es un error de validación). */
    public Map<String, String> getErrores() { return errores; }

    public Integer getIntentosRestantes() { return intentosRestantes; }

    public Long getMinutosRestantes() { return minutosRestantes; }

    public boolean esNoEncontrado() { return estado == 404; }

    public boolean esSinPermiso() { return estado == 403 && "SIN_PERMISO".equals(codigo); }
}
