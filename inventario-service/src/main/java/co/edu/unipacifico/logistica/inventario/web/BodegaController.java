package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.BodegaService;
import co.edu.unipacifico.logistica.inventario.web.dto.BodegaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.BodegaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.EstadoSolicitud;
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
 * API de bodegas. Las bodegas no se eliminan: se desactivan (los documentos y el kardex las mencionan).
 *
 *   GET    /api/bodegas?filtro=&soloActivas=&ids=1,2   listar (cualquier rol de trabajo)
 *   GET    /api/bodegas/{id}                           consultar una
 *   POST   /api/bodegas                                crear (ADMIN, COORDINADOR) -> 201 + Location
 *   PUT    /api/bodegas/{id}                           editar
 *   PATCH  /api/bodegas/{id}/estado                    activar / desactivar (no se desactiva si todavía guarda mercancía)
 */
@RestController
@RequestMapping("/api/bodegas")
public class BodegaController {

    private final BodegaService servicio;

    public BodegaController(BodegaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<BodegaRespuesta> listar(@RequestParam(required = false) String filtro,
                                        @RequestParam(defaultValue = "false") boolean soloActivas,
                                        @RequestParam(required = false) List<Long> ids) {
        return servicio.listar(filtro, soloActivas, ids);
    }

    @GetMapping("/{id}")
    public BodegaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<BodegaRespuesta> crear(@Valid @RequestBody BodegaSolicitud solicitud) {
        BodegaRespuesta creada = servicio.crear(solicitud);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PutMapping("/{id}")
    public BodegaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody BodegaSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    public BodegaRespuesta cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoSolicitud estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }
}
