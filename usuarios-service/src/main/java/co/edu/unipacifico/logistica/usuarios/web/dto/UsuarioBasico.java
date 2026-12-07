package co.edu.unipacifico.logistica.usuarios.web.dto;

/**
 * Datos mínimos de un usuario que otros servicios pueden pedir (por ejemplo, despachos-service
 * valida y guarda el transportador de un despacho). No incluye correo ni roles.
 */
public record UsuarioBasico(Long id, String login, String nombreCompleto) {
}
