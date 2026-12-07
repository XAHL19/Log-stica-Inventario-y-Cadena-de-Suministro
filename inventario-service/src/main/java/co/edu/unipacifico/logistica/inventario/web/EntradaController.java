package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.EntradaService;
import co.edu.unipacifico.logistica.inventario.web.dto.EntradaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.EntradaSolicitud;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * API de entradas (mercancía que llega de un proveedor). Una entrada registrada no se edita ni se borra:
 * si hubo un error se ANULA, y la anulación deja su propio rastro en el kardex.
 *
 *   GET   /api/entradas                  últimas entradas (sin líneas)
 *   GET   /api/entradas/{id}             una entrada con sus líneas
 *   POST  /api/entradas                  registrar -> 201 + Location. El número lo asigna el servidor.
 *   POST  /api/entradas/{id}/anulacion   anular (ADMIN, COORDINADOR)
 *
 * El usuario que queda en el documento es el del token (Authentication.getName()), no uno que mande el cliente.
 */
@RestController
@RequestMapping("/api/entradas")
public class EntradaController {

    private final EntradaService servicio;

    public EntradaController(EntradaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<EntradaRespuesta> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public EntradaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<EntradaRespuesta> registrar(@Valid @RequestBody EntradaSolicitud solicitud,
                                                      Authentication autenticacion) {
        EntradaRespuesta creada = servicio.registrar(solicitud, autenticacion.getName());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PostMapping("/{id}/anulacion")
    public EntradaRespuesta anular(@PathVariable Long id, Authentication autenticacion) {
        return servicio.anular(id, autenticacion.getName());
    }
}
