package co.edu.unipacifico.logistica.despachos.dominio;

import co.edu.unipacifico.logistica.despachos.cliente.ProductoCatalogo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Una línea de un despacho: un producto, su cantidad y el precio por unidad pactado.
 * El código y el nombre son una COPIA del catálogo al momento de crear el despacho: así el documento se lee igual
 * aunque después cambie el producto o el catálogo esté apagado.
 */
@Entity
@Table(name = "detalle_despacho")
public class DetalleDespacho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "despacho_id", nullable = false)
    private Despacho despacho;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_nombre", nullable = false, length = 120)
    private String productoNombre;

    @Column(nullable = false)
    private int cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 14, scale = 2)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    protected DetalleDespacho() {
        // requerido por JPA
    }

    public DetalleDespacho(ProductoCatalogo producto, int cantidad, BigDecimal precioUnitario) {
        this.productoId = producto.id();
        this.productoCodigo = producto.codigo();
        this.productoNombre = producto.nombre();
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
        this.subtotal = precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }

    void asignarDespacho(Despacho despacho) {
        this.despacho = despacho;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoNombre() { return productoNombre; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getSubtotal() { return subtotal; }
}
