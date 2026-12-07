package co.edu.unipacifico.logistica.despachos.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Una línea de la historia de un despacho: qué pasó, cuándo y quién lo hizo. Nunca se modifica ni se borra. */
@Entity
@Table(name = "seguimiento_despacho")
public class SeguimientoDespacho {

    /** Largo máximo del detalle (la columna admite 255 caracteres). */
    static final int MAXIMO_DETALLE = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "despacho_id", nullable = false)
    private Despacho despacho;

    /** Estado en el que quedó el despacho después de este evento. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoDespacho estado;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(length = 50)
    private String usuario;

    @Column(nullable = false, length = MAXIMO_DETALLE)
    private String detalle;

    protected SeguimientoDespacho() {
        // requerido por JPA
    }

    SeguimientoDespacho(Despacho despacho, EstadoDespacho estado, LocalDateTime fecha, String usuario, String detalle) {
        this.despacho = despacho;
        this.estado = estado;
        this.fecha = fecha;
        this.usuario = usuario;
        // El detalle puede incluir texto escrito por una persona (motivo de devolución); se recorta para que quepa.
        this.detalle = detalle.length() <= MAXIMO_DETALLE ? detalle : detalle.substring(0, MAXIMO_DETALLE - 1) + "…";
    }

    public Long getId() { return id; }
    public EstadoDespacho getEstado() { return estado; }
    public LocalDateTime getFecha() { return fecha; }
    public String getUsuario() { return usuario; }
    public String getDetalle() { return detalle; }
}
