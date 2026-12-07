package co.edu.unipacifico.logistica.catalogo.web;

import co.edu.unipacifico.logistica.catalogo.servicio.ProveedorService;
import co.edu.unipacifico.logistica.catalogo.web.dto.EstadoSolicitud;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProveedorRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProveedorSolicitud;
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
 * API de proveedores. Los proveedores no se eliminan: se desactivan (inventario guarda su id en las entradas).
 *
 *   GET    /api/proveedores?filtro=&soloActivos=&ids=1,2   listar (cualquier rol de trabajo)
 *   GET    /api/proveedores/{id}                           consultar uno
 *   POST   /api/proveedores                                crear (ADMIN, COORDINADOR) -> 201 + Location
 *   PUT    /api/proveedores/{id}                           editar
 *   PATCH  /api/proveedores/{id}/estado                    activar / desactivar
 */
@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService servicio;

    public ProveedorController(ProveedorService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ProveedorRespuesta> listar(@RequestParam(required = false) String filtro,
                                           @RequestParam(defaultValue = "false") boolean soloActivos,
                                           @RequestParam(required = false) List<Long> ids) {
        return servicio.listar(filtro, soloActivos, ids);
    }

    @GetMapping("/{id}")
    public ProveedorRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<ProveedorRespuesta> crear(@Valid @RequestBody ProveedorSolicitud solicitud) {
        ProveedorRespuesta creado = servicio.crear(solicitud);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PutMapping("/{id}")
    public ProveedorRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody ProveedorSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    public ProveedorRespuesta cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoSolicitud estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }
}
