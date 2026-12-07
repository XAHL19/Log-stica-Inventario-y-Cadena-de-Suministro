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
 * Registro de una operación que pidió otro servicio (despacho o devolución), identificada por una CLAVE única.
 *
 * Sirve para la idempotencia: si despachos-service repite la petición con la misma clave (porque no recibió la
 * respuesta, por ejemplo), aquí se reconoce que ya se hizo y se devuelve el resultado original SIN mover el stock
 * otra vez. La clave tiene un índice único en la base de datos, así que ni dos peticiones simultáneas pueden duplicarla.
 */
@Entity
@Table(name = "operaciones")
public class Operacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String clave;

    @Column(nullable = false, length = 20)
    private String concepto;

    @Column(nullable = false, length = 60)
    private String referencia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    protected Operacion() {
        // requerido por JPA
    }

    public Operacion(String clave, String concepto, String referencia, Bodega bodega) {
        this.clave = clave;
        this.concepto = concepto;
        this.referencia = referencia;
        this.bodega = bodega;
    }

    public Long getId() { return id; }
    public String getClave() { return clave; }
    public String getConcepto() { return concepto; }
    public String getReferencia() { return referencia; }
    public Bodega getBodega() { return bodega; }
    public LocalDateTime getFecha() { return fecha; }
}
