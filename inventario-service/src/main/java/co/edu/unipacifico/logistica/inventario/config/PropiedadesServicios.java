package co.edu.unipacifico.logistica.inventario.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Dónde están los otros servicios y cuánto esperarlos (propiedades logistica.servicios.* del application.properties).
 *
 * @param catalogoUrl     dirección base de catalogo-service
 * @param timeoutConexion tiempo máximo para abrir la conexión
 * @param timeoutLectura  tiempo máximo para recibir la respuesta. Sin esto, un servicio colgado dejaría
 *                        colgados también a todos los que lo llaman.
 */
@ConfigurationProperties(prefix = "logistica.servicios")
public record PropiedadesServicios(
        @DefaultValue("http://localhost:8092") String catalogoUrl,
        @DefaultValue("2s") Duration timeoutConexion,
        @DefaultValue("8s") Duration timeoutLectura) {
}
