package co.edu.unipacifico.logistica.catalogo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Microservicio de CATÁLOGO (puerto 8092).
 *
 * Responsabilidad: es el dueño de los datos maestros del sistema:
 *   - categorías y productos (código, precios, stock mínimo y máximo)
 *   - proveedores
 *   - clientes
 *
 * - Guarda sus datos en su propio esquema de MariaDB: logistica_catalogo (cuenta svc_catalogo).
 * - No firma tokens: solo VERIFICA los JWT que emite usuarios-service.
 * - Los demás servicios (inventario, despachos) guardan únicamente el id de un producto o de un
 *   cliente y le preguntan a esta API por sus datos. Por eso aquí nada se borra: se desactiva.
 *
 * Es una aplicación Spring Boot independiente: se compila y arranca sola (./mvnw spring-boot:run).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CatalogoServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogoServiceApplication.class, args);
    }
}
