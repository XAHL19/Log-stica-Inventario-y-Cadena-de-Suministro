package co.edu.unipacifico.logistica.catalogo.web;

import co.edu.unipacifico.logistica.catalogo.servicio.CategoriaService;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.CategoriaSolicitud;
import co.edu.unipacifico.logistica.catalogo.web.dto.EstadoSolicitud;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * API de categorías.
 *
 *   GET    /api/categorias?filtro=&soloActivos=&ids=1,2   listar (cualquier rol de trabajo)
 *   GET    /api/categorias/{id}                           consultar una
 *   POST   /api/categorias                                crear (ADMIN, COORDINADOR)  -> 201 + Location
 *   PUT    /api/categorias/{id}                           editar
 *   PATCH  /api/categorias/{id}/estado                    activar / desactivar
 *   DELETE /api/categorias/{id}                           eliminar (solo si no tiene productos) -> 204
 */
@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final CategoriaService servicio;

    public CategoriaController(CategoriaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<CategoriaRespuesta> listar(@RequestParam(required = false) String filtro,
                                           @RequestParam(defaultValue = "false") boolean soloActivos,
                                           @RequestParam(required = false) List<Long> ids) {
        return servicio.listar(filtro, soloActivos, ids);
    }

    @GetMapping("/{id}")
    public CategoriaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<CategoriaRespuesta> crear(@Valid @RequestBody CategoriaSolicitud solicitud) {
        CategoriaRespuesta creada = servicio.crear(solicitud);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PutMapping("/{id}")
    public CategoriaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody CategoriaSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    public CategoriaRespuesta cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoSolicitud estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
