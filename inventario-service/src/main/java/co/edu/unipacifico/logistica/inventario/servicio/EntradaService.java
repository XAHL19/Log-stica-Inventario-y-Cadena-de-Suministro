package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.cliente.ProveedorCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.DetalleEntrada;
import co.edu.unipacifico.logistica.inventario.dominio.Entrada;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.EntradaRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.EntradaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.EntradaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaEntradaSolicitud;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Entradas de mercancía: lo que un proveedor entrega a una bodega.
 *
 * Registrar una entrada hace dos cosas que deben ocurrir JUNTAS: guardar el documento y subir el stock. Si algo
 * falla, no queda nada a medias (una sola transacción).
 *
 * Qué se hace fuera de la transacción: preguntarle al catálogo si el proveedor y los productos existen y están
 * activos. Es una llamada de red a otro servicio; si estuviera dentro, la conexión a la base de datos quedaría
 * ocupada mientras se espera la respuesta. Si el catálogo no responde, se aborta con un mensaje claro y nada cambió.
 */
@Service
public class EntradaService {

    /** IVA del 19 % que se suma al subtotal. Para cambiarlo basta con modificar esta constante. */
    public static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    private static final String PREFIJO = "ENT";

    private final EntradaRepository entradas;
    private final Referencias referencias;
    private final Consecutivos consecutivos;
    private final InventarioService inventario;
    private final CatalogoCliente catalogo;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public EntradaService(EntradaRepository entradas, Referencias referencias, Consecutivos consecutivos,
                          InventarioService inventario, CatalogoCliente catalogo, TransactionTemplate transaccion,
                          Clock reloj) {
        this.entradas = entradas;
        this.referencias = referencias;
        this.consecutivos = consecutivos;
        this.inventario = inventario;
        this.catalogo = catalogo;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /** Las últimas entradas, de la más reciente a la más antigua (sin las líneas). */
    @Transactional(readOnly = true)
    public List<EntradaRespuesta> listar() {
        return entradas.findTop300ByOrderByIdDesc().stream().map(EntradaRespuesta::resumen).toList();
    }

    @Transactional(readOnly = true)
    public EntradaRespuesta obtener(Long id) {
        return EntradaRespuesta.completa(buscar(id));
    }

    /**
     * Registra una entrada y sube el stock de cada producto en la bodega.
     *
     * @param usuario login de quien la registra (viene del token, nunca del cuerpo de la petición)
     */
    public EntradaRespuesta registrar(EntradaSolicitud solicitud, String usuario) {
        // 1) Validaciones que dependen del catálogo, SIN transacción abierta.
        ProveedorCatalogo proveedor = catalogo.proveedor(solicitud.proveedorId())
                .filter(ProveedorCatalogo::activo)
                .orElseThrow(() -> new ReglaNegocioException("proveedorId", "El proveedor no existe o está inactivo"));
        Map<Long, ProductoCatalogo> productos = referencias.productosActivos(solicitud.lineas());

        // 2) Todo lo que toca la base de datos, de forma atómica.
        return transaccion.execute(estado -> guardar(solicitud, usuario, proveedor, productos));
    }

    /**
     * Anula una entrada: resta del stock lo que había sumado. Si parte de esa mercancía ya salió de la bodega, no
     * alcanza y la anulación completa se rechaza (no se anula "a medias").
     */
    @Transactional
    public EntradaRespuesta anular(Long id, String usuario) {
        Entrada entrada = buscar(id);
        if (!Entrada.REGISTRADA.equals(entrada.getEstado())) {
            throw new ReglaNegocioException("La entrada ya está anulada.");
        }
        String referencia = "Anulación entrada " + entrada.getNumero();
        try {
            entrada.getDetalles().stream()
                    .sorted(Comparator.comparing(DetalleEntrada::getProductoId))
                    .forEach(d -> inventario.restar(entrada.getBodega(), d.getProductoId(), d.getProductoNombre(),
                            d.getCantidad(), Movimiento.ANULACION, referencia, usuario, null));
        }
        catch (ReglaNegocioException e) {
            throw new ReglaNegocioException("No se puede anular la entrada " + entrada.getNumero()
                    + ": parte de esa mercancía ya salió de la bodega. " + e.getMessage());
        }
        entrada.anular();
        return EntradaRespuesta.completa(entrada);
    }

    // ------------------------------------------------------------------ parte transaccional

    private EntradaRespuesta guardar(EntradaSolicitud s, String usuario, ProveedorCatalogo proveedor,
                                     Map<Long, ProductoCatalogo> productos) {
        Bodega bodega = referencias.bodegaActiva(s.bodegaId(), "bodegaId");
        String numero = consecutivos.siguiente(PREFIJO);
        LocalDate fecha = s.fecha() != null ? s.fecha() : LocalDate.now(reloj);

        Entrada entrada = new Entrada(numero, fecha, proveedor.id(), proveedor.razonSocial(), bodega,
                Normalizacion.limpiar(s.documentoProveedor()), Normalizacion.limpiar(s.observacion()), usuario);

        // Las líneas se guardan en el orden en que el usuario las escribió.
        BigDecimal subtotal = BigDecimal.ZERO;
        for (LineaEntradaSolicitud linea : s.lineas()) {
            BigDecimal costo = linea.costoUnitario().setScale(2, RoundingMode.HALF_UP);
            DetalleEntrada detalle = new DetalleEntrada(productos.get(linea.productoId()), linea.cantidad(), costo);
            entrada.agregarDetalle(detalle);
            subtotal = subtotal.add(detalle.getSubtotal());
        }
        BigDecimal iva = subtotal.multiply(TASA_IVA).setScale(2, RoundingMode.HALF_UP);
        entrada.asignarTotales(subtotal, iva);

        // El stock se aplica por orden de producto: es el orden común de bloqueo (ver InventarioService).
        String referencia = "Entrada " + numero;
        s.lineas().stream()
                .sorted(Comparator.comparing(LineaEntradaSolicitud::productoId))
                .forEach(l -> inventario.sumar(bodega, productos.get(l.productoId()), l.cantidad(),
                        Movimiento.ENTRADA_PROVEEDOR, referencia, usuario, null));

        return EntradaRespuesta.completa(entradas.saveAndFlush(entrada));
    }

    private Entrada buscar(Long id) {
        return entradas.conDetalle(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La entrada solicitada no existe"));
    }
}
