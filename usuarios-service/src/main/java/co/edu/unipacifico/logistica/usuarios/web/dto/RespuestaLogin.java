package co.edu.unipacifico.logistica.usuarios.web.dto;

import java.time.Instant;

/** Respuesta de un inicio de sesión correcto: el token y los datos del usuario. */
public record RespuestaLogin(
        /** Token JWT que se envía en las demás peticiones: Authorization: Bearer {token}. */
        String token,
        String tipo,
        /** Momento en que el token deja de ser válido. */
        Instant expiraEn,
        UsuarioResumen usuario) {
}
