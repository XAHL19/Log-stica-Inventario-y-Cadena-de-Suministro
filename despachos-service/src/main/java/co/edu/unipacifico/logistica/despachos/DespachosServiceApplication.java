package co.edu.unipacifico.logistica.despachos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Microservicio de DESPACHOS (puerto 8094).
 *
 * Responsabilidad: es el único dueño de los pedidos de entrega y de su recorrido.
 *   - crear el despacho (cliente, bodega de origen, productos, dirección y transportador)
 *   - asignar o cambiar el transportador mientras el despacho no ha salido
 *   - dar salida (la mercancía sale de la bodega), entregar, registrar una devolución o cancelar
 *   - guardar el seguimiento: quién cambió el estado, cuándo y por qué
 *
 * - Guarda sus datos en su propio esquema de MariaDB: logistica_despachos (cuenta svc_despachos).
 * - NO es dueño del stock, de los clientes, de los productos ni de los usuarios: guarda su id y una copia del
 *   nombre, y se lo pregunta al servicio dueño (catalogo 8092, usuarios 8091, inventario 8093).
 * - Es el servicio que más se coordina con otros: dar salida o registrar una devolución mueve el stock en
 *   inventario-service. Como no hay una transacción que cubra dos bases de datos, usa una CLAVE de idempotencia
 *   por operación y anota en su propia base que una operación quedó pendiente de confirmar (ver DespachoService).
 * - No firma tokens: solo VERIFICA los JWT que emite usuarios-service, y los reenvía a los servicios que consulta.
 *
 * Es una aplicación Spring Boot independiente: se compila y arranca sola (./mvnw spring-boot:run).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DespachosServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DespachosServiceApplication.class, args);
    }
}
