package co.edu.unipacifico.logistica.usuarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Microservicio de USUARIOS (puerto 8091).
 *
 * Responsabilidad: es el dueño de las cuentas, los roles y el inicio de sesión.
 * - Guarda sus datos en su propio esquema de MariaDB: logistica_usuarios.
 * - Verifica la clave (BCrypt) y entrega un token JWT firmado. Los demás servicios solo
 *   verifican ese token; nunca ven claves ni leen estas tablas.
 *
 * Es una aplicación Spring Boot independiente: se compila y arranca sola (./mvnw spring-boot:run).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class UsuariosServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UsuariosServiceApplication.class, args);
    }
}
