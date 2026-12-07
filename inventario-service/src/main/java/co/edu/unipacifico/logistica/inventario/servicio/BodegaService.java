package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.dominio.Bodega;
import co.edu.unipacifico.logistica.inventario.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.inventario.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.inventario.excepcion.ReglaNegocioException;
import co.edu.unipacifico.logistica.inventario.repositorio.BodegaRepository;
import co.edu.unipacifico.logistica.inventario.repositorio.ExistenciaRepository;
import co.edu.unipacifico.logistica.inventario.web.dto.BodegaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.BodegaSolicitud;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de las bodegas:
 *  - el código no se repite (se guarda en mayúsculas)
 *  - una bodega no se elimina: las entradas, salidas y el kardex la mencionan. Se desactiva.
 *  - una bodega con mercancía no se puede desactivar: primero hay que trasladarla o sacarla.
 */
@Service
public class BodegaService {

    private static final String CODIGO_REPETIDO = "Ya existe una bodega con ese código";

    private final BodegaRepository bodegas;
    private final ExistenciaRepository existencias;

    public BodegaService(BodegaRepository bodegas, ExistenciaRepository existencias) {
        this.bodegas = bodegas;
        this.existencias = existencias;
    }

    /** Lista bodegas. Si llegan ids, devuelve solo esas (aunque estén inactivas). */
    @Transactional(readOnly = true)
    public List<BodegaRespuesta> listar(String filtro, boolean soloActivas, List<Long> ids) {
        List<Bodega> lista = Normalizacion.hayIds(ids)
                ? bodegas.findByIdInOrderByNombre(ids)
                : bodegas.buscar(Normalizacion.filtro(filtro), soloActivas);
        Map<Long, Long> unidades = unidadesPorBodega();
        return lista.stream().map(b -> BodegaRespuesta.de(b, unidades.getOrDefault(b.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public BodegaRespuesta obtener(Long id) {
        Bodega bodega = buscar(id);
        return BodegaRespuesta.de(bodega, existencias.totalEnBodega(id));
    }

    @Transactional
    public BodegaRespuesta crear(BodegaSolicitud s) {
        String codigo = codigo(s);
        if (bodegas.existsByCodigoIgnoreCase(codigo)) {
            throw new RegistroDuplicadoException("codigo", CODIGO_REPETIDO);
        }
        Bodega nueva = new Bodega(codigo, s.nombre().trim(), s.ciudad().trim(), Normalizacion.limpiar(s.direccion()),
                Normalizacion.limpiar(s.responsable()), Normalizacion.limpiar(s.telefono()));
        return BodegaRespuesta.de(bodegas.saveAndFlush(nueva), 0);
    }

    @Transactional
    public BodegaRespuesta actualizar(Long id, BodegaSolicitud s) {
        Bodega bodega = buscar(id);
        String codigo = codigo(s);
        if (bodegas.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
            throw new RegistroDuplicadoException("codigo", CODIGO_REPETIDO);
        }
        bodega.modificar(codigo, s.nombre().trim(), s.ciudad().trim(), Normalizacion.limpiar(s.direccion()),
                Normalizacion.limpiar(s.responsable()), Normalizacion.limpiar(s.telefono()));
        return BodegaRespuesta.de(bodegas.saveAndFlush(bodega), existencias.totalEnBodega(id));
    }

    /** Activar o desactivar. Repetir el mismo estado no cambia nada (la operación es idempotente). */
    @Transactional
    public BodegaRespuesta cambiarEstado(Long id, boolean activo) {
        Bodega bodega = buscar(id);
        long unidades = existencias.totalEnBodega(id);
        if (!activo && unidades > 0) {
            throw new ReglaNegocioException(String.format(
                    "No se puede desactivar la bodega %s: todavía guarda %d unidades. "
                            + "Trasládelas a otra bodega o regístrelas como salida primero.",
                    bodega.getNombre(), unidades));
        }
        bodega.cambiarEstado(activo);
        return BodegaRespuesta.de(bodegas.saveAndFlush(bodega), unidades);
    }

    private Bodega buscar(Long id) {
        return bodegas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La bodega solicitada no existe"));
    }

    private Map<Long, Long> unidadesPorBodega() {
        Map<Long, Long> unidades = new HashMap<>();
        for (Object[] fila : existencias.totalesPorBodega()) {
            unidades.put((Long) fila[0], ((Number) fila[1]).longValue());
        }
        return unidades;
    }

    private static String codigo(BodegaSolicitud s) {
        return s.codigo().trim().toUpperCase(Locale.ROOT);
    }
}
