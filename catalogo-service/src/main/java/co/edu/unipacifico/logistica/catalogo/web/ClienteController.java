package co.edu.unipacifico.logistica.catalogo.web;

import co.edu.unipacifico.logistica.catalogo.servicio.ClienteService;
import co.edu.unipacifico.logistica.catalogo.web.dto.ClienteRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ClienteSolicitud;
import co.edu.unipacifico.logistica.catalogo.web.dto.EstadoSolicitud;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * API de clientes. Los clientes no se eliminan: se desactivan (despachos guarda su id en cada orden).
 *
 *   GET    /api/clientes?filtro=&soloActivos=&ids=1,2   listar (cualquier rol de trabajo)
 *   GET    /api/clientes/{id}                           consultar uno
 *   POST   /api/clientes                                crear (ADMIN, COORDINADOR) -> 201 + Location
 *   PUT    /api/clientes/{id}                           editar
 *   PATCH  /api/clientes/{id}/estado                    activar / desactivar
 */
@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private final ClienteService servicio;

    public ClienteController(ClienteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ClienteRespuesta> listar(@RequestParam(required = false) String filtro,
                                         @RequestParam(defaultValue = "false") boolean soloActivos,
                                         @RequestParam(required = false) List<Long> ids) {
        return servicio.listar(filtro, soloActivos, ids);
    }

    @GetMapping("/{id}")
    public ClienteRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<ClienteRespuesta> crear(@Valid @RequestBody ClienteSolicitud solicitud) {
        ClienteRespuesta creado = servicio.crear(solicitud);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PutMapping("/{id}")
    public ClienteRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody ClienteSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    public ClienteRespuesta cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoSolicitud estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }
}
