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

/** Traslado de mercancía de una bodega a otra. Por cada producto sale de la de origen y entra a la de destino. */
@Entity
@Table(name = "transferencias")
public class Transferencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String numero;

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_origen_id", nullable = false)
    private Bodega bodegaOrigen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_destino_id", nullable = false)
    private Bodega bodegaDestino;

    @Column(length = 100)
    private String responsable;

    @Column(length = 255)
    private String observacion;

    @Column(length = 50)
    private String usuario;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(mappedBy = "transferencia", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetalleTransferencia> detalles = new ArrayList<>();

    protected Transferencia() {
        // requerido por JPA
    }

    public Transferencia(String numero, LocalDate fecha, Bodega bodegaOrigen, Bodega bodegaDestino,
                         String responsable, String observacion, String usuario) {
        this.numero = numero;
        this.fecha = fecha;
        this.bodegaOrigen = bodegaOrigen;
        this.bodegaDestino = bodegaDestino;
        this.responsable = responsable;
        this.observacion = observacion;
        this.usuario = usuario;
    }

    public void agregarDetalle(DetalleTransferencia detalle) {
        detalle.asignarTransferencia(this);
        detalles.add(detalle);
    }

    @PrePersist
    void alCrear() {
        fechaCreacion = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getFecha() { return fecha; }
    public Bodega getBodegaOrigen() { return bodegaOrigen; }
    public Bodega getBodegaDestino() { return bodegaDestino; }
    public String getResponsable() { return responsable; }
    public String getObservacion() { return observacion; }
    public String getUsuario() { return usuario; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public List<DetalleTransferencia> getDetalles() { return detalles; }
}
