package co.edu.unipacifico.logistica.despachos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protección de la API de despachos.
 *
 *  - Sin sesión ni cookies: cada petición trae su token en la cabecera  Authorization: Bearer ...
 *  - Las reglas se evalúan en orden: la primera que coincide decide.
 *
 *    CONSULTAR   ADMIN, COORDINADOR, AUXILIAR_BODEGA y TRANSPORTADOR. El transportador solo ve SUS despachos
 *                (lo filtra DespachoService, porque depende de quién pregunta y no de la ruta).
 *    CREAR       ADMIN y COORDINADOR; también reasignar el transportador y cancelar.
 *    DAR SALIDA  ADMIN, COORDINADOR y AUXILIAR_BODEGA: sacan la mercancía de la bodega.
 *    ENTREGAR    ADMIN, COORDINADOR y TRANSPORTADOR (este último solo los suyos); lo mismo la devolución.
 *
 *  - Un usuario sin rol asignado (ROLE_USER) no puede ni consultar.
 */
@Configuration
public class SeguridadConfig {

    @Bean
    SecurityFilterChain cadenaDeSeguridad(HttpSecurity http, JwtAuthenticationConverter convertidor)
            throws Exception {
        http
            // API sin cookies de sesión: no aplica la protección CSRF (que existe para formularios del navegador).
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()

                .requestMatchers(HttpMethod.GET, "/api/despachos", "/api/despachos/**").hasAnyAuthority(
                        Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR)

                .requestMatchers(HttpMethod.POST, "/api/despachos", "/api/despachos/*/asignacion",
                        "/api/despachos/*/cancelacion").hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR)

                .requestMatchers(HttpMethod.POST, "/api/despachos/*/salida").hasAnyAuthority(
                        Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA)

                .requestMatchers(HttpMethod.POST, "/api/despachos/*/entrega", "/api/despachos/*/devolucion")
                        .hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR, Roles.TRANSPORTADOR)

                // Cualquier otra ruta de la API no existe para nadie.
                .requestMatchers("/api/**").denyAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(servidor -> servidor
                .jwt(jwt -> jwt.jwtAuthenticationConverter(convertidor))
                .authenticationEntryPoint(RespuestasSeguridad.NO_AUTENTICADO)
                .accessDeniedHandler(RespuestasSeguridad.SIN_PERMISO))
            .exceptionHandling(errores -> errores
                .authenticationEntryPoint(RespuestasSeguridad.NO_AUTENTICADO)
                .accessDeniedHandler(RespuestasSeguridad.SIN_PERMISO));
        return http.build();
    }
}
