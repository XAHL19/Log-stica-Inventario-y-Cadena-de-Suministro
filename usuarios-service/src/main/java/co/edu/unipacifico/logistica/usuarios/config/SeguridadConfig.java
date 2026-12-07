package co.edu.unipacifico.logistica.usuarios.config;

import co.edu.unipacifico.logistica.usuarios.dominio.Roles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protección de la API de usuarios.
 *
 *  - Sin sesión ni cookies: cada petición trae su token en la cabecera  Authorization: Bearer ...
 *  - Públicas: el inicio de sesión, el registro y la salud del servicio.
 *  - Cualquier usuario con token válido puede consultar su perfil y la lista de transportadores
 *    (otros servicios la necesitan para validar despachos).
 *  - Todo lo demás de /api/usuarios (listar, cambiar roles, desbloquear) es solo para ROLE_ADMIN.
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
                .requestMatchers("/api/auth/login", "/api/auth/registro").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/api/usuarios/yo", "/api/usuarios/transportadores",
                                 "/api/usuarios/transportadores/**").authenticated()
                .requestMatchers("/api/usuarios/**").hasAuthority(Roles.ADMIN)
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
