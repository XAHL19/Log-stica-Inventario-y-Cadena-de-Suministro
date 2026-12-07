package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.EstadoServicios;
import co.edu.unipacifico.logistica.portal.cliente.EstadoServicios.Estado;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Estado de las aplicaciones en formato JSON. Lo consulta js/app.js cada 15 segundos para pintar
 * el indicador "Servicios en línea" del encabezado y las pastillas del tablero.
 *
 * Es la forma de ver una caída parcial en vivo: si se detiene un microservicio, su punto se pone rojo
 * mientras el resto del portal sigue funcionando.
 */
@RestController
public class EstadoPortalController {

    private final EstadoServicios estadoServicios;

    public EstadoPortalController(EstadoServicios estadoServicios) {
        this.estadoServicios = estadoServicios;
    }

    /** Los cuatro microservicios más el propio portal (que, si responde esta petición, está en línea). */
    @GetMapping(value = "/portal/estado", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<Estado> estado() {
        List<Estado> todos = new ArrayList<>(estadoServicios.consultar());
        todos.add(new Estado("portal", ServletUriComponentsBuilder.fromCurrentContextPath().toUriString(), true));
        return todos;
    }
}
