package co.edu.unipacifico.logistica.catalogo.web;

import co.edu.unipacifico.logistica.catalogo.servicio.ProductoService;
import co.edu.unipacifico.logistica.catalogo.web.dto.EstadoSolicitud;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProductoSolicitud;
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
 * API de productos. Los productos no se eliminan: se desactivan (otros servicios guardan su id).
 *
 *   GET    /api/productos?filtro=&categoriaId=&soloActivos=&ids=1,2,3   listar (cualquier rol de trabajo)
 *   GET    /api/productos/{id}                                          consultar uno
 *   POST   /api/productos                                               crear (ADMIN, COORDINADOR) -> 201 + Location
 *   PUT    /api/productos/{id}                                          editar
 *   PATCH  /api/productos/{id}/estado                                   activar / desactivar
 *
 * El parámetro ids permite a inventario y despachos traer varios productos en una sola llamada.
 */
@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService servicio;

    public ProductoController(ProductoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ProductoRespuesta> listar(@RequestParam(required = false) String filtro,
                                          @RequestParam(required = false) Long categoriaId,
                                          @RequestParam(defaultValue = "false") boolean soloActivos,
                                          @RequestParam(required = false) List<Long> ids) {
        return servicio.listar(filtro, categoriaId, soloActivos, ids);
    }

    @GetMapping("/{id}")
    public ProductoRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<ProductoRespuesta> crear(@Valid @RequestBody ProductoSolicitud solicitud) {
        ProductoRespuesta creado = servicio.crear(solicitud);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PutMapping("/{id}")
    public ProductoRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody ProductoSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    public ProductoRespuesta cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoSolicitud estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }
}
