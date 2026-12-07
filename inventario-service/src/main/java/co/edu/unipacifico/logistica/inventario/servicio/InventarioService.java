package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.dominio.Existencia;
import co.edu.unipacifico.logistica.inventario.dominio.Movimiento;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.ExistenciaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.MovimientoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * El ÚNICO lugar que cambia el stock. Entradas, salidas, transferencias, anulaciones y operaciones de despachos
 * llaman a estos métodos; así cada cambio de existencias deja su fila en el kardex.
 *
 * Reglas que se cumplen aquí y no en los documentos:
 *   - La fila de existencias se BLOQUEA (SELECT ... FOR UPDATE) antes de leer el saldo. Dos operaciones que quieren
 *     el mismo producto en la misma bodega se hacen una detrás de otra: no se puede vender dos veces la misma unidad.
 *   - El stock nunca queda negativo.
 *   - Todos los métodos exigen una transacción abierta (MANDATORY): o se aplica todo el documento o no se aplica nada.
 *
 * Orden de bloqueo: los documentos recorren sus líneas ordenadas por producto. Si todos bloquean en el mismo orden,
 * dos documentos simultáneos no pueden esperarse el uno al otro (interbloqueo).
 */
@Service
public class InventarioService {

    private final ExistenciaRepository existencias;
    private final MovimientoRepository movimientos;

    public InventarioService(ExistenciaRepository existencias, MovimientoRepository movimientos) {
        this.existencias = existencias;
        this.movimientos = movimientos;
    }

    /**
     * Suma unidades de un producto a una bodega. Si es la primera vez que ese producto entra a esa bodega crea
     * la fila de existencias; si no, renueva la copia de los datos del producto (nombre, unidad, precio).
     *
     * @param operacionClave clave de la operación que lo pidió, si vino de otro servicio; null en el resto
     * @return las existencias ya actualizadas (con el saldo nuevo)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Existencia sumar(Bodega bodega, ProductoCatalogo producto, int cantidad, String concepto,
                            String referencia, String usuario, String operacionClave) {
        Existencia existencia = existencias.bloquear(producto.id(), bodega.getId())
                .orElseGet(() -> existencias.saveAndFlush(new Existencia(producto, bodega)));
        existencia.copiarDatos(producto);
        existencia.sumar(cantidad);
        movimientos.save(new Movimiento(Movimiento.ENTRADA, concepto, existencia, cantidad, referencia, usuario,
                operacionClave));
        return existencia;
    }

    /**
     * Devuelve unidades a una fila de existencias que YA existe (es lo que pasa al anular una salida: la mercancía
     * vuelve al lugar de donde salió). No necesita consultar el catálogo.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Existencia sumarExistente(Bodega bodega, Long productoId, int cantidad, String concepto,
                                     String referencia, String usuario, String operacionClave) {
        Existencia existencia = existencias.bloquear(productoId, bodega.getId())
                .orElseThrow(() -> new ReglaNegocioException(
                        "No hay registro de existencias de ese producto en " + bodega.getNombre() + "."));
        existencia.sumar(cantidad);
        movimientos.save(new Movimiento(Movimiento.ENTRADA, concepto, existencia, cantidad, referencia, usuario,
                operacionClave));
        return existencia;
    }

    /**
     * Resta unidades de una bodega. Si no hay suficientes rechaza la operación completa, sin tocar nada.
     *
     * @param productoNombre solo se usa para escribir el mensaje de error
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Existencia restar(Bodega bodega, Long productoId, String productoNombre, int cantidad, String concepto,
                             String referencia, String usuario, String operacionClave) {
        Existencia existencia = existencias.bloquear(productoId, bodega.getId()).orElse(null);
        int disponible = existencia == null ? 0 : existencia.getCantidad();
        if (existencia == null || disponible < cantidad) {
            throw new ReglaNegocioException(String.format(
                    "Existencias insuficientes de %s en %s: disponible %d, solicitado %d.",
                    productoNombre, bodega.getNombre(), disponible, cantidad));
        }
        existencia.restar(cantidad);
        movimientos.save(new Movimiento(Movimiento.SALIDA, concepto, existencia, cantidad, referencia, usuario,
                operacionClave));
        return existencia;
    }

    /**
     * Bloquea, en orden de bodega, las dos filas que una transferencia va a tocar (la de origen y la de destino).
     * Así una transferencia A→B y otra B→A del mismo producto no se esperan mutuamente.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquearParaTransferir(Long productoId, Long bodegaA, Long bodegaB) {
        existencias.bloquear(productoId, Math.min(bodegaA, bodegaB));
        existencias.bloquear(productoId, Math.max(bodegaA, bodegaB));
    }
}
