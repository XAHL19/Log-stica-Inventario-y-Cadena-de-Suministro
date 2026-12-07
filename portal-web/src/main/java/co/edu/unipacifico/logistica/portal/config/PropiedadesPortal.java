package co.edu.unipacifico.logistica.portal.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración del portal (prefijo "logistica.portal" en application.properties).
 *
 * @param usuariosUrl      dirección base de usuarios-service
 * @param catalogoUrl      dirección base de catalogo-service
 * @param inventarioUrl    dirección base de inventario-service
 * @param despachosUrl     dirección base de despachos-service
 * @param timeoutConexion  máximo para establecer la conexión con un servicio
 * @param timeoutLectura   máximo para esperar su respuesta una vez conectado
 * @param timeoutLecturaDespachos máximo para esperar a despachos-service. Es MAYOR que el anterior a propósito:
 *                         despachos-service espera hasta 8 s a inventario-service, y el portal debe darle tiempo de
 *                         contestar "inventario no respondió" en lugar de rendirse al mismo tiempo y quedarse sin saber.
 *                         Regla general: el tiempo de espera de quien llama debe superar el de quien es llamado.
 * @param mostrarCuentasDemo muestra las cuentas de demostración en la pantalla de acceso
 */
@ConfigurationProperties(prefix = "logistica.portal")
public record PropiedadesPortal(
        @DefaultValue("http://localhost:8091") String usuariosUrl,
        @DefaultValue("http://localhost:8092") String catalogoUrl,
        @DefaultValue("http://localhost:8093") String inventarioUrl,
        @DefaultValue("http://localhost:8094") String despachosUrl,
        @DefaultValue("2s") Duration timeoutConexion,
        @DefaultValue("8s") Duration timeoutLectura,
        @DefaultValue("15s") Duration timeoutLecturaDespachos,
        @DefaultValue("true") boolean mostrarCuentasDemo) {
}
