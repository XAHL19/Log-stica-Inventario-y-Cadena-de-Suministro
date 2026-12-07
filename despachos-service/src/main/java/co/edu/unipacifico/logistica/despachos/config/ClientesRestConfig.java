package co.edu.unipacifico.logistica.despachos.config;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;

/**
 * Los tres clientes HTTP de despachos (catálogo, usuarios e inventario). Todos comparten dos decisiones importantes:
 *
 *  1. TIEMPOS DE ESPERA: si un servicio está caído o lento, la llamada falla en pocos segundos
 *     en lugar de dejar al usuario esperando.
 *  2. RELEVO DEL TOKEN: la petición sale con el mismo token del usuario que llamó a este servicio. Así el servicio
 *     consultado sabe quién pregunta y aplica SUS permisos; despachos no tiene una "cuenta maestra".
 *
 * NO hay reintentos automáticos en ninguno. Las lecturas se pueden repetir sin riesgo, pero las escrituras (mover
 * stock) solo se repiten de forma explícita y con la misma clave de idempotencia (ver DespachoService).
 */
@Configuration
public class ClientesRestConfig {

    private static final ClientHttpRequestInterceptor RELEVO_DE_TOKEN = (peticion, cuerpo, ejecucion) -> {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion instanceof JwtAuthenticationToken jwt
                && !peticion.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {
            peticion.getHeaders().setBearerAuth(jwt.getToken().getTokenValue());
        }
        return ejecucion.execute(peticion, cuerpo);
    };

    @Bean("restCatalogo")
    RestClient restCatalogo(RestClient.Builder base, PropiedadesServicios propiedades) {
        return construir(base, propiedades.catalogoUrl(), propiedades);
    }

    @Bean("restUsuarios")
    RestClient restUsuarios(RestClient.Builder base, PropiedadesServicios propiedades) {
        return construir(base, propiedades.usuariosUrl(), propiedades);
    }

    @Bean("restInventario")
    RestClient restInventario(RestClient.Builder base, PropiedadesServicios propiedades) {
        return construir(base, propiedades.inventarioUrl(), propiedades);
    }

    private static RestClient construir(RestClient.Builder base, String url, PropiedadesServicios propiedades) {
        // HTTP/1.1 explícito: evita la negociación "h2c" del cliente JDK, innecesaria entre servicios locales.
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(propiedades.timeoutConexion())
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(propiedades.timeoutLectura());
        return base.clone()
                .baseUrl(url)
                .requestFactory(fabrica)
                .requestInterceptor(RELEVO_DE_TOKEN)
                .build();
    }
}
