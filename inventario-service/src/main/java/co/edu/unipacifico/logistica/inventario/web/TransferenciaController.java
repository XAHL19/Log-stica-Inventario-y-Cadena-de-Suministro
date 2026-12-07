package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.TransferenciaService;
import co.edu.unipacifico.logistica.inventario.web.dto.TransferenciaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.TransferenciaSolicitud;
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
 * API de transferencias entre bodegas.
 *
 *   GET   /api/transferencias        últimas transferencias (sin líneas)
 *   GET   /api/transferencias/{id}   una transferencia con sus líneas
 *   POST  /api/transferencias        registrar -> 201 + Location. El número lo asigna el servidor.
 */
@RestController
@RequestMapping("/api/transferencias")
public class TransferenciaController {

    private final TransferenciaService servicio;

    public TransferenciaController(TransferenciaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<TransferenciaRespuesta> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public TransferenciaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<TransferenciaRespuesta> registrar(@Valid @RequestBody TransferenciaSolicitud solicitud,
                                                            Authentication autenticacion) {
        TransferenciaRespuesta creada = servicio.registrar(solicitud, autenticacion.getName());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }
}
