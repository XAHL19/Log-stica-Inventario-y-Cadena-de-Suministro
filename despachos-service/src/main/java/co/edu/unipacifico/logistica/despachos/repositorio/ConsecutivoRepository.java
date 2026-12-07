package co.edu.unipacifico.logistica.despachos.repositorio;

import co.edu.unipacifico.logistica.despachos.dominio.Consecutivo;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Contador del número de despacho (DSP-00001...). La fila del prefijo se bloquea mientras se toma el siguiente
 * número: dos personas nunca obtienen el mismo.
 */
public interface ConsecutivoRepository extends JpaRepository<Consecutivo, String> {

    /** Trae el contador bloqueado hasta que termine la transacción: dos usuarios nunca obtienen el mismo número. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Consecutivo c where c.prefijo = :prefijo")
    Optional<Consecutivo> bloquear(@Param("prefijo") String prefijo);
}
