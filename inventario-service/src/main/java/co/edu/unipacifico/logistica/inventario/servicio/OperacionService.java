package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.config.Roles;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.dominio.Operacion;
import co.edu.unipacifico.logistica.inventario.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.inventario.excepcion.SinPermisoException;
import co.edu.unipacifico.logistica.inventario.repositorio.MovimientoRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.OperacionRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.OperacionSolicitud;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Operaciones que le pide OTRO servicio a inventario: despachos-service saca mercancía cuando un despacho sale
 * (DESPACHO) y la devuelve cuando el despacho no se pudo entregar (DEVOLUCION).
 *
 * IDEMPOTENCIA. Cada petición trae una "clave" única. Si despachos-service no recibe la respuesta (se cortó la
 * conexión, se agotó el tiempo) no sabe si inventario movió el stock o no. Lo seguro es volver a enviar la MISMA
 * petición con la MISMA clave:
 *   - si la primera vez no llegó  -> se ejecuta ahora;
 *   - si la primera vez sí se hizo -> se reconoce la clave y se devuelve el mismo resultado ("repetida": true),
 *     sin mover el stock una segunda vez.
 * La clave tiene un índice único en la base de datos: ni dos peticiones simultáneas con la misma clave pueden
 * ejecutarse dos veces.
 *
 * ATOMICIDAD. Todas las líneas de la operación se aplican en una sola transacción: o se mueven todas o ninguna.
 */
@Service
public class OperacionService {

    /** Quién puede sacar mercancía de una bodega para un despacho. */
    private static final Set<String> ROLES_DESPACHO =
            Set.of(Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA);

    /** Quién puede reportar una devolución: además, el transportador que no pudo entregar. */
    private static final Set<String> ROLES_DEVOLUCION =
            Set.of(Roles.ADMIN, Roles.COORDINADOR, Roles.AUXILIAR_BODEGA, Roles.TRANSPORTADOR);

    private final OperacionRepository operaciones;
    private final MovimientoRepository movimientos;
    private final Referencias referencias;
    private final InventarioService inventario;
    private final TransactionTemplate escritura;
    private final TransactionTemplate lectura;

    public OperacionService(OperacionRepository operaciones, MovimientoRepository movimientos,
                            Referencias referencias, InventarioService inventario,
                            PlatformTransactionManager gestorTransacciones) {
        this.operaciones = operaciones;
        this.movimientos = movimientos;
        this.referencias = referencias;
        this.inventario = inventario;
        this.escritura = new TransactionTemplate(gestorTransacciones);
        this.lectura = new TransactionTemplate(gestorTransacciones);
        this.lectura.setReadOnly(true);
    }

    /**
     * Ejecuta la operación (o reconoce que ya se ejecutó).
     *
     * @param usuario login de quien la pide (del token)
     * @param roles   roles del token; el permiso depende del concepto
     */
    public OperacionRespuesta registrar(OperacionSolicitud solicitud, String usuario, Collection<String> roles) {
        validarPermiso(solicitud.concepto(), roles);
        String clave = solicitud.clave().trim();

        // ¿Ya se hizo? Es el caso de una petición repetida: se responde sin tocar el stock.
        OperacionRespuesta previa = buscarPrevia(clave, solicitud);
        if (previa != null) {
            return previa;
        }

        // El catálogo se consulta antes de abrir la transacción (ver EntradaService).
        Map<Long, ProductoCatalogo> productos = referencias.productosExistentes(solicitud.lineas());

        try {
            return escritura.execute(estado -> ejecutar(solicitud, clave, usuario, productos));
        }
        catch (DataIntegrityViolationException e) {
            // Otra petición con la MISMA clave ganó la carrera por unos milisegundos: se responde con su resultado.
            OperacionRespuesta ganadora = buscarPrevia(clave, solicitud);
            if (ganadora != null) {
                return ganadora;
            }
            throw e;
        }
    }

    // ------------------------------------------------------------------ parte transaccional

    private OperacionRespuesta ejecutar(OperacionSolicitud s, String clave, String usuario,
                                        Map<Long, ProductoCatalogo> productos) {
        Bodega bodega = referencias.bodegaActiva(s.bodegaId(), "bodegaId");
        String referencia = s.referencia().trim();

        // Lo PRIMERO es registrar la clave: si ya existe, el índice único rechaza esta transacción completa.
        operaciones.saveAndFlush(new Operacion(clave, s.concepto(), referencia, bodega));

        boolean despacho = Movimiento.DESPACHO.equals(s.concepto());
        List<OperacionRespuesta.Linea> lineas = new ArrayList<>();
        // Por orden de producto: es el orden común de bloqueo (ver InventarioService).
        List<LineaSolicitud> ordenadas = s.lineas().stream()
                .sorted(Comparator.comparing(LineaSolicitud::productoId)).toList();
        for (LineaSolicitud linea : ordenadas) {
            ProductoCatalogo producto = productos.get(linea.productoId());
            Existencia existencia = despacho
                    ? inventario.restar(bodega, producto.id(), producto.nombre(), linea.cantidad(),
                            Movimiento.DESPACHO, referencia, usuario, clave)
                    : inventario.sumar(bodega, producto, linea.cantidad(), Movimiento.DEVOLUCION, referencia,
                            usuario, clave);
            lineas.add(new OperacionRespuesta.Linea(producto.id(), producto.codigo(), producto.nombre(),
                    linea.cantidad(), existencia.getCantidad()));
        }
        return new OperacionRespuesta(clave, s.concepto(), referencia, bodega.getId(), bodega.getNombre(), false,
                lineas);
    }

    // ------------------------------------------------------------------ petición repetida

    /**
     * Si la clave ya se procesó, reconstruye la respuesta original a partir del kardex. Si la clave existe pero
     * esta petición pide algo DISTINTO (otro concepto, otra bodega, otros productos), es un error de quien llama:
     * se responde 409 en vez de devolver un resultado que no corresponde.
     *
     * @return la respuesta marcada como repetida, o null si la clave es nueva
     */
    private OperacionRespuesta buscarPrevia(String clave, OperacionSolicitud s) {
        return lectura.execute(estado -> {
            Optional<Operacion> existente = operaciones.findByClave(clave);
            if (existente.isEmpty()) {
                return null;
            }
            Operacion operacion = existente.get();
            List<Movimiento> hechos = movimientos.porOperacion(clave);
            if (!operacion.getConcepto().equals(s.concepto())
                    || !operacion.getBodega().getId().equals(s.bodegaId())
                    || !operacion.getReferencia().equals(s.referencia().trim())
                    || !unidadesPorProducto(hechos).equals(unidadesPedidas(s.lineas()))) {
                throw new RegistroDuplicadoException("clave",
                        "La clave de operación ya se usó para una operación distinta.");
            }
            List<OperacionRespuesta.Linea> lineas = hechos.stream()
                    .map(m -> new OperacionRespuesta.Linea(m.getProductoId(), m.getProductoCodigo(),
                            m.getProductoNombre(), m.getCantidad(), m.getSaldo()))
                    .toList();
            return new OperacionRespuesta(clave, operacion.getConcepto(), operacion.getReferencia(),
                    operacion.getBodega().getId(), operacion.getBodega().getNombre(), true, lineas);
        });
    }

    private static Map<Long, Integer> unidadesPorProducto(List<Movimiento> hechos) {
        Map<Long, Integer> total = new HashMap<>();
        hechos.forEach(m -> total.merge(m.getProductoId(), m.getCantidad(), Integer::sum));
        return total;
    }

    private static Map<Long, Integer> unidadesPedidas(List<LineaSolicitud> lineas) {
        Map<Long, Integer> total = new HashMap<>();
        lineas.forEach(l -> total.merge(l.productoId(), l.cantidad(), Integer::sum));
        return total;
    }

    // ------------------------------------------------------------------ permisos

    /**
     * Regla fina que las rutas de SeguridadConfig no pueden expresar porque depende del cuerpo de la petición:
     * sacar mercancía (DESPACHO) es de bodega; reportar una devolución también puede hacerla el transportador.
     */
    private static void validarPermiso(String concepto, Collection<String> roles) {
        boolean esDespacho = Movimiento.DESPACHO.equals(concepto);
        Set<String> permitidos = esDespacho ? ROLES_DESPACHO : ROLES_DEVOLUCION;
        if (roles.stream().noneMatch(permitidos::contains)) {
            throw new SinPermisoException(esDespacho
                    ? "Solo el personal de bodega puede sacar mercancía para un despacho."
                    : "Su rol no puede registrar devoluciones de mercancía.");
        }
    }
}
