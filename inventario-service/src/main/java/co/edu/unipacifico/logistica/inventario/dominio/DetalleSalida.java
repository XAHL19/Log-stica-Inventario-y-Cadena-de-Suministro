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

/** Una línea de una salida: un producto y cuántas unidades salieron. */
@Entity
@Table(name = "detalle_salida")
public class DetalleSalida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salida_id", nullable = false)
    private Salida salida;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_nombre", nullable = false, length = 120)
    private String productoNombre;

    @Column(nullable = false)
    private int cantidad;

    protected DetalleSalida() {
        // requerido por JPA
    }

    public DetalleSalida(ProductoCatalogo producto, int cantidad) {
        this.productoId = producto.id();
        this.productoCodigo = producto.codigo();
        this.productoNombre = producto.nombre();
        this.cantidad = cantidad;
    }

    void asignarSalida(Salida salida) {
        this.salida = salida;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoNombre() { return productoNombre; }
    public int getCantidad() { return cantidad; }
}
