package co.edu.unipacifico.logistica.despachos.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Un pedido de entrega: qué productos salen de qué bodega, para qué cliente, con qué transportador.
 *
 * Los datos de otros servicios (cliente, bodega, transportador, productos) se guardan como el ID más una COPIA del
 * nombre. No hay llaves foráneas hacia otros esquemas: cada servicio es dueño de lo suyo.
 *
 * El estado solo cambia por {@link #cambiarEstado}, que respeta la máquina de estados de {@link EstadoDespacho} y deja
 * siempre una línea en el seguimiento.
 */
@Entity
@Table(name = "despachos")
public class Despacho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String numero;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "cliente_nombre", nullable = false, length = 120)
    private String clienteNombre;

    @Column(name = "bodega_id", nullable = false)
    private Long bodegaId;

    @Column(name = "bodega_nombre", nullable = false, length = 100)
    private String bodegaNombre;

    @Column(name = "direccion_entrega", nullable = false, length = 200)
    private String direccionEntrega;

    @Column(name = "transportador_id", nullable = false)
    private Long transportadorId;

    @Column(name = "transportador_login", nullable = false, length = 50)
    private String transportadorLogin;

    @Column(name = "transportador_nombre", nullable = false, length = 120)
    private String transportadorNombre;

    @Column(length = 20)
    private String vehiculo;

    @Column(name = "numero_guia", length = 40)
    private String numeroGuia;

    @Column(length = 255)
    private String observacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoDespacho estado = EstadoDespacho.PENDIENTE;

    /** No nulo mientras una orden a inventario espera confirmación (ver {@link OperacionPendiente}). */
    @Enumerated(EnumType.STRING)
    @Column(name = "operacion_pendiente", length = 15)
    private OperacionPendiente operacionPendiente;

    @Column(name = "motivo_devolucion", length = 255)
    private String motivoDevolucion;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal iva = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** Login de quien creó el despacho (viene del token). */
    @Column(length = 50)
    private String usuario;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_salida")
    private LocalDateTime fechaSalida;

    @Column(name = "fecha_entrega")
    private LocalDateTime fechaEntrega;

    @OneToMany(mappedBy = "despacho", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetalleDespacho> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "despacho", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<SeguimientoDespacho> seguimiento = new ArrayList<>();

    protected Despacho() {
        // requerido por JPA
    }

    public Despacho(String numero, LocalDate fecha, Long clienteId, String clienteNombre, Long bodegaId,
                    String bodegaNombre, String direccionEntrega, Long transportadorId, String transportadorLogin,
                    String transportadorNombre, String vehiculo, String numeroGuia, String observacion,
                    String usuario, LocalDateTime fechaCreacion) {
        this.numero = numero;
        this.fecha = fecha;
        this.clienteId = clienteId;
        this.clienteNombre = clienteNombre;
        this.bodegaId = bodegaId;
        this.bodegaNombre = bodegaNombre;
        this.direccionEntrega = direccionEntrega;
        this.transportadorId = transportadorId;
        this.transportadorLogin = transportadorLogin;
        this.transportadorNombre = transportadorNombre;
        this.vehiculo = vehiculo;
        this.numeroGuia = numeroGuia;
        this.observacion = observacion;
        this.usuario = usuario;
        this.fechaCreacion = fechaCreacion;
    }

    // ------------------------------------------------------------------ contenido

    public void agregarDetalle(DetalleDespacho detalle) {
        detalle.asignarDespacho(this);
        detalles.add(detalle);
    }

    public void asignarTotales(BigDecimal subtotal, BigDecimal iva) {
        this.subtotal = subtotal;
        this.iva = iva;
        this.total = subtotal.add(iva);
    }

    /** Cambia el transportador y el vehículo (solo tiene sentido mientras el despacho está pendiente). */
    public void asignarTransportador(Long id, String login, String nombre, String vehiculo) {
        this.transportadorId = id;
        this.transportadorLogin = login;
        this.transportadorNombre = nombre;
        this.vehiculo = vehiculo;
    }

    // ------------------------------------------------------------------ estado y seguimiento

    /** Pasa a otro estado y lo deja anotado en el seguimiento. Una transición no permitida es un error de programa. */
    public void cambiarEstado(EstadoDespacho nuevo, String usuario, String detalle, LocalDateTime cuando) {
        if (!estado.puedePasarA(nuevo)) {
            throw new IllegalStateException("Transición no permitida: " + estado + " -> " + nuevo);
        }
        this.estado = nuevo;
        anotar(usuario, detalle, cuando);
    }

    /** Agrega una línea al seguimiento sin cambiar el estado (creación, reasignación). */
    public void anotar(String usuario, String detalle, LocalDateTime cuando) {
        seguimiento.add(new SeguimientoDespacho(this, estado, cuando, usuario, detalle));
    }

    /** Deja anotado que se va a pedir esta operación a inventario y todavía no hay confirmación. */
    public void anotarOperacionPendiente(OperacionPendiente operacion) {
        this.operacionPendiente = operacion;
    }

    /** La operación quedó resuelta (confirmada, o inventario aseguró que no hizo nada). */
    public void limpiarOperacionPendiente() {
        this.operacionPendiente = null;
    }

    public void registrarSalida(LocalDateTime cuando) {
        this.fechaSalida = cuando;
    }

    public void registrarEntrega(LocalDateTime cuando) {
        this.fechaEntrega = cuando;
    }

    public void registrarMotivoDevolucion(String motivo) {
        this.motivoDevolucion = motivo;
    }

    // ------------------------------------------------------------------ lectura

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getFecha() { return fecha; }
    public Long getClienteId() { return clienteId; }
    public String getClienteNombre() { return clienteNombre; }
    public Long getBodegaId() { return bodegaId; }
    public String getBodegaNombre() { return bodegaNombre; }
    public String getDireccionEntrega() { return direccionEntrega; }
    public Long getTransportadorId() { return transportadorId; }
    public String getTransportadorLogin() { return transportadorLogin; }
    public String getTransportadorNombre() { return transportadorNombre; }
    public String getVehiculo() { return vehiculo; }
    public String getNumeroGuia() { return numeroGuia; }
    public String getObservacion() { return observacion; }
    public EstadoDespacho getEstado() { return estado; }
    public OperacionPendiente getOperacionPendiente() { return operacionPendiente; }
    public String getMotivoDevolucion() { return motivoDevolucion; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getIva() { return iva; }
    public BigDecimal getTotal() { return total; }
    public String getUsuario() { return usuario; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaSalida() { return fechaSalida; }
    public LocalDateTime getFechaEntrega() { return fechaEntrega; }
    public List<DetalleDespacho> getDetalles() { return detalles; }
    public List<SeguimientoDespacho> getSeguimiento() { return seguimiento; }
}
