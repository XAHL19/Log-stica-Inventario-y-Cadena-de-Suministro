package co.edu.unipacifico.logistica.despachos.web;

import co.edu.unipacifico.logistica.despachos.servicio.Acceso;
import co.edu.unipacifico.logistica.despachos.servicio.DespachoService;
import co.edu.unipacifico.logistica.despachos.web.dto.AsignacionSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoRespuesta;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoResumen;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.NotaSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.ResumenDespachos;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * API de despachos. Cada cambio de estado es una orden (POST) sobre el despacho; el estado actual se lee con GET.
 *
 *   GET   /api/despachos[?estado=EN_RUTA]   últimos despachos (sin líneas). Un transportador solo recibe los suyos.
 *   GET   /api/despachos/resumen            cuántos hay en cada estado
 *   GET   /api/despachos/{id}               un despacho con sus líneas y su seguimiento
 *   POST  /api/despachos                    crear -> 201 + Location. El número lo asigna el servidor.
 *   POST  /api/despachos/{id}/asignacion    cambiar transportador y vehículo (ADMIN, COORDINADOR)
 *   POST  /api/despachos/{id}/salida        la mercancía sale de la bodega -> EN_RUTA (ADMIN, COORDINADOR, AUXILIAR_BODEGA)
 *   POST  /api/despachos/{id}/entrega       entregado al cliente {nota?} (ADMIN, COORDINADOR, TRANSPORTADOR propio)
 *   POST  /api/despachos/{id}/devolucion    no se entregó: vuelve a la bodega {nota = motivo} (ídem)
 *   POST  /api/despachos/{id}/cancelacion   cancelar antes de salir {nota?} (ADMIN, COORDINADOR)
 *
 * Todas las órdenes son idempotentes: repetir una que ya se cumplió devuelve el estado actual sin duplicar nada.
 * El usuario que queda en el seguimiento es el del token (Authentication.getName()), no uno que mande el cliente.
 *
 * Errores propios de este servicio:
 *   422  la orden no es válida en el estado actual (p. ej. cancelar uno que ya salió) o no hay existencias
 *   409  otra persona cambió el mismo despacho al mismo tiempo; no se hizo nada
 *   503  inventario, catálogo o usuarios no respondieron (ver DespachoService para saber qué queda anotado)
 */
@RestController
@RequestMapping("/api/despachos")
public class DespachoController {

    private final DespachoService servicio;

    public DespachoController(DespachoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<DespachoResumen> listar(@RequestParam(required = false) String estado, Authentication autenticacion) {
        return servicio.listar(estado, acceso(autenticacion));
    }

    @GetMapping("/resumen")
    public ResumenDespachos resumen(Authentication autenticacion) {
        return servicio.resumen(acceso(autenticacion));
    }

    @GetMapping("/{id}")
    public DespachoRespuesta obtener(@PathVariable Long id, Authentication autenticacion) {
        return servicio.obtener(id, acceso(autenticacion));
    }

    @PostMapping
    public ResponseEntity<DespachoRespuesta> crear(@Valid @RequestBody DespachoSolicitud solicitud,
                                                   Authentication autenticacion) {
        DespachoRespuesta creado = servicio.crear(solicitud, autenticacion.getName());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PostMapping("/{id}/asignacion")
    public DespachoRespuesta asignar(@PathVariable Long id, @Valid @RequestBody AsignacionSolicitud solicitud,
                                     Authentication autenticacion) {
        return servicio.asignar(id, solicitud, autenticacion.getName());
    }

    @PostMapping("/{id}/salida")
    public DespachoRespuesta despachar(@PathVariable Long id, Authentication autenticacion) {
        return servicio.despachar(id, autenticacion.getName());
    }

    @PostMapping("/{id}/entrega")
    public DespachoRespuesta entregar(@PathVariable Long id, @Valid @RequestBody(required = false) NotaSolicitud cuerpo,
                                      Authentication autenticacion) {
        return servicio.entregar(id, nota(cuerpo), acceso(autenticacion));
    }

    @PostMapping("/{id}/devolucion")
    public DespachoRespuesta devolver(@PathVariable Long id, @Valid @RequestBody(required = false) NotaSolicitud cuerpo,
                                      Authentication autenticacion) {
        return servicio.devolver(id, nota(cuerpo), acceso(autenticacion));
    }

    @PostMapping("/{id}/cancelacion")
    public DespachoRespuesta cancelar(@PathVariable Long id, @Valid @RequestBody(required = false) NotaSolicitud cuerpo,
                                      Authentication autenticacion) {
        return servicio.cancelar(id, nota(cuerpo), autenticacion.getName());
    }

    /** Quién llama y con qué roles (del token): de eso depende qué despachos puede ver y tocar. */
    private static Acceso acceso(Authentication autenticacion) {
        List<String> roles = autenticacion.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        return Acceso.de(autenticacion.getName(), roles);
    }

    private static String nota(NotaSolicitud cuerpo) {
        return cuerpo == null ? null : cuerpo.nota();
    }
}
