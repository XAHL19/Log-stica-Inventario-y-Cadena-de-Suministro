package co.edu.unipacifico.logistica.inventario.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Mercancía que llega de un proveedor a una bodega. Una vez registrada solo puede anularse, no editarse. */
@Entity
@Table(name = "entradas")
public class Entrada {

    public static final String REGISTRADA = "REGISTRADA";
    public static final String ANULADA = "ANULADA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String numero;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "proveedor_id", nullable = false)
    private Long proveedorId;

    @Column(name = "proveedor_nombre", nullable = false, length = 120)
    private String proveedorNombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @Column(name = "documento_proveedor", length = 40)
    private String documentoProveedor;

    @Column(nullable = false, length = 15)
    private String estado = REGISTRADA;

    @Column(length = 255)
    private String observacion;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal iva = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(length = 50)
    private String usuario;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(mappedBy = "entrada", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetalleEntrada> detalles = new ArrayList<>();

    protected Entrada() {
        // requerido por JPA
    }

    public Entrada(String numero, LocalDate fecha, Long proveedorId, String proveedorNombre, Bodega bodega,
                   String documentoProveedor, String observacion, String usuario) {
        this.numero = numero;
        this.fecha = fecha;
        this.proveedorId = proveedorId;
        this.proveedorNombre = proveedorNombre;
        this.bodega = bodega;
        this.documentoProveedor = documentoProveedor;
        this.observacion = observacion;
        this.usuario = usuario;
    }

    public void agregarDetalle(DetalleEntrada detalle) {
        detalle.asignarEntrada(this);
        detalles.add(detalle);
    }

    public void asignarTotales(BigDecimal subtotal, BigDecimal iva) {
        this.subtotal = subtotal;
        this.iva = iva;
        this.total = subtotal.add(iva);
    }

    public void anular() {
        this.estado = ANULADA;
    }

    @PrePersist
    void alCrear() {
        fechaCreacion = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getFecha() { return fecha; }
    public Long getProveedorId() { return proveedorId; }
    public String getProveedorNombre() { return proveedorNombre; }
    public Bodega getBodega() { return bodega; }
    public String getDocumentoProveedor() { return documentoProveedor; }
    public String getEstado() { return estado; }
    public String getObservacion() { return observacion; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getIva() { return iva; }
    public BigDecimal getTotal() { return total; }
    public String getUsuario() { return usuario; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public List<DetalleEntrada> getDetalles() { return detalles; }
}
