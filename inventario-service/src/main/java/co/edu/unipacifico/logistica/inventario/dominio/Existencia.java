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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Cuánto hay de un producto en una bodega. Hay una sola fila por pareja (producto, bodega).
 *
 * El producto es de catalogo-service: aquí solo se guarda su id y una copia del código, el nombre, la unidad y
 * el último precio de compra, que se renueva en cada movimiento. Esa copia permite mostrar y valorar el stock
 * sin llamar al catálogo.
 */
@Entity
@Table(name = "existencias",
        uniqueConstraints = @UniqueConstraint(name = "uq_existencia", columnNames = {"producto_id", "bodega_id"}))
public class Existencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @Column(nullable = false)
    private int cantidad;

    @Column(name = "producto_codigo", nullable = false, length = 30)
    private String productoCodigo;

    @Column(name = "producto_nombre", nullable = false, length = 120)
    private String productoNombre;

    @Column(name = "unidad_medida", nullable = false, length = 20)
    private String unidadMedida;

    @Column(name = "costo_unitario", nullable = false, precision = 14, scale = 2)
    private BigDecimal costoUnitario = BigDecimal.ZERO;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    protected Existencia() {
        // requerido por JPA
    }

    public Existencia(ProductoCatalogo producto, Bodega bodega) {
        this.productoId = producto.id();
        this.bodega = bodega;
        copiarDatos(producto);
    }

    /** Renueva la copia de los datos del producto con lo que acaba de decir el catálogo. */
    public void copiarDatos(ProductoCatalogo producto) {
        this.productoCodigo = producto.codigo();
        this.productoNombre = producto.nombre();
        this.unidadMedida = producto.unidadMedida();
        if (producto.precioCompra() != null) {
            this.costoUnitario = producto.precioCompra();
        }
    }

    public void sumar(int unidades) {
        cantidad += unidades;
    }

    public void restar(int unidades) {
        cantidad -= unidades;
    }

    @PrePersist
    @PreUpdate
    void alGuardar() {
        fechaActualizacion = LocalDateTime.now();
    }

    public BigDecimal getValorTotal() {
        return costoUnitario.multiply(BigDecimal.valueOf(cantidad));
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Bodega getBodega() { return bodega; }
    public int getCantidad() { return cantidad; }
    public String getProductoCodigo() { return productoCodigo; }
    public String getProductoNombre() { return productoNombre; }
    public String getUnidadMedida() { return unidadMedida; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
}
