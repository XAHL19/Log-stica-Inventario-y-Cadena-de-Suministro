package co.edu.unipacifico.logistica.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Una fila del kardex: lo que entró o salió de una bodega, el saldo que quedó y quién lo hizo.
 * Los movimientos nunca se modifican ni se borran: para corregir un error se registra otro movimiento (ANULACION).
 */
@Entity
@Table(name = "movimientos")
public class Movimiento {

    /** Tipos: sube o baja el stock. */
    public static final String ENTRADA = "ENTRADA";
    public static final String SALIDA = "SALIDA";

    /** Conceptos que no son un tipo de salida (los tipos de salida están en Salida.TIPOS). */
    public static final String ENTRADA_PROVEEDOR = "ENTRADA_PROVEEDOR";
    public static final String TRANSFERENCIA = "TRANSFERENCIA";
    public static final String DESPACHO = "DESPACHO";
    public static final String DEVOLUCION = "DEVOLUCION";
    public static final String ANULACION = "ANULACION";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(nullable = false, length = 10)
    private String tipo;

    @Column(nullable = false, length = 20)
    private String concepto;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_nombre", nullable = false, length = 120)
    private String productoNombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @Column(nullable = false)
    private int cantidad;

    /** Existencias que quedaron en la bodega después de este movimiento. */
    @Column(nullable = false)
    private int saldo;

    @Column(nullable = false, length = 60)
    private String referencia;

    @Column(length = 50)
    private String usuario;

    /** Clave de la operación que lo pidió (solo si vino de otro servicio); permite reconocer una petición repetida. */
    @Column(name = "operacion_clave", length = 80)
    private String operacionClave;

    protected Movimiento() {
        // requerido por JPA
    }

    /** Crea el movimiento con el saldo que la existencia tiene EN ESTE MOMENTO (llamar después de sumar o restar). */
    public Movimiento(String tipo, String concepto, Existencia existencia, int cantidad, String referencia,
                      String usuario, String operacionClave) {
        this.fecha = LocalDateTime.now();
        this.tipo = tipo;
        this.concepto = concepto;
        this.productoId = existencia.getProductoId();
        this.productoCodigo = existencia.getProductoCodigo();
        this.productoNombre = existencia.getProductoNombre();
        this.bodega = existencia.getBodega();
        this.cantidad = cantidad;
        this.saldo = existencia.getCantidad();
        this.referencia = referencia;
        this.usuario = usuario;
        this.operacionClave = operacionClave;
    }

    public Long getId() { return id; }
    public LocalDateTime getFecha() { return fecha; }
    public String getTipo() { return tipo; }
    public String getConcepto() { return concepto; }
    public Long getProductoId() { return productoId; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoNombre() { return productoNombre; }
    public Bodega getBodega() { return bodega; }
    public int getCantidad() { return cantidad; }
    public int getSaldo() { return saldo; }
    public String getReferencia() { return referencia; }
    public String getUsuario() { return usuario; }
    public String getOperacionClave() { return operacionClave; }
}
