package co.edu.unipacifico.logistica.despachos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Dónde están los otros servicios y cuánto esperarlos (propiedades logistica.servicios.* del application.properties).
 *
 * @param catalogoUrl     dirección base de catalogo-service (clientes y productos)
 * @param inventarioUrl   dirección base de inventario-service (bodegas, existencias y movimientos de stock)
 * @param usuariosUrl     dirección base de usuarios-service (transportadores)
 * @param timeoutConexion tiempo máximo para abrir la conexión
 * @param timeoutLectura  tiempo máximo para recibir la respuesta. Sin esto, un servicio colgado dejaría
 *                        colgados también a todos los que lo llaman.
 */
@ConfigurationProperties(prefix = "logistica.servicios")
public record PropiedadesServicios(
        @DefaultValue("http://localhost:8092") String catalogoUrl,
        @DefaultValue("http://localhost:8093") String inventarioUrl,
        @DefaultValue("http://localhost:8091") String usuariosUrl,
        @DefaultValue("2s") Duration timeoutConexion,
        @DefaultValue("8s") Duration timeoutLectura) {
}
