package co.edu.unipacifico.logistica.portal.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

/**
 * Qué muestran las pantallas a cada rol. Estos permisos solo deciden qué botones y menús se dibujan; la protección real
 * está en SeguridadPortalConfig y en las APIs (se prueban aparte), pero un botón de más o de menos confunde igual.
 */
class PermisosTest {

    private static Permisos de(String... roles) {
        return new Permisos(List.of(roles));
    }

    @Test
    @DisplayName("El administrador puede todo lo operativo")
    void administrador() {
        Permisos p = de(Roles.ADMIN);
        assertThat(p.isAdmin()).isTrue();
        assertThat(p.isEditarCatalogos()).isTrue();
        assertThat(p.isBodega()).isTrue();
        assertThat(p.isAnular()).isTrue();
        assertThat(p.isGestionDespachos()).isTrue();
        assertThat(p.isDespachar()).isTrue();
        assertThat(p.isEntregar()).isTrue();
        assertThat(p.isSoloTransportador()).isFalse();
        assertThat(p.isSinRol()).isFalse();
    }

    @Test
    @DisplayName("El coordinador gestiona despachos y catálogos igual que el administrador, pero no administra usuarios")
    void coordinador() {
        Permisos p = de(Roles.COORDINADOR);
        assertThat(p.isAdmin()).isFalse();
        assertThat(p.isEditarCatalogos()).isTrue();
        assertThat(p.isGestionDespachos()).isTrue();
        assertThat(p.isAnular()).isTrue();
        assertThat(p.isEntregar()).isTrue();
    }

    @Test
    @DisplayName("El auxiliar trabaja en bodega y saca la mercancía, pero no crea despachos, no anula ni registra entregas")
    void auxiliar() {
        Permisos p = de(Roles.AUXILIAR_BODEGA);
        assertThat(p.isBodega()).isTrue();
        assertThat(p.isDespachar()).isTrue();
        assertThat(p.isVerDespachos()).isTrue();
        assertThat(p.isEditarCatalogos()).isFalse();
        assertThat(p.isAnular()).isFalse();
        assertThat(p.isGestionDespachos()).isFalse();
        assertThat(p.isEntregar()).isFalse();
    }

    @Test
    @DisplayName("El transportador solo ve sus despachos y registra su entrega o devolución")
    void transportador() {
        Permisos p = de(Roles.TRANSPORTADOR);
        assertThat(p.isSoloTransportador()).isTrue();
        assertThat(p.isVerDespachos()).isTrue();
        assertThat(p.isEntregar()).isTrue();
        assertThat(p.isBodega()).isFalse();
        assertThat(p.isDespachar()).isFalse();
        assertThat(p.isGestionDespachos()).isFalse();
    }

    @Test
    @DisplayName("Quien además de transportador tiene un rol de bodega ya no es «solo transportador»")
    void transportadorConRolDeBodega() {
        assertThat(de(Roles.TRANSPORTADOR, Roles.AUXILIAR_BODEGA).isSoloTransportador()).isFalse();
    }

    @Test
    @DisplayName("Una cuenta recién registrada no puede nada hasta que le asignen un rol")
    void sinRol() {
        Permisos p = de(Roles.SIN_ROL);
        assertThat(p.isSinRol()).isTrue();
        assertThat(p.isBodega()).isFalse();
        assertThat(p.isVerDespachos()).isFalse();
        assertThat(p.isEntregar()).isFalse();
    }

    @Test
    @DisplayName("Permisos.de(null) (sin sesión) no permite nada")
    void sinSesion() {
        Permisos p = Permisos.de(null);
        assertThat(p.isVerDespachos()).isFalse();
        assertThat(p.isAdmin()).isFalse();
        assertThat(p.isSinRol()).isTrue();
    }

    @Test
    @DisplayName("Permisos.de lee los roles de la sesión")
    void deLaSesion() {
        var sesion = new UsernamePasswordAuthenticationToken("coord", null, AuthorityUtils.createAuthorityList(Roles.COORDINADOR));
        assertThat(Permisos.de(sesion).isGestionDespachos()).isTrue();
    }
}
