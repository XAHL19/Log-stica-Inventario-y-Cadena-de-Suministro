package co.edu.unipacifico.logistica.inventario.repositorio;

import co.edu.unipacifico.logistica.inventario.dominio.Consecutivo;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Contadores de los números de documento (ENT-00001, SAL-00001, TRF-00001...). Cada prefijo tiene una fila que se
 * bloquea mientras se toma el siguiente número.
 */
public interface ConsecutivoRepository extends JpaRepository<Consecutivo, String> {

    /** Trae el contador bloqueado hasta que termine la transacción: dos usuarios nunca obtienen el mismo número. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Consecutivo c where c.prefijo = :prefijo")
    Optional<Consecutivo> bloquear(@Param("prefijo") String prefijo);
}
