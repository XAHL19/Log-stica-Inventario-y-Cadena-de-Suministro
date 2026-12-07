package co.edu.unipacifico.logistica.usuarios.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Piezas comunes de seguridad y tiempo.
 *
 * Este servicio es el único que FIRMA tokens (JwtEncoder). Los otros servicios tienen la
 * misma clave solo para VERIFICARLOS (JwtDecoder). Se usa HS256 (clave simétrica) porque en el
 * laboratorio todos los procesos comparten la misma configuración.
 */
@Configuration
public class ConfiguracionJwt {

    /** Reloj del sistema como bean: en las pruebas se sustituye por uno fijo. */
    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }

    /** Codifica las claves con BCrypt (cada hash lleva su propia sal). */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Clave de firma construida desde logistica.seguridad.jwt-secreto. */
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
    JwtEncoder jwtEncoder(SecretKey claveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveJwt));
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
