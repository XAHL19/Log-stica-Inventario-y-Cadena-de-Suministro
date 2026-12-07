package co.edu.unipacifico.logistica.portal.config;

import co.edu.unipacifico.logistica.portal.seguridad.ManejadorFalloLogin;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Permisos por rol de las páginas del portal. Las reglas se evalúan en orden: la primera que coincide decide.
 *
 * Administrador          todo, incluida la gestión de usuarios.
 * Coordinador logístico  catálogos, entradas, salidas, transferencias, despachos, inventario y reportes.
 * Auxiliar de bodega     consulta catálogos; registra entradas, salidas y transferencias;
 *                        despacha (pone en ruta) y consulta inventario y reportes.
 * Transportador          solo sus despachos: los ve y registra la entrega o la devolución.
 *
 * Esta es la primera barrera. La segunda es la API de cada microservicio, que vuelve a revisar el rol
 * que viaja dentro del token: aunque alguien llamara directamente a un servicio, no se salta los permisos.
 *
 * El inicio de sesión no se valida contra una tabla del portal sino contra usuarios-service
 * (ver ProveedorAutenticacionApi).
 */
@Configuration
public class SeguridadPortalConfig {

    private static final String ADMIN = "ADMIN";
    private static final String COORDINADOR = "COORDINADOR";
    private static final String AUXILIAR = "AUXILIAR_BODEGA";
    private static final String TRANSPORTADOR = "TRANSPORTADOR";

    private static final String[] CATALOGOS = {"/proveedores", "/clientes", "/categorias", "/bodegas", "/productos"};

    @Bean
    SecurityFilterChain cadenaDeSeguridad(HttpSecurity http, ManejadorFalloLogin manejadorFallo) throws Exception {
        http.authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/", "/home", "/registro", "/login", "/acceso-denegado",
                                 "/css/**", "/js/**", "/img/**", "/favicon.ico", "/actuator/health").permitAll()

                .requestMatchers("/usuarios/**", "/guia-de-estilo").hasRole(ADMIN)

                // Catálogos: crear, editar y eliminar solo administrador y coordinador; consultar también el auxiliar.
                .requestMatchers(rutas(CATALOGOS, "/crear", "/editar/**", "/estado/**", "/eliminar/**")).hasAnyRole(ADMIN, COORDINADOR)
                .requestMatchers(rutas(CATALOGOS, "/**")).hasAnyRole(ADMIN, COORDINADOR, AUXILIAR)

                // Movimientos de bodega
                .requestMatchers("/entradas/*/anular", "/salidas/*/anular").hasAnyRole(ADMIN, COORDINADOR)
                .requestMatchers("/entradas/**", "/salidas/**", "/transferencias/**",
                                 "/existencias/**", "/movimientos/**", "/reportes/**")
                        .hasAnyRole(ADMIN, COORDINADOR, AUXILIAR)

                // Despachos
                .requestMatchers("/despachos/crear", "/despachos/*/cancelar", "/despachos/*/asignar")
                        .hasAnyRole(ADMIN, COORDINADOR)
                .requestMatchers("/despachos/*/despachar").hasAnyRole(ADMIN, COORDINADOR, AUXILIAR)
                .requestMatchers("/despachos/*/entregar", "/despachos/*/devolver")
                        .hasAnyRole(ADMIN, COORDINADOR, TRANSPORTADOR)
                .requestMatchers("/despachos/**").hasAnyRole(ADMIN, COORDINADOR, AUXILIAR, TRANSPORTADOR)

                .anyRequest().authenticated())
            .formLogin(login -> login
                .loginPage("/login")
                .loginProcessingUrl("/login")
                // Siempre al tablero. Volver a «la última dirección pedida» falla en la práctica: el navegador pide por su
                // cuenta direcciones que el portal no tiene (con las herramientas de desarrollador abiertas, Chrome pide
                // /.well-known/appspecific/com.chrome.devtools.json), Spring las guarda porque todo lo no público exige
                // sesión, y la persona terminaría en un 404 justo después de entrar.
                .defaultSuccessUrl("/principal", true)
                .failureHandler(manejadorFallo)
                .permitAll())
            .logout(logout -> logout
                .logoutSuccessUrl("/login?logout")
                .deleteCookies("JSESSIONID"))
            // Una sesión vencida por inactividad vuelve al acceso con un aviso, no con un error.
            .sessionManagement(sesion -> sesion.invalidSessionUrl("/login?expirada"))
            .exceptionHandling(errores -> errores.accessDeniedPage("/acceso-denegado"));
        return http.build();
    }

    /** Combina cada módulo con cada sufijo: {"/productos"} y {"/crear"} dan "/productos/crear". */
    private static String[] rutas(String[] modulos, String... sufijos) {
        String[] resultado = new String[modulos.length * sufijos.length];
        int i = 0;
        for (String modulo : modulos) {
            for (String sufijo : sufijos) {
                resultado[i++] = modulo + sufijo;
            }
        }
        return resultado;
    }
}
