package co.edu.unipacifico.logistica.portal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * PORTAL WEB (puerto 8090).
 *
 * Es la única parte que el usuario ve en el navegador: páginas Thymeleaf, formularios y la sesión.
 * NO tiene acceso a ninguna base de datos. Para mostrar o guardar algo llama, con RestClient, a la API
 * del microservicio dueño del dato:
 *
 *   usuarios-service   8091   cuentas, roles e inicio de sesión (emite el token JWT)
 *   catalogo-service   8092   productos, categorías, proveedores y clientes
 *   inventario-service 8093   bodegas, existencias, kardex, entradas, salidas y transferencias
 *   despachos-service  8094   órdenes de despacho y su seguimiento
 *
 * El token JWT que entrega el servicio de usuarios al iniciar sesión se guarda en la sesión del servidor
 * (nunca en el navegador) y el portal lo reenvía en cada llamada a una API.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PortalApplication {

    public static void main(String[] args) {
        SpringApplication.run(PortalApplication.class, args);
    }
}
