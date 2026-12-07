package co.edu.unipacifico.logistica.inventario.config;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Piezas comunes de seguridad y tiempo.
 *
 * A diferencia de usuarios-service, este servicio NO firma tokens: solo los verifica con la misma
 * clave compartida (HS256). Si la firma no coincide o el token venció, la petición se rechaza con 401.
 */
@Configuration
public class ConfiguracionJwt {

    /** Reloj del sistema como bean: en las pruebas se puede sustituir por uno fijo. */
    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }

    /** Clave de verificación construida desde logistica.seguridad.jwt-secreto. */
    @Bean
    SecretKey claveJwt(PropiedadesSeguridad propiedades) {
        byte[] bytes = propiedades.jwtSecreto().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "logistica.seguridad.jwt-secreto debe tener al menos 32 caracteres (requisito de HS256).");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey claveJwt) {
        return NimbusJwtDecoder.withSecretKey(claveJwt).macAlgorithm(MacAlgorithm.HS256).build();
    }

    /**
     * Convierte el claim "roles" del token en autoridades de Spring Security.
     * Los roles ya vienen con el prefijo ROLE_ (por ejemplo ROLE_ADMIN), así que no se agrega otro.
     */
    @Bean
    JwtAuthenticationConverter convertidorJwt() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("roles");
        autoridades.setAuthorityPrefix("");
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }
}
