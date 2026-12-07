package co.edu.unipacifico.logistica.despachos.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Un transportador activo, tal como lo entrega usuarios-service (GET /api/usuarios/transportadores/{id}).
 * Ese servicio solo responde 200 si el usuario existe, está habilitado y tiene el rol de transportador.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioTransportador(Long id, String login, String nombreCompleto) {
}
