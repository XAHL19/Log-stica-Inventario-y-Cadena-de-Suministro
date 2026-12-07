package co.edu.unipacifico.logistica.usuarios.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cuenta de usuario (tabla usuarios).
 *
 * Además de los datos, la entidad conoce las reglas de bloqueo por intentos fallidos
 * (registrarFallo / registrarAccesoExitoso / estaBloqueada). Así la regla vive en un solo lugar
 * y se puede probar sin base de datos.
 */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String login;

    @Column(length = 60)
    private String nombre;

    @Column(length = 50)
    private String apellido;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    /** Hash BCrypt. Nunca se guarda ni se devuelve la clave en claro. */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Column(name = "bloqueado_hasta")
    private LocalDateTime bloqueadoHasta;

    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_modificacion")
    private LocalDateTime fechaModificacion;

    // Relación interna a este servicio (rol y usuarios viven en el mismo esquema), por eso sí es JPA.
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "usuarios_roles",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "rol_id"))
    private Set<Rol> roles = new HashSet<>();

    protected Usuario() {
        // Constructor que exige JPA
    }

    public Usuario(String login, String nombre, String apellido, String email, String passwordCifrada) {
        this.login = login;
        this.nombre = nombre;
        this.apellido = apellido;
        this.email = email;
        this.password = passwordCifrada;
    }

    @PrePersist
    void antesDeInsertar() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
    }

    // ---------------------------------------------------------------- reglas de bloqueo

    /** La cuenta está bloqueada mientras la fecha de desbloqueo todavía no llegue. */
    public boolean estaBloqueada(LocalDateTime ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /**
     * Cuenta un intento fallido. Al llegar al máximo bloquea la cuenta durante {@code bloqueo}
     * y reinicia el contador.
     *
     * @return true si con este fallo la cuenta quedó bloqueada
     */
    public boolean registrarFallo(int maxIntentos, Duration bloqueo, LocalDateTime ahora) {
        intentosFallidos++;
        if (intentosFallidos >= maxIntentos) {
            bloqueadoHasta = ahora.plus(bloqueo);
            intentosFallidos = 0;
            return true;
        }
        return false;
    }

    /** Un inicio de sesión correcto borra los fallos y anota la fecha del acceso. */
    public void registrarAccesoExitoso(LocalDateTime ahora) {
        intentosFallidos = 0;
        bloqueadoHasta = null;
        ultimoAcceso = ahora;
    }

    /** Desbloqueo manual por el administrador. */
    public void desbloquear() {
        intentosFallidos = 0;
        bloqueadoHasta = null;
    }

    // ---------------------------------------------------------------- consultas de apoyo

    /** "Nombre Apellido", o el login si la cuenta no tiene nombre. */
    public String nombreCompleto() {
        String completo = ((nombre == null ? "" : nombre) + " " + (apellido == null ? "" : apellido)).trim();
        return completo.isEmpty() ? login : completo;
    }

    /** Nombres de los roles ordenados alfabéticamente (para respuestas estables). */
    public List<String> nombresDeRoles() {
        return roles.stream().map(Rol::getNombre).sorted().toList();
    }

    public boolean tieneRol(String nombreRol) {
        return roles.stream().anyMatch(r -> r.getNombre().equals(nombreRol));
    }

    // ---------------------------------------------------------------- getters y setters

    public Long getId() { return id; }

    public String getLogin() { return login; }

    public String getNombre() { return nombre; }

    public String getApellido() { return apellido; }

    public String getEmail() { return email; }

    public String getPassword() { return password; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getIntentosFallidos() { return intentosFallidos; }

    public LocalDateTime getBloqueadoHasta() { return bloqueadoHasta; }

    public LocalDateTime getUltimoAcceso() { return ultimoAcceso; }

    public LocalDateTime getFechaCreacion() { return fechaCreacion; }

    public LocalDateTime getFechaModificacion() { return fechaModificacion; }
    public void setFechaModificacion(LocalDateTime fechaModificacion) { this.fechaModificacion = fechaModificacion; }

    public Set<Rol> getRoles() { return roles; }
}
