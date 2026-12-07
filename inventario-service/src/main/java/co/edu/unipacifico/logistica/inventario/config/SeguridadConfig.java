package co.edu.unipacifico.logistica.inventario.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protección de la API de inventario.
 *
 *  - Sin sesión ni cookies: cada petición trae su token en la cabecera  Authorization: Bearer ...
 *  - Las reglas se evalúan en orden: la primera que coincide decide.
 *
 *    BODEGAS     consultar: cualquier rol de trabajo (despachos las muestra al transportador).
 *                crear, editar, activar: ADMIN y COORDINADOR.
 *    ANULAR      una entrada o una salida registrada: solo ADMIN y COORDINADOR.
 *    OPERACIONES movimientos pedidos por despachos-service: cualquier rol de trabajo; el servicio exige además
 *                que el DESPACHO (sale mercancía) lo pida alguien de bodega y la DEVOLUCIÓN pueda pedirla el transportador.
 *    RESTO       consultar y registrar entradas, salidas y transferencias: ADMIN, COORDINADOR y AUXILIAR_BODEGA.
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

                .requestMatchers(HttpMethod.GET, "/api/bodegas", "/api/bodegas/**").hasAnyAuthority(
                        Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR)
                .requestMatchers("/api/bodegas", "/api/bodegas/**").hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR)

                .requestMatchers(HttpMethod.POST, "/api/entradas/*/anulacion", "/api/salidas/*/anulacion")
                        .hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR)

                .requestMatchers(HttpMethod.POST, "/api/operaciones").hasAnyAuthority(
                        Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR)

                .requestMatchers("/api/**").hasAnyAuthority(Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA)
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
