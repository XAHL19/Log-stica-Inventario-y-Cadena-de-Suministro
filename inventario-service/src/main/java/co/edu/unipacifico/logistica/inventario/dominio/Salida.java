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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Mercancía que sale de una bodega por una causa distinta del despacho: venta, merma, ajuste o consumo interno. */
@Entity
@Table(name = "salidas")
public class Salida {

    public static final String REGISTRADA = "REGISTRADA";
    public static final String ANULADA = "ANULADA";

    /** Tipos de salida permitidos; también son el concepto del movimiento en el kardex. */
    public static final List<String> TIPOS = List.of("VENTA", "MERMA", "AJUSTE", "CONSUMO_INTERNO");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String numero;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, length = 20)
    private String tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    /** Solo en las ventas. */
    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "cliente_nombre", length = 120)
    private String clienteNombre;

    @Column(nullable = false, length = 255)
    private String motivo;

    @Column(nullable = false, length = 15)
    private String estado = REGISTRADA;

    @Column(length = 50)
    private String usuario;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(mappedBy = "salida", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetalleSalida> detalles = new ArrayList<>();

    protected Salida() {
        // requerido por JPA
    }

    public Salida(String numero, LocalDate fecha, String tipo, Bodega bodega, Long clienteId, String clienteNombre,
                  String motivo, String usuario) {
        this.numero = numero;
        this.fecha = fecha;
        this.tipo = tipo;
        this.bodega = bodega;
        this.clienteId = clienteId;
        this.clienteNombre = clienteNombre;
        this.motivo = motivo;
        this.usuario = usuario;
    }

    public void agregarDetalle(DetalleSalida detalle) {
        detalle.asignarSalida(this);
        detalles.add(detalle);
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
    public String getTipo() { return tipo; }
    public Bodega getBodega() { return bodega; }
    public Long getClienteId() { return clienteId; }
    public String getClienteNombre() { return clienteNombre; }
    public String getMotivo() { return motivo; }
    public String getEstado() { return estado; }
    public String getUsuario() { return usuario; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public List<DetalleSalida> getDetalles() { return detalles; }
}
