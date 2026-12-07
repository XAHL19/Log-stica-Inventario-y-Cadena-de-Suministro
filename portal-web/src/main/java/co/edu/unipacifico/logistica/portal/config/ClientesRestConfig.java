package co.edu.unipacifico.logistica.portal.config;

import co.edu.unipacifico.logistica.portal.seguridad.UsuarioPortal;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestClient;

/**
 * Un RestClient por microservicio. Todos comparten dos decisiones:
 *
 *  1. TIEMPOS DE ESPERA: conexión y lectura con límite. Si un servicio está caído o lento, la llamada
 *     falla en pocos segundos en lugar de dejar al usuario esperando indefinidamente.
 *  2. RELEVO DEL TOKEN: cada petición sale con la cabecera "Authorization: Bearer <token>" del usuario que
 *     tiene la sesión abierta. Así los servicios saben quién llama y aplican sus permisos.
 */
@Configuration
public class ClientesRestConfig {

    /** Añade el token del usuario con sesión a cada llamada (si la petición no trae ya otra autorización). */
    private static final ClientHttpRequestInterceptor RELEVO_DE_TOKEN = (peticion, cuerpo, ejecucion) -> {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioPortal usuario
                && !peticion.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {
            peticion.getHeaders().setBearerAuth(usuario.token());
        }
        return ejecucion.execute(peticion, cuerpo);
    };

    @Bean("restUsuarios")
    RestClient restUsuarios(RestClient.Builder base, PropiedadesPortal propiedades) {
        return crear(base, propiedades.usuariosUrl(), propiedades.timeoutConexion(), propiedades.timeoutLectura());
    }

    @Bean("restCatalogo")
    RestClient restCatalogo(RestClient.Builder base, PropiedadesPortal propiedades) {
        return crear(base, propiedades.catalogoUrl(), propiedades.timeoutConexion(), propiedades.timeoutLectura());
    }

    @Bean("restInventario")
    RestClient restInventario(RestClient.Builder base, PropiedadesPortal propiedades) {
        return crear(base, propiedades.inventarioUrl(), propiedades.timeoutConexion(), propiedades.timeoutLectura());
    }

    /** Despachos espera hasta 8 s a inventario, así que el portal le concede más tiempo que a los demás (ver PropiedadesPortal). */
    @Bean("restDespachos")
    RestClient restDespachos(RestClient.Builder base, PropiedadesPortal propiedades) {
        return crear(base, propiedades.despachosUrl(), propiedades.timeoutConexion(), propiedades.timeoutLecturaDespachos());
    }

    private static RestClient crear(RestClient.Builder base, String url, Duration conexion, Duration lectura) {
        // HTTP/1.1 explícito: evita la negociación "h2c" del cliente JDK, innecesaria entre servicios locales.
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(conexion)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(lectura);
        return base.clone()
                .baseUrl(url)
                .requestFactory(fabrica)
                .requestInterceptor(RELEVO_DE_TOKEN)
                .build();
    }
}
