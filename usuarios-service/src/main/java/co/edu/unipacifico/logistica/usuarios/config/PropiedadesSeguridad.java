package co.edu.unipacifico.logistica.usuarios.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Parámetros de seguridad que se leen de application.properties (prefijo "logistica.seguridad").
 *
 * @param jwtSecreto      clave compartida con la que se firman los tokens (mínimo 32 caracteres)
 * @param jwtDuracion     cuánto dura un token desde que se emite
 * @param maxIntentos     claves incorrectas seguidas que se toleran antes de bloquear la cuenta
 * @param duracionBloqueo tiempo que la cuenta queda bloqueada
 */
@ConfigurationProperties(prefix = "logistica.seguridad")
public record PropiedadesSeguridad(
        String jwtSecreto,
        @DefaultValue("8h") Duration jwtDuracion,
        @DefaultValue("5") int maxIntentos,
        @DefaultValue("15m") Duration duracionBloqueo) {
}
