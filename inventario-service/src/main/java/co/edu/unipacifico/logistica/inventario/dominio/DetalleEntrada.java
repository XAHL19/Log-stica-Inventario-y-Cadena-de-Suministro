package co.edu.unipacifico.logistica.inventario.dominio;

import co.edu.unipacifico.logistica.inventario.cliente.ProductoCatalogo;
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

/** Una línea de una entrada: un producto, su cantidad y lo que costó cada unidad. */
@Entity
@Table(name = "detalle_entrada")
public class DetalleEntrada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entrada_id", nullable = false)
    private Entrada entrada;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_nombre", nullable = false, length = 120)
    private String productoNombre;

    @Column(nullable = false)
    private int cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 14, scale = 2)
    private BigDecimal costoUnitario;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    protected DetalleEntrada() {
        // requerido por JPA
    }

    public DetalleEntrada(ProductoCatalogo producto, int cantidad, BigDecimal costoUnitario) {
        this.productoId = producto.id();
        this.productoCodigo = producto.codigo();
        this.productoNombre = producto.nombre();
        this.cantidad = cantidad;
        this.costoUnitario = costoUnitario;
        this.subtotal = costoUnitario.multiply(BigDecimal.valueOf(cantidad));
    }

    void asignarEntrada(Entrada entrada) {
        this.entrada = entrada;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoNombre() { return productoNombre; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public BigDecimal getSubtotal() { return subtotal; }
}
