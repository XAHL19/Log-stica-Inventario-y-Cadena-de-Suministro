package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.inventario.cliente.ClienteCatalogo;
import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.DetalleSalida;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.dominio.Salida;
import co.edu.unipacifico.logistica.inventario.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.SalidaRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.SalidaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.SalidaSolicitud;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Salidas de mercancía por una causa distinta del despacho: venta, merma, ajuste o consumo interno.
 * (Los despachos los maneja despachos-service, que le pide a inventario el movimiento con POST /api/operaciones.)
 *
 * Igual que las entradas: lo que depende del catálogo se consulta ANTES de abrir la transacción, y el documento
 * junto con la resta de stock se guardan de forma atómica. El stock nunca queda negativo.
 */
@Service
public class SalidaService {

    private static final String PREFIJO = "SAL";
    private static final String TIPO_VENTA = "VENTA";

    private final SalidaRepository salidas;
    private final Referencias referencias;
    private final Consecutivos consecutivos;
    private final InventarioService inventario;
    private final CatalogoCliente catalogo;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public SalidaService(SalidaRepository salidas, Referencias referencias, Consecutivos consecutivos,
                         InventarioService inventario, CatalogoCliente catalogo, TransactionTemplate transaccion,
                         Clock reloj) {
        this.salidas = salidas;
        this.referencias = referencias;
        this.consecutivos = consecutivos;
        this.inventario = inventario;
        this.catalogo = catalogo;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /** Las últimas salidas, de la más reciente a la más antigua (sin las líneas). */
    @Transactional(readOnly = true)
    public List<SalidaRespuesta> listar() {
        return salidas.findTop300ByOrderByIdDesc().stream().map(SalidaRespuesta::resumen).toList();
    }

    @Transactional(readOnly = true)
    public SalidaRespuesta obtener(Long id) {
        return SalidaRespuesta.completa(buscar(id));
    }

    /** Registra una salida y baja el stock. Si en algún producto no alcanza, no se registra nada. */
    public SalidaRespuesta registrar(SalidaSolicitud solicitud, String usuario) {
        // 1) Lo que depende del catálogo, sin transacción abierta.
        ClienteCatalogo cliente = null;
        if (TIPO_VENTA.equals(solicitud.tipo())) {
            if (solicitud.clienteId() == null) {
                throw new ReglaNegocioException("clienteId", "Una salida por venta debe indicar el cliente");
            }
            cliente = catalogo.cliente(solicitud.clienteId())
                    .filter(ClienteCatalogo::activo)
                    .orElseThrow(() -> new ReglaNegocioException("clienteId", "El cliente no existe o está inactivo"));
        }
        Map<Long, ProductoCatalogo> productos = referencias.productosActivos(solicitud.lineas());

        // 2) Documento y resta de stock, de forma atómica.
        ClienteCatalogo clienteFinal = cliente;
        return transaccion.execute(estado -> guardar(solicitud, usuario, clienteFinal, productos));
    }

    /** Anula una salida: la mercancía vuelve a la bodega de la que salió. */
    @Transactional
    public SalidaRespuesta anular(Long id, String usuario) {
        Salida salida = buscar(id);
        if (!Salida.REGISTRADA.equals(salida.getEstado())) {
            throw new ReglaNegocioException("La salida ya está anulada.");
        }
        String referencia = "Anulación salida " + salida.getNumero();
        salida.getDetalles().stream()
                .sorted(Comparator.comparing(DetalleSalida::getProductoId))
                .forEach(d -> inventario.sumarExistente(salida.getBodega(), d.getProductoId(), d.getCantidad(),
                        Movimiento.ANULACION, referencia, usuario, null));
        salida.anular();
        return SalidaRespuesta.completa(salida);
    }

    // ------------------------------------------------------------------ parte transaccional

    private SalidaRespuesta guardar(SalidaSolicitud s, String usuario, ClienteCatalogo cliente,
                                    Map<Long, ProductoCatalogo> productos) {
        Bodega bodega = referencias.bodegaActiva(s.bodegaId(), "bodegaId");
        String numero = consecutivos.siguiente(PREFIJO);
        LocalDate fecha = s.fecha() != null ? s.fecha() : LocalDate.now(reloj);

        Salida salida = new Salida(numero, fecha, s.tipo(), bodega,
                cliente == null ? null : cliente.id(), cliente == null ? null : cliente.nombres(),
                s.motivo().trim(), usuario);
        for (LineaSolicitud linea : s.lineas()) {
            salida.agregarDetalle(new DetalleSalida(productos.get(linea.productoId()), linea.cantidad()));
        }

        // Se aplica por orden de producto (orden común de bloqueo). El concepto del kardex es el tipo de salida.
        String referencia = "Salida " + numero;
        s.lineas().stream()
                .sorted(Comparator.comparing(LineaSolicitud::productoId))
                .forEach(l -> {
                    ProductoCatalogo producto = productos.get(l.productoId());
                    inventario.restar(bodega, producto.id(), producto.nombre(), l.cantidad(), s.tipo(), referencia,
                            usuario, null);
                });

        return SalidaRespuesta.completa(salidas.saveAndFlush(salida));
    }

    private Salida buscar(Long id) {
        return salidas.conDetalle(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La salida solicitada no existe"));
    }
}
