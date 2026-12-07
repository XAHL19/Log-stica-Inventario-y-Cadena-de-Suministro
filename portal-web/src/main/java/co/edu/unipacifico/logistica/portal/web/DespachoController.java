package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.DespachoDto;
import co.edu.unipacifico.logistica.portal.formulario.DespachoForm;
import co.edu.unipacifico.logistica.portal.seguridad.Permisos;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pantallas de despachos: llevar mercancía de una bodega a un cliente con un transportador.
 *
 *   GET  /despachos/                   lista (con filtro por estado). Un transportador solo ve los suyos.
 *   GET  /despachos/crear              formulario                      POST /despachos/crear
 *   GET  /despachos/{id}               detalle: pasos, productos e historial, con los botones que correspondan
 *   POST /despachos/{id}/asignar       cambiar transportador o vehículo (antes de que salga)
 *   POST /despachos/{id}/despachar     la mercancía sale de la bodega: el inventario baja y el despacho queda "En ruta"
 *   POST /despachos/{id}/entregar      el cliente recibió la mercancía
 *   POST /despachos/{id}/devolver      el cliente no la recibió: vuelve a la bodega y el inventario sube
 *   POST /despachos/{id}/cancelar      cancelar un despacho que todavía no salió
 *
 * Quién puede hacer cada cosa está en SeguridadPortalConfig (el portal) y en despachos-service (la API, que vuelve a
 * comprobarlo con el token del usuario). Los botones que se muestran salen de Permisos y de DespachoDto.
 *
 * QUÉ PASA CUANDO ALGO FALLA a mitad de una orden: este controlador no decide nada por su cuenta, solo se lo cuenta
 * al usuario. Despachos-service es quien garantiza que el inventario se mueva UNA sola vez (ver DespachoService):
 *   - Si inventario dijo "no pude" (sin existencias, apagado...), no se movió nada y el mensaje del servicio se muestra.
 *   - Si no se sabe si lo hizo, el despacho queda marcado "por confirmar" y se completa repitiendo la misma acción.
 *   - Si ni siquiera llegó la respuesta de despachos al portal, se pide revisar el estado antes de repetir.
 * Repetir una orden es siempre seguro: el servicio nunca duplica el movimiento de mercancía.
 */
@Controller
@RequestMapping("/despachos")
public class DespachoController {

    /** IVA que muestra la vista previa de totales. El valor real lo calcula despachos-service. */
    private static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    /** Estados por los que se puede filtrar la lista, con el nombre que ve el usuario. El orden es el del selector. */
    private static final Map<String, String> ESTADOS = new LinkedHashMap<>();

    static {
        ESTADOS.put("PENDIENTE", "Pendiente");
        ESTADOS.put("EN_RUTA", "En ruta");
        ESTADOS.put("ENTREGADO", "Entregado");
        ESTADOS.put("DEVUELTO", "Devuelto");
        ESTADOS.put("CANCELADO", "Cancelado");
    }

    private final DespachosCliente despachos;
    private final CatalogoCliente catalogo;
    private final InventarioCliente inventario;
    private final UsuariosCliente usuarios;

    public DespachoController(DespachosCliente despachos, CatalogoCliente catalogo, InventarioCliente inventario,
                              UsuariosCliente usuarios) {
        this.despachos = despachos;
        this.catalogo = catalogo;
        this.inventario = inventario;
        this.usuarios = usuarios;
    }

    // ------------------------------------------------------------------ lista

    @GetMapping({"", "/"})
    public String listar(@RequestParam(required = false) String estado, Model model) {
        // Un estado desconocido (alguien escribió la dirección a mano) se ignora: se muestra todo.
        String filtro = ESTADOS.containsKey(estado) ? estado : null;
        model.addAttribute("despachos", despachos.listar(filtro));
        model.addAttribute("estados", ESTADOS);
        model.addAttribute("estadoFiltro", filtro);
        try {
            model.addAttribute("resumen", despachos.resumen());
        }
        catch (ApiException | ServicioNoDisponibleException e) {
            // Las cifras de arriba son un adorno: si fallan, la lista funciona igual y la plantilla las omite.
        }
        return "despachos/index";
    }

    // ------------------------------------------------------------------ crear

    @GetMapping("/crear")
    public String nuevo(Model model) {
        model.addAttribute("despacho", new DespachoForm());
        return formulario(model);
    }

    @PostMapping("/crear")
    public String crear(@Valid @ModelAttribute("despacho") DespachoForm formulario, BindingResult resultado,
                        Model model, RedirectAttributes mensajes) {
        if (!resultado.hasErrors()) {
            try {
                DespachoDto creado = despachos.crear(formulario);
                mensajes.addFlashAttribute("mensaje", "Despacho " + creado.numero() + " creado para "
                        + creado.clienteNombre() + ". El inventario baja cuando la mercancía salga de la bodega.");
                return "redirect:/despachos/" + creado.id();
            }
            catch (ApiException e) {
                // Sin existencias suficientes, cliente o bodega desactivados, otro módulo sin respuesta (503)...
                ErroresFormulario.aplicar(resultado, e);
            }
            catch (ServicioNoDisponibleException e) {
                ErroresFormulario.aplicar(resultado, e, "despachos");
            }
        }
        return formulario(model);
    }

    // ------------------------------------------------------------------ detalle

    @GetMapping("/{id}")
    public String detalle(@PathVariable long id, Authentication autenticacion, Model model) {
        DespachoDto despacho = despachos.despacho(id);
        model.addAttribute("d", despacho);
        model.addAttribute("tasaIva", TASA_IVA);
        // La lista de transportadores solo hace falta para reasignar: antes de que salga y para quien gestiona despachos.
        if (despacho.puedeReasignar() && Permisos.de(autenticacion).isGestionDespachos()) {
            try {
                model.addAttribute("transportadores", usuarios.transportadores());
            }
            catch (ApiException | ServicioNoDisponibleException e) {
                model.addAttribute("transportadoresError",
                        "No pudimos cargar la lista de transportadores en este momento. Intente de nuevo en unos segundos.");
            }
        }
        return "despachos/detalle";
    }

    // ------------------------------------------------------------------ órdenes sobre un despacho

    @PostMapping("/{id}/asignar")
    public String asignar(@PathVariable long id, @RequestParam(required = false) Long transportadorId,
                          @RequestParam(required = false) String vehiculo, RedirectAttributes mensajes) {
        if (transportadorId == null) {
            mensajes.addFlashAttribute("error", "Seleccione el transportador.");
            return volver(id);
        }
        return ejecutar(id, mensajes, () -> {
            DespachoDto d = despachos.asignar(id, transportadorId, vehiculo);
            return "Despacho " + d.numero() + " asignado a " + d.transportadorNombre()
                    + (d.vehiculo() != null ? " (vehículo " + d.vehiculo() + ")" : "") + ".";
        });
    }

    @PostMapping("/{id}/despachar")
    public String despachar(@PathVariable long id, RedirectAttributes mensajes) {
        return ejecutar(id, mensajes, () -> {
            DespachoDto d = despachos.darSalida(id);
            return "Despacho " + d.numero() + " en ruta: la mercancía salió de " + d.bodegaNombre()
                    + " y el inventario ya se actualizó.";
        });
    }

    @PostMapping("/{id}/entregar")
    public String entregar(@PathVariable long id, @RequestParam(required = false) String nota, RedirectAttributes mensajes) {
        return ejecutar(id, mensajes, () -> {
            DespachoDto d = despachos.entregar(id, nota);
            return "Despacho " + d.numero() + " entregado a " + d.clienteNombre() + ".";
        });
    }

    @PostMapping("/{id}/devolver")
    public String devolver(@PathVariable long id, @RequestParam(required = false) String nota, RedirectAttributes mensajes) {
        return ejecutar(id, mensajes, () -> {
            DespachoDto d = despachos.devolver(id, nota);
            return "Despacho " + d.numero() + " devuelto: la mercancía regresó a " + d.bodegaNombre()
                    + " y el inventario ya se actualizó.";
        });
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable long id, @RequestParam(required = false) String nota, RedirectAttributes mensajes) {
        return ejecutar(id, mensajes, () -> {
            DespachoDto d = despachos.cancelar(id, nota);
            return "Despacho " + d.numero() + " cancelado. No se movió mercancía.";
        });
    }

    // ------------------------------------------------------------------ apoyo

    /**
     * Ejecuta una orden y vuelve al detalle con el resultado: un mensaje verde si salió bien o uno rojo con la
     * explicación del servicio. Lo que no se puede mostrar junto al despacho (no existe, sin permiso, módulo caído)
     * sube hasta ControladorGlobal, que muestra la página de error que corresponda.
     */
    private String ejecutar(long id, RedirectAttributes mensajes, Supplier<String> orden) {
        try {
            mensajes.addFlashAttribute("mensaje", orden.get());
        }
        catch (ApiException e) {
            if (e.esNoEncontrado() || e.esSinPermiso()) {
                throw e;
            }
            // Orden no válida en el estado actual, sin existencias, inventario sin respuesta (503)...: lo explica el servicio.
            mensajes.addFlashAttribute("error", e.getMessage());
        }
        catch (ServicioNoDisponibleException e) {
            if (!e.respuestaPerdida()) {
                throw e;   // nunca se llegó a enviar la orden: no se hizo nada y se muestra la página de "módulo no disponible"
            }
            mensajes.addFlashAttribute("error", "No recibimos la confirmación del módulo de despachos. Revise el estado "
                    + "del despacho en esta pantalla: si la acción no quedó registrada, repítala; no se duplicará nada.");
        }
        return volver(id);
    }

    private static String volver(long id) {
        return "redirect:/despachos/" + id;
    }

    /** Opciones del formulario: clientes, bodegas y productos activos, transportadores y el stock para avisar si no alcanza. */
    private String formulario(Model model) {
        model.addAttribute("clientes", catalogo.clientes(true));
        model.addAttribute("bodegas", inventario.bodegas(null, true));
        model.addAttribute("productos", catalogo.productos(null, null, true));
        model.addAttribute("transportadores", usuarios.transportadores());
        model.addAttribute("stockJson", StockJson.de(inventario.existencias(null, null)));
        model.addAttribute("tasaIva", TASA_IVA);
        model.addAttribute("hoy", LocalDate.now());
        return "despachos/formulario";
    }
}
