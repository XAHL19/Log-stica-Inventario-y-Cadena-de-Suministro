package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.dominio.Consecutivo;
import co.edu.unipacifico.logistica.inventario.repositorio.ConsecutivoRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reparte los números de los documentos (ENT-00001, SAL-00001, TRF-00001).
 *
 * El contador vive en la base de datos y su fila se BLOQUEA mientras dura la transacción del documento. Por eso:
 *   - dos usuarios que registran a la vez nunca reciben el mismo número;
 *   - si el documento falla (por ejemplo, no había stock), la transacción se deshace y el número no se gasta.
 */
@Component
class Consecutivos {

    private final ConsecutivoRepository consecutivos;

    Consecutivos(ConsecutivoRepository consecutivos) {
        this.consecutivos = consecutivos;
    }

    /** Siguiente número del prefijo dado, por ejemplo "ENT-00004". Debe llamarse dentro de la transacción del documento. */
    @Transactional(propagation = Propagation.MANDATORY)
    String siguiente(String prefijo) {
        Consecutivo contador = consecutivos.bloquear(prefijo)
                .orElseGet(() -> consecutivos.saveAndFlush(new Consecutivo(prefijo)));
        return String.format("%s-%05d", prefijo, contador.siguiente());
    }
}
