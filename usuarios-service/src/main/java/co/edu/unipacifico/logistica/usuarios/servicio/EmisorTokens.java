package co.edu.unipacifico.logistica.usuarios.servicio;

import co.edu.unipacifico.logistica.usuarios.config.PropiedadesSeguridad;
import co.edu.unipacifico.logistica.usuarios.dominio.Usuario;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Fabrica el token JWT que prueba quién es el usuario ante los demás servicios.
 *
 * El token lleva: sub (login), uid (id), nombre, roles, fecha de emisión y de vencimiento.
 * Va firmado con HS256: si alguien cambia un solo carácter, los servicios lo rechazan.
 */
@Component
public class EmisorTokens {

    /** El token ya firmado y el momento en que vence. */
    public record TokenEmitido(String valor, Instant expiraEn) {
    }

    private final JwtEncoder codificador;
    private final PropiedadesSeguridad propiedades;

    public EmisorTokens(JwtEncoder codificador, PropiedadesSeguridad propiedades) {
        this.codificador = codificador;
        this.propiedades = propiedades;
    }

    public TokenEmitido emitir(Usuario usuario, Instant ahora) {
        Instant vence = ahora.plus(propiedades.jwtDuracion());
        JwtClaimsSet datos = JwtClaimsSet.builder()
                .issuer("usuarios-service")
                .subject(usuario.getLogin())
                .issuedAt(ahora)
                .expiresAt(vence)
                .claim("uid", usuario.getId())
                .claim("nombre", usuario.nombreCompleto())
                .claim("roles", usuario.nombresDeRoles())
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String valor = codificador.encode(JwtEncoderParameters.from(cabecera, datos)).getTokenValue();
        return new TokenEmitido(valor, vence);
    }
}
