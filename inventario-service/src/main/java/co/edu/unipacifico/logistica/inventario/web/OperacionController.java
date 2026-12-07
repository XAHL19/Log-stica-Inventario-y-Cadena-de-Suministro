package co.edu.unipacifico.logistica.inventario.web;

import co.edu.unipacifico.logistica.inventario.servicio.OperacionService;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionSolicitud;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Punto de entrada para otros servicios (despachos-service):
 *
 *   POST /api/operaciones   { clave, concepto: DESPACHO | DEVOLUCION, bodegaId, referencia, lineas: [{productoId, cantidad}] }
 *
 * Respuestas:
 *   201  la operación se acaba de hacer
 *   200  la clave ya se había procesado: es el resultado de la primera vez ("repetida": true) y el stock NO se movió
 *   409  la clave ya se usó para una operación distinta
 *   422  no hay existencias suficientes (u otra regla de negocio); no se movió nada
 *   503  el catálogo no responde; no se movió nada y se puede repetir la misma petición
 *
 * Como repetir con la misma clave es seguro, quien llama puede reintentar cuando no recibe respuesta.
 */
@RestController
@RequestMapping("/api/operaciones")
public class OperacionController {

    private final OperacionService servicio;

    public OperacionController(OperacionService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    public ResponseEntity<OperacionRespuesta> registrar(@Valid @RequestBody OperacionSolicitud solicitud,
                                                        Authentication autenticacion) {
        List<String> roles = autenticacion.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        OperacionRespuesta respuesta = servicio.registrar(solicitud, autenticacion.getName(), roles);
        return ResponseEntity.status(respuesta.repetida() ? HttpStatus.OK : HttpStatus.CREATED).body(respuesta);
    }
}
