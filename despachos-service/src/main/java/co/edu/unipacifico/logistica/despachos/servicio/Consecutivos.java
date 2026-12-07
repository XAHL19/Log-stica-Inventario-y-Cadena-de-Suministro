package co.edu.unipacifico.logistica.despachos.servicio;

import co.edu.unipacifico.logistica.despachos.dominio.Consecutivo;
import co.edu.unipacifico.logistica.despachos.repositorio.ConsecutivoRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reparte los números de los despachos (DSP-00001, DSP-00002...).
 *
 * El contador vive en la base de datos y su fila se BLOQUEA mientras dura la transacción del despacho. Por eso:
 *   - dos usuarios que crean a la vez nunca reciben el mismo número;
 *   - si la creación falla, la transacción se deshace y el número no se gasta.
 */
@Component
class Consecutivos {

    private final ConsecutivoRepository consecutivos;

    Consecutivos(ConsecutivoRepository consecutivos) {
        this.consecutivos = consecutivos;
    }

    /** Siguiente número del prefijo dado, por ejemplo "DSP-00004". Debe llamarse dentro de la transacción del despacho. */
    @Transactional(propagation = Propagation.MANDATORY)
    String siguiente(String prefijo) {
        Consecutivo contador = consecutivos.bloquear(prefijo)
                .orElseGet(() -> consecutivos.saveAndFlush(new Consecutivo(prefijo)));
        return String.format("%s-%05d", prefijo, contador.siguiente());
    }
}
