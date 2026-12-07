package co.edu.unipacifico.logistica.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Último número usado de un tipo de documento: prefijo "ENT" y último 7 significa que el próximo es ENT-00008. */
@Entity
@Table(name = "consecutivos")
public class Consecutivo {

    @Id
    @Column(length = 10)
    private String prefijo;

    @Column(nullable = false)
    private long ultimo;

    protected Consecutivo() {
        // requerido por JPA
    }

    public Consecutivo(String prefijo) {
        this.prefijo = prefijo;
    }

    /** Avanza al siguiente número y lo devuelve. */
    public long siguiente() {
        return ++ultimo;
    }

    public String getPrefijo() { return prefijo; }
    public long getUltimo() { return ultimo; }
}
