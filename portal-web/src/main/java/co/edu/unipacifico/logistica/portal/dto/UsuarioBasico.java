package co.edu.unipacifico.logistica.portal.dto;

/** Id, login y nombre de un usuario (por ejemplo, un transportador al que se asigna un despacho). */
public record UsuarioBasico(Long id, String login, String nombreCompleto) {
}
