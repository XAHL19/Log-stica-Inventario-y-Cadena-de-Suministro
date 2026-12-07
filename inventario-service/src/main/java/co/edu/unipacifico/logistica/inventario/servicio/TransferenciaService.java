package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.DetalleTransferencia;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.dominio.Transferencia;
import co.edu.unipacifico.logistica.inventario.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.TransferenciaRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.LineaSolicitud;
import co.edu.unipacifico.logistica.inventario.web.dto.TransferenciaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.TransferenciaSolicitud;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transferencias entre bodegas. Por cada producto: SALE de la bodega de origen y ENTRA a la de destino, dos filas
 * del kardex con el concepto TRANSFERENCIA. Es todo o nada: si en el origen no alcanza el stock de un solo producto,
 * no se mueve ninguno (una sola transacción).
 */
@Service
public class TransferenciaService {

    private static final String PREFIJO = "TRF";

    private final TransferenciaRepository transferencias;
    private final Referencias referencias;
    private final Consecutivos consecutivos;
    private final InventarioService inventario;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public TransferenciaService(TransferenciaRepository transferencias, Referencias referencias,
                                Consecutivos consecutivos, InventarioService inventario,
                                TransactionTemplate transaccion, Clock reloj) {
        this.transferencias = transferencias;
        this.referencias = referencias;
        this.consecutivos = consecutivos;
        this.inventario = inventario;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /** Las últimas transferencias, de la más reciente a la más antigua (sin las líneas). */
    @Transactional(readOnly = true)
    public List<TransferenciaRespuesta> listar() {
        return transferencias.findTop300ByOrderByIdDesc().stream().map(TransferenciaRespuesta::resumen).toList();
    }

    @Transactional(readOnly = true)
    public TransferenciaRespuesta obtener(Long id) {
        Transferencia transferencia = transferencias.conDetalle(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La transferencia solicitada no existe"));
        return TransferenciaRespuesta.completa(transferencia);
    }

    public TransferenciaRespuesta registrar(TransferenciaSolicitud solicitud, String usuario) {
        if (solicitud.bodegaOrigenId().equals(solicitud.bodegaDestinoId())) {
            throw new ReglaNegocioException("bodegaDestinoId", "La bodega de destino debe ser distinta a la de origen");
        }
        // El catálogo se consulta antes de abrir la transacción (ver EntradaService).
        Map<Long, ProductoCatalogo> productos = referencias.productosActivos(solicitud.lineas());
        return transaccion.execute(estado -> guardar(solicitud, usuario, productos));
    }

    // ------------------------------------------------------------------ parte transaccional

    private TransferenciaRespuesta guardar(TransferenciaSolicitud s, String usuario,
                                           Map<Long, ProductoCatalogo> productos) {
        Bodega origen = referencias.bodegaActiva(s.bodegaOrigenId(), "bodegaOrigenId");
        Bodega destino = referencias.bodegaActiva(s.bodegaDestinoId(), "bodegaDestinoId");
        String numero = consecutivos.siguiente(PREFIJO);
        LocalDate fecha = s.fecha() != null ? s.fecha() : LocalDate.now(reloj);

        Transferencia transferencia = new Transferencia(numero, fecha, origen, destino,
                Normalizacion.limpiar(s.responsable()), Normalizacion.limpiar(s.observacion()), usuario);
        for (LineaSolicitud linea : s.lineas()) {
            transferencia.agregarDetalle(new DetalleTransferencia(productos.get(linea.productoId()), linea.cantidad()));
        }

        String referencia = "Transferencia " + numero;
        s.lineas().stream()
                .sorted(Comparator.comparing(LineaSolicitud::productoId))
                .forEach(l -> {
                    ProductoCatalogo producto = productos.get(l.productoId());
                    inventario.bloquearParaTransferir(producto.id(), origen.getId(), destino.getId());
                    inventario.restar(origen, producto.id(), producto.nombre(), l.cantidad(),
                            Movimiento.TRANSFERENCIA, referencia, usuario, null);
                    inventario.sumar(destino, producto, l.cantidad(), Movimiento.TRANSFERENCIA, referencia, usuario,
                            null);
                });

        return TransferenciaRespuesta.completa(transferencias.saveAndFlush(transferencia));
    }
}
