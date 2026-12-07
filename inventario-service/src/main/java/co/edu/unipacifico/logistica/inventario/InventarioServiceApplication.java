package co.edu.unipacifico.logistica.inventario;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Microservicio de INVENTARIO (puerto 8093).
 *
 * Responsabilidad: es el único dueño del STOCK. Nadie más puede cambiarlo; los demás servicios se lo piden por HTTP.
 *   - bodegas
 *   - existencias (cuánto hay de cada producto en cada bodega) y el kardex (historial de movimientos)
 *   - entradas de proveedor, salidas (venta, merma, ajuste, consumo) y transferencias entre bodegas
 *   - alertas de stock mínimo, reportes y CSV
 *   - movimientos pedidos por despachos-service (despacho y devolución), con clave de idempotencia
 *
 * - Guarda sus datos en su propio esquema de MariaDB: logistica_inventario (cuenta svc_inventario).
 * - Los productos, proveedores y clientes NO son suyos: guarda su id y una copia del nombre, y le pregunta
 *   a catalogo-service (puerto 8092) para validarlos. Si el catálogo no responde, las consultas de stock
 *   siguen funcionando (usan la copia) y solo se rechaza el registro de documentos nuevos.
 * - No firma tokens: solo VERIFICA los JWT que emite usuarios-service, y los reenvía al catálogo.
 *
 * Es una aplicación Spring Boot independiente: se compila y arranca sola (./mvnw spring-boot:run).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class InventarioServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventarioServiceApplication.class, args);
    }
}
