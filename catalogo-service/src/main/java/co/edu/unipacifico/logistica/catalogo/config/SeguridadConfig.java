package co.edu.unipacifico.logistica.catalogo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protección de la API de catálogo.
 *
 *  - Sin sesión ni cookies: cada petición trae su token en la cabecera  Authorization: Bearer ...
 *  - CONSULTAR (GET): cualquier rol de trabajo. Los demás servicios también consultan con el token
 *    del usuario que está operando (el portal se lo reenvía).
 *  - ESCRIBIR (POST, PUT, PATCH, DELETE): solo ADMIN y COORDINADOR, que son quienes gestionan el catálogo.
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
                .requestMatchers(HttpMethod.GET, "/api/**").hasAnyAuthority(
                        Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR)
                .requestMatchers("/api/**").hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR)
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
