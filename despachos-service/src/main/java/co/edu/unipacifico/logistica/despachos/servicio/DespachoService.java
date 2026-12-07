package co.edu.unipacifico.logistica.despachos.servicio;

import co.edu.unipacifico.logistica.despachos.cliente.BodegaInventario;
import co.edu.unipacifico.logistica.despachos.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.despachos.cliente.ClienteCatalogo;
import co.edu.unipacifico.logistica.despachos.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.despachos.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.despachos.cliente.SolicitudOperacion;
import co.edu.unipacifico.logistica.despachos.cliente.UsuarioTransportador;
import co.edu.unipacifico.logistica.despachos.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.despachos.dominio.Despacho;
import co.edu.unipacifico.logistica.despachos.dominio.DetalleDespacho;
import co.edu.unipacifico.logistica.despachos.dominio.EstadoDespacho;
import co.edu.unipacifico.logistica.despachos.dominio.OperacionPendiente;
import co.edu.unipacifico.logistica.despachos.excepcion.ConflictoException;
import co.edu.unipacifico.logistica.despachos.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.despachos.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.despachos.excepcion.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.despachos.repositorio.DespachoRepository;
import co.edu.unipacifico.logistica.despachos.web.dto.AsignacionSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoRespuesta;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoResumen;
import co.edu.unipacifico.logistica.despachos.web.dto.DespachoSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.LineaDespachoSolicitud;
import co.edu.unipacifico.logistica.despachos.web.dto.ResumenDespachos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reglas del despacho: crearlo, asignarle transportador, darle salida, entregarlo, devolverlo o cancelarlo.
 *
 * ======================================================================================================
 *  EL PROBLEMA CENTRAL: dos servicios, dos bases de datos, ninguna transacción que las cubra a las dos
 * ======================================================================================================
 * Dar salida a un despacho significa dos cosas en dos lugares distintos:
 *     (a) inventario-service saca la mercancía de la bodega        (su base de datos)
 *     (b) este servicio pasa el despacho de PENDIENTE a EN_RUTA     (esta base de datos)
 * Si (a) funciona y (b) falla (o la respuesta de (a) se pierde por la red), el stock y el despacho quedarían
 * contradiciéndose. Para evitarlo cada orden que mueve stock se hace en TRES FASES:
 *
 *   FASE 1  (transacción corta) Se bloquea el despacho, se comprueba que la orden es válida en su estado actual
 *           y se ANOTA la intención: operacionPendiente = SALIDA (o DEVOLUCION). Queda guardado.
 *   FASE 2  (sin transacción)   Se llama a inventario con una CLAVE de idempotencia fija para ese despacho y esa
 *           operación (por ejemplo "DSP-00012-SALIDA"). No hay reintentos automáticos.
 *   FASE 3  (transacción corta) Si inventario confirmó, se cambia el estado, se borra la anotación y se registra
 *           el seguimiento.
 *
 * Qué pasa si algo falla:
 *   - Inventario contesta que NO pudo (sin existencias, bodega inactiva, está ocupado, apagado...): no se movió
 *     nada. La anotación se borra y el despacho queda como estaba. El usuario ve el motivo.
 *   - No hay respuesta y NO se sabe si inventario lo hizo (tiempo agotado, conexión cortada): la anotación se queda.
 *     El despacho aparece como "pendiente de confirmar" y solo admite repetir la MISMA orden. Al repetirla,
 *     inventario reconoce la clave: si ya había movido el stock responde "repetida" sin moverlo otra vez, y si no, lo
 *     mueve ahora. En los dos casos el resultado final es correcto y el stock se movió UNA sola vez.
 *   - Este servicio se cae entre la fase 2 y la 3: pasa lo mismo que en el caso anterior; la anotación del paso 1 se
 *     conserva en la base de datos y el despacho se completa al repetir la orden.
 *
 * Los demás datos (cliente, bodega, transportador, productos) se consultan ANTES de abrir cualquier transacción: no
 * tiene sentido tener bloqueada una conexión de la base de datos mientras se espera la respuesta de otro servicio.
 *
 * Todas las órdenes son IDEMPOTENTES: repetir una orden que ya se cumplió (por ejemplo, dar salida a un despacho que
 * ya está en ruta) devuelve el estado actual sin duplicar nada.
 */
@Service
public class DespachoService {

    private static final Logger log = LoggerFactory.getLogger(DespachoService.class);

    /** IVA del 19 % que se suma al subtotal. Para cambiarlo basta con modificar esta constante. */
    public static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    private static final String PREFIJO = "DSP";

    /** El listado muestra como máximo los últimos despachos (no hay paginación: ver README). */
    private static final int MAXIMO_LISTADO = 300;

    private final DespachoRepository despachos;
    private final Consecutivos consecutivos;
    private final CatalogoCliente catalogo;
    private final UsuariosCliente usuarios;
    private final InventarioCliente inventario;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public DespachoService(DespachoRepository despachos, Consecutivos consecutivos, CatalogoCliente catalogo,
                           UsuariosCliente usuarios, InventarioCliente inventario, TransactionTemplate transaccion,
                           Clock reloj) {
        this.despachos = despachos;
        this.consecutivos = consecutivos;
        this.catalogo = catalogo;
        this.usuarios = usuarios;
        this.inventario = inventario;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------ consultas

    /** Los últimos despachos, del más reciente al más antiguo. Un transportador solo recibe los suyos. */
    @Transactional(readOnly = true)
    public List<DespachoResumen> listar(String estado, Acceso acceso) {
        EstadoDespacho filtro = estadoDe(estado);
        return despachos.buscar(filtro, loginFiltrado(acceso), PageRequest.of(0, MAXIMO_LISTADO)).stream()
                .map(DespachoResumen::de).toList();
    }

    @Transactional(readOnly = true)
    public DespachoRespuesta obtener(Long id, Acceso acceso) {
        return DespachoRespuesta.completa(visible(id, acceso));
    }

    /** Cuántos despachos hay en cada estado. */
    @Transactional(readOnly = true)
    public ResumenDespachos resumen(Acceso acceso) {
        String login = loginFiltrado(acceso);
        Map<EstadoDespacho, Long> porEstado = new EnumMap<>(EstadoDespacho.class);
        for (Object[] fila : despachos.contarPorEstado(login)) {
            porEstado.put((EstadoDespacho) fila[0], (Long) fila[1]);
        }
        long total = porEstado.values().stream().mapToLong(Long::longValue).sum();
        return new ResumenDespachos(total,
                porEstado.getOrDefault(EstadoDespacho.PENDIENTE, 0L),
                porEstado.getOrDefault(EstadoDespacho.EN_RUTA, 0L),
                porEstado.getOrDefault(EstadoDespacho.ENTREGADO, 0L),
                porEstado.getOrDefault(EstadoDespacho.DEVUELTO, 0L),
                porEstado.getOrDefault(EstadoDespacho.CANCELADO, 0L),
                despachos.contarPendientesDeConfirmar(login));
    }

    // ------------------------------------------------------------------ crear y reasignar

    /**
     * Crea un despacho PENDIENTE. No mueve stock: solo comprueba que HOY hay existencias para todo el pedido (la
     * comprobación definitiva ocurre al dar salida, porque entre tanto el stock puede cambiar).
     *
     * @param usuario login de quien lo crea (viene del token, nunca del cuerpo de la petición)
     */
    public DespachoRespuesta crear(DespachoSolicitud solicitud, String usuario) {
        // 1) Todo lo que depende de otros servicios, SIN transacción abierta.
        ClienteCatalogo cliente = catalogo.cliente(solicitud.clienteId()).filter(ClienteCatalogo::activo)
                .orElseThrow(() -> new ReglaNegocioException("clienteId", "El cliente no existe o está inactivo"));
        BodegaInventario bodega = inventario.bodega(solicitud.bodegaId()).filter(BodegaInventario::activo)
                .orElseThrow(() -> new ReglaNegocioException("bodegaId", "La bodega no existe o está inactiva"));
        UsuarioTransportador transportador = transportadorActivo(solicitud.transportadorId());
        Map<Long, ProductoCatalogo> productos = productosActivos(solicitud.lineas());
        verificarExistencias(bodega, solicitud.lineas(), productos);

        // 2) Todo lo que toca la base de datos de despachos, de forma atómica.
        return transaccion.execute(estado -> guardar(solicitud, usuario, cliente, bodega, transportador, productos));
    }

    /** Cambia el transportador y el vehículo. Solo mientras el despacho no haya salido de la bodega. */
    public DespachoRespuesta asignar(Long id, AsignacionSolicitud solicitud, String usuario) {
        UsuarioTransportador transportador = transportadorActivo(solicitud.transportadorId());
        String vehiculo = Normalizacion.limpiar(solicitud.vehiculo());
        return transaccion.execute(estado -> {
            Despacho despacho = bloquear(id);
            exigirEstado(despacho, EstadoDespacho.PENDIENTE, "reasignar el transportador");
            exigirSinOperacionPendiente(despacho);
            despacho.asignarTransportador(transportador.id(), transportador.login(), transportador.nombreCompleto(),
                    vehiculo);
            despacho.anotar(usuario, "Asignado a " + transportador.nombreCompleto()
                    + (vehiculo != null ? " — vehículo " + vehiculo : ""), ahora());
            return DespachoRespuesta.completa(despacho);
        });
    }

    // ------------------------------------------------------------------ dar salida (mueve stock)

    /** La mercancía sale de la bodega y el despacho pasa a EN_RUTA. Ver las tres fases en la descripción de la clase. */
    public DespachoRespuesta despachar(Long id, String usuario) {
        Plan plan = transaccion.execute(estado -> prepararSalida(id));
        if (plan.yaResuelto() != null) {
            return plan.yaResuelto();
        }
        pedirAInventario(id, OperacionPendiente.SALIDA, plan.solicitud());
        return transaccion.execute(estado -> confirmarSalida(id, usuario));
    }

    private Plan prepararSalida(Long id) {
        Despacho despacho = bloquear(id);
        if (despacho.getEstado() == EstadoDespacho.EN_RUTA) {
            return Plan.yaHecho(DespachoRespuesta.completa(despacho));   // orden repetida: ya estaba cumplida
        }
        exigirEstado(despacho, EstadoDespacho.PENDIENTE, "dar salida");
        exigirCompatible(despacho, OperacionPendiente.SALIDA);
        despacho.anotarOperacionPendiente(OperacionPendiente.SALIDA);
        return Plan.hacer(solicitudDe(despacho, OperacionPendiente.SALIDA, "Despacho " + despacho.getNumero()));
    }

    private DespachoRespuesta confirmarSalida(Long id, String usuario) {
        Despacho despacho = bloquear(id);
        if (despacho.getEstado() == EstadoDespacho.EN_RUTA) {
            return DespachoRespuesta.completa(despacho);   // otra petición ya lo confirmó
        }
        exigirSigueEn(despacho, EstadoDespacho.PENDIENTE);
        LocalDateTime ahora = ahora();
        despacho.limpiarOperacionPendiente();
        despacho.registrarSalida(ahora);
        despacho.cambiarEstado(EstadoDespacho.EN_RUTA, usuario, "Salió de " + despacho.getBodegaNombre(), ahora);
        return DespachoRespuesta.completa(despacho);
    }

    // ------------------------------------------------------------------ entregar

    /** El transportador (o la oficina) confirma que el cliente recibió la mercancía. No mueve stock. */
    public DespachoRespuesta entregar(Long id, String observacion, Acceso acceso) {
        String nota = Normalizacion.limpiar(observacion);
        return transaccion.execute(estado -> {
            Despacho despacho = bloquearVisible(id, acceso);
            if (despacho.getEstado() == EstadoDespacho.ENTREGADO) {
                return DespachoRespuesta.completa(despacho);
            }
            exigirEstado(despacho, EstadoDespacho.EN_RUTA, "marcar como entregado");
            exigirSinOperacionPendiente(despacho);
            LocalDateTime ahora = ahora();
            despacho.registrarEntrega(ahora);
            despacho.cambiarEstado(EstadoDespacho.ENTREGADO, acceso.usuario(),
                    nota != null ? nota : "Entregado al cliente", ahora);
            return DespachoRespuesta.completa(despacho);
        });
    }

    // ------------------------------------------------------------------ devolver (mueve stock)

    /**
     * El cliente no recibió la mercancía: vuelve a la bodega y el despacho queda DEVUELTO. Mismas tres fases que
     * dar salida, con la clave "DSP-xxxxx-DEVOLUCION".
     */
    public DespachoRespuesta devolver(Long id, String motivo, Acceso acceso) {
        String razon = Normalizacion.limpiar(motivo);
        if (razon == null) {
            throw new ReglaNegocioException("nota", "Indique el motivo de la devolución");
        }
        Plan plan = transaccion.execute(estado -> prepararDevolucion(id, acceso));
        if (plan.yaResuelto() != null) {
            return plan.yaResuelto();
        }
        pedirAInventario(id, OperacionPendiente.DEVOLUCION, plan.solicitud());
        return transaccion.execute(estado -> confirmarDevolucion(id, razon, acceso));
    }

    private Plan prepararDevolucion(Long id, Acceso acceso) {
        Despacho despacho = bloquearVisible(id, acceso);
        if (despacho.getEstado() == EstadoDespacho.DEVUELTO) {
            return Plan.yaHecho(DespachoRespuesta.completa(despacho));
        }
        exigirEstado(despacho, EstadoDespacho.EN_RUTA, "registrar la devolución");
        exigirCompatible(despacho, OperacionPendiente.DEVOLUCION);
        despacho.anotarOperacionPendiente(OperacionPendiente.DEVOLUCION);
        return Plan.hacer(solicitudDe(despacho, OperacionPendiente.DEVOLUCION,
                "Devolución despacho " + despacho.getNumero()));
    }

    private DespachoRespuesta confirmarDevolucion(Long id, String motivo, Acceso acceso) {
        Despacho despacho = bloquearVisible(id, acceso);
        if (despacho.getEstado() == EstadoDespacho.DEVUELTO) {
            return DespachoRespuesta.completa(despacho);
        }
        exigirSigueEn(despacho, EstadoDespacho.EN_RUTA);
        despacho.limpiarOperacionPendiente();
        despacho.registrarMotivoDevolucion(motivo);
        despacho.cambiarEstado(EstadoDespacho.DEVUELTO, acceso.usuario(),
                "Devuelto: " + motivo + ". La mercancía regresó a " + despacho.getBodegaNombre(), ahora());
        return DespachoRespuesta.completa(despacho);
    }

    // ------------------------------------------------------------------ cancelar

    /** Cancela un despacho que todavía no salió de la bodega. No hay stock que devolver porque nunca salió. */
    public DespachoRespuesta cancelar(Long id, String motivo, String usuario) {
        String razon = Normalizacion.limpiar(motivo);
        return transaccion.execute(estado -> {
            Despacho despacho = bloquear(id);
            if (despacho.getEstado() == EstadoDespacho.CANCELADO) {
                return DespachoRespuesta.completa(despacho);
            }
            exigirEstado(despacho, EstadoDespacho.PENDIENTE, "cancelar");
            exigirSinOperacionPendiente(despacho);
            despacho.cambiarEstado(EstadoDespacho.CANCELADO, usuario,
                    razon != null ? razon : "Cancelado antes de salir de bodega", ahora());
            return DespachoRespuesta.completa(despacho);
        });
    }

    // ------------------------------------------------------------------ la llamada a inventario (fase 2)

    /**
     * Pide la operación a inventario y decide qué hacer con la anotación de la fase 1 según cómo termine:
     * si inventario confirma, la deja para que la fase 3 la borre junto con el cambio de estado; si asegura que no hizo
     * nada, la borra; si no se sabe, la CONSERVA y avisa de que el despacho quedó "pendiente de confirmar".
     */
    private void pedirAInventario(Long id, OperacionPendiente tipo, SolicitudOperacion solicitud) {
        try {
            inventario.registrarOperacion(solicitud);
        }
        catch (ServicioNoDisponibleException e) {
            if (!e.respuestaPerdida()) {
                liberarOperacionPendiente(id);   // la orden no llegó o inventario aseguró que no hizo nada
                throw e;
            }
            log.warn("Operación {} del despacho {} sin confirmar: {}", solicitud.clave(), id,
                    e.getCause() == null ? e.getMessage() : e.getCause().toString());
            throw new ServicioNoDisponibleException(e.getServicio(),
                    "No se pudo confirmar " + tipo.descripcion().toLowerCase(Locale.ROOT)
                            + ": el módulo de inventario no respondió. El despacho quedó «pendiente de confirmar». "
                            + "Repita la misma acción y se completará sin duplicar ningún movimiento de stock.",
                    e, true);
        }
        catch (RuntimeException e) {
            // Inventario respondió que NO hizo nada (sin existencias, sin permiso, conflicto): el despacho sigue igual.
            liberarOperacionPendiente(id);
            throw e;
        }
    }

    /** Borra la anotación de la fase 1 cuando se sabe con certeza que inventario no movió nada. */
    private void liberarOperacionPendiente(Long id) {
        try {
            transaccion.executeWithoutResult(estado -> despachos.bloquear(id).ifPresent(Despacho::limpiarOperacionPendiente));
        }
        catch (RuntimeException e) {
            // Si no se pudo borrar, el despacho queda "pendiente de confirmar": es conservador y se resuelve repitiendo la orden.
            log.warn("No se pudo borrar la operación pendiente del despacho {}: {}", id, e.toString());
        }
    }

    private static SolicitudOperacion solicitudDe(Despacho despacho, OperacionPendiente tipo, String referencia) {
        List<SolicitudOperacion.Linea> lineas = despacho.getDetalles().stream()
                .map(d -> new SolicitudOperacion.Linea(d.getProductoId(), d.getCantidad()))
                .toList();
        return new SolicitudOperacion(tipo.clave(despacho.getNumero()), tipo.concepto(), despacho.getBodegaId(),
                referencia, lineas);
    }

    /** Lo que la fase 1 le entrega al resto de la orden: la petición a inventario, o el resultado si ya estaba hecha. */
    private record Plan(SolicitudOperacion solicitud, DespachoRespuesta yaResuelto) {

        static Plan hacer(SolicitudOperacion solicitud) {
            return new Plan(solicitud, null);
        }

        static Plan yaHecho(DespachoRespuesta respuesta) {
            return new Plan(null, respuesta);
        }
    }

    // ------------------------------------------------------------------ crear: comprobaciones y guardado

    private DespachoRespuesta guardar(DespachoSolicitud s, String usuario, ClienteCatalogo cliente,
                                      BodegaInventario bodega, UsuarioTransportador transportador,
                                      Map<Long, ProductoCatalogo> productos) {
        LocalDateTime ahora = ahora();
        String numero = consecutivos.siguiente(PREFIJO);
        LocalDate fecha = s.fecha() != null ? s.fecha() : LocalDate.now(reloj);
        String vehiculo = Normalizacion.limpiar(s.vehiculo());

        Despacho despacho = new Despacho(numero, fecha, cliente.id(), cliente.nombres(), bodega.id(), bodega.nombre(),
                s.direccionEntrega().trim(), transportador.id(), transportador.login(),
                transportador.nombreCompleto(), vehiculo, Normalizacion.limpiar(s.numeroGuia()),
                Normalizacion.limpiar(s.observacion()), usuario, ahora);

        // Las líneas se guardan en el orden en que el usuario las escribió.
        BigDecimal subtotal = BigDecimal.ZERO;
        for (LineaDespachoSolicitud linea : s.lineas()) {
            ProductoCatalogo producto = productos.get(linea.productoId());
            BigDecimal precio = linea.precioUnitario() != null ? linea.precioUnitario() : producto.precioVenta();
            if (precio == null) {
                throw new ReglaNegocioException("El producto " + producto.codigo()
                        + " no tiene precio de venta en el catálogo: indique el precio unitario.");
            }
            DetalleDespacho detalle = new DetalleDespacho(producto, linea.cantidad(),
                    precio.setScale(2, RoundingMode.HALF_UP));
            despacho.agregarDetalle(detalle);
            subtotal = subtotal.add(detalle.getSubtotal());
        }
        BigDecimal iva = subtotal.multiply(TASA_IVA).setScale(2, RoundingMode.HALF_UP);
        despacho.asignarTotales(subtotal, iva);
        despacho.anotar(usuario, "Orden creada. Transportador: " + transportador.nombreCompleto(), ahora);
        return DespachoRespuesta.completa(despachos.saveAndFlush(despacho));
    }

    /** El transportador debe existir, estar habilitado y tener ese rol (lo decide usuarios-service con un 404). */
    private UsuarioTransportador transportadorActivo(Long id) {
        return usuarios.transportador(id).orElseThrow(() -> new ReglaNegocioException("transportadorId",
                "El usuario elegido no es un transportador activo"));
    }

    /**
     * Consulta el catálogo UNA vez por todos los productos y exige que cada uno exista y esté activo.
     * El error dice el número de la fila (1, 2, 3...) para que el usuario sepa cuál corregir.
     */
    private Map<Long, ProductoCatalogo> productosActivos(List<LineaDespachoSolicitud> lineas) {
        Set<Long> ids = lineas.stream().map(LineaDespachoSolicitud::productoId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, ProductoCatalogo> encontrados = catalogo.productos(ids);
        for (int i = 0; i < lineas.size(); i++) {
            ProductoCatalogo producto = encontrados.get(lineas.get(i).productoId());
            if (producto == null || !producto.activo()) {
                throw new ReglaNegocioException("lineas[" + i + "].productoId",
                        "El producto de la fila " + (i + 1) + " no existe o está inactivo");
            }
        }
        return encontrados;
    }

    /**
     * Comprueba que la bodega tiene hoy unidades suficientes de cada producto. Si el mismo producto aparece en varias
     * filas, se suman. El error cae sobre la fila en la que se pasa del stock disponible.
     */
    private void verificarExistencias(BodegaInventario bodega, List<LineaDespachoSolicitud> lineas,
                                      Map<Long, ProductoCatalogo> productos) {
        Map<Long, Integer> disponible = inventario.existenciasDeBodega(bodega.id());
        Map<Long, Integer> pedido = new HashMap<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaDespachoSolicitud linea = lineas.get(i);
            int total = pedido.merge(linea.productoId(), linea.cantidad(), Integer::sum);
            int hay = disponible.getOrDefault(linea.productoId(), 0);
            if (total > hay) {
                throw new ReglaNegocioException("lineas[" + i + "].cantidad", String.format(
                        "Existencias insuficientes de %s en %s: disponible %d, solicitado %d.",
                        productos.get(linea.productoId()).nombre(), bodega.nombre(), hay, total));
            }
        }
    }

    // ------------------------------------------------------------------ reglas comunes

    /** El despacho BLOQUEADO para cambiarlo (ver DespachoRepository.bloquear). */
    private Despacho bloquear(Long id) {
        return despachos.bloquear(id).orElseThrow(DespachoService::noExiste);
    }

    /** Lo mismo, pero un transportador solo puede tocar los suyos; los ajenos "no existen" para él. */
    private Despacho bloquearVisible(Long id, Acceso acceso) {
        Despacho despacho = bloquear(id);
        if (acceso.soloPropios() && !acceso.usuario().equals(despacho.getTransportadorLogin())) {
            throw noExiste();
        }
        return despacho;
    }

    /** Para consultar (sin bloqueo). */
    private Despacho visible(Long id, Acceso acceso) {
        Despacho despacho = despachos.findById(id).orElseThrow(DespachoService::noExiste);
        if (acceso.soloPropios() && !acceso.usuario().equals(despacho.getTransportadorLogin())) {
            throw noExiste();
        }
        return despacho;
    }

    private static RecursoNoEncontradoException noExiste() {
        return new RecursoNoEncontradoException("El despacho solicitado no existe");
    }

    private static void exigirEstado(Despacho despacho, EstadoDespacho esperado, String accion) {
        if (despacho.getEstado() != esperado) {
            throw new ReglaNegocioException(String.format("No se puede %s: el despacho %s está %s y debe estar %s.",
                    accion, despacho.getNumero(), minusculas(despacho.getEstado()), minusculas(esperado)));
        }
    }

    /** Entre la fase 1 y la 3 el despacho no debería haber cambiado; si cambió, otra persona actuó en medio. */
    private static void exigirSigueEn(Despacho despacho, EstadoDespacho esperado) {
        if (despacho.getEstado() != esperado) {
            throw new ConflictoException("El despacho " + despacho.getNumero() + " cambió mientras se procesaba: ahora está "
                    + minusculas(despacho.getEstado()) + ". Revise su estado antes de continuar.");
        }
    }

    /** Si hay una operación sin confirmar, lo único permitido es repetir ESA operación. */
    private static void exigirCompatible(Despacho despacho, OperacionPendiente deseada) {
        OperacionPendiente pendiente = despacho.getOperacionPendiente();
        if (pendiente != null && pendiente != deseada) {
            throw pendienteSinConfirmar(pendiente);
        }
    }

    private static void exigirSinOperacionPendiente(Despacho despacho) {
        if (despacho.getOperacionPendiente() != null) {
            throw pendienteSinConfirmar(despacho.getOperacionPendiente());
        }
    }

    private static ReglaNegocioException pendienteSinConfirmar(OperacionPendiente pendiente) {
        String accion = pendiente == OperacionPendiente.SALIDA ? "Dar salida" : "Registrar devolución";
        return new ReglaNegocioException(pendiente.descripcion() + " de este despacho quedó sin confirmar con "
                + "inventario. Primero complétela con «" + accion + "».");
    }

    private static String minusculas(EstadoDespacho estado) {
        return estado.etiqueta().toLowerCase(Locale.ROOT);
    }

    /** El filtro "estado" del listado: vacío = todos; un valor desconocido es un error del que llama. */
    private static EstadoDespacho estadoDe(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return EstadoDespacho.valueOf(texto.trim().toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("estado", "Estado desconocido: " + texto.trim());
        }
    }

    /** Un transportador solo ve lo suyo: su login filtra las consultas; los demás roles ven todo (null = sin filtro). */
    private static String loginFiltrado(Acceso acceso) {
        return acceso.soloPropios() ? acceso.usuario() : null;
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
