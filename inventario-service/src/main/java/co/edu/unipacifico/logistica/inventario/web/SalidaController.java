package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.SalidaService;
import co.edu.unipacifico.logistica.inventario.web.dto.SalidaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.SalidaSolicitud;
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
 * API de salidas (venta, merma, ajuste o consumo interno). Igual que las entradas: no se editan, se anulan.
 *
 *   GET   /api/salidas                  últimas salidas (sin líneas)
 *   GET   /api/salidas/{id}             una salida con sus líneas
 *   POST  /api/salidas                  registrar -> 201 + Location. El número lo asigna el servidor.
 *   POST  /api/salidas/{id}/anulacion   anular (ADMIN, COORDINADOR)
 */
@RestController
@RequestMapping("/api/salidas")
public class SalidaController {

    private final SalidaService servicio;

    public SalidaController(SalidaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<SalidaRespuesta> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public SalidaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public ResponseEntity<SalidaRespuesta> registrar(@Valid @RequestBody SalidaSolicitud solicitud,
                                                     Authentication autenticacion) {
        SalidaRespuesta creada = servicio.registrar(solicitud, autenticacion.getName());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PostMapping("/{id}/anulacion")
    public SalidaRespuesta anular(@PathVariable Long id, Authentication autenticacion) {
        return servicio.anular(id, autenticacion.getName());
    }
}
