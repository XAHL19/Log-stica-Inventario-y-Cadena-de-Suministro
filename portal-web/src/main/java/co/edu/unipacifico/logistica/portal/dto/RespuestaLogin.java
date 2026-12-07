package co.edu.unipacifico.logistica.portal.dto;

import java.time.Instant;

/** Respuesta de POST /api/auth/login de usuarios-service. */
public record RespuestaLogin(String token, String tipo, Instant expiraEn, UsuarioResumen usuario) {
}
