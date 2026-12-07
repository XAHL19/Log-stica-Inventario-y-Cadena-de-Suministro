package co.edu.unipacifico.logistica.inventario.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros de seguridad que se leen de application.properties (prefijo "logistica.seguridad").
 *
 * @param jwtSecreto clave compartida con la que usuarios-service firma los tokens (mínimo 32 caracteres).
 *                   Este servicio solo la usa para VERIFICAR la firma.
 */
@ConfigurationProperties(prefix = "logistica.seguridad")
public record PropiedadesSeguridad(String jwtSecreto) {
}
