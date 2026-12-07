package co.edu.unipacifico.logistica.catalogo.servicio;

import co.edu.unipacifico.logistica.catalogo.dominio.Proveedor;
import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.repositorio.ProveedorRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProveedorRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ProveedorSolicitud;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de los proveedores:
 *  - el número de documento no se repite
 *  - un proveedor no se elimina: inventario guarda su id en cada entrada. Se desactiva.
 */
@Service
public class ProveedorService {

    private static final String DOCUMENTO_REPETIDO = "El número de documento ya está registrado";

    private final ProveedorRepository proveedores;

    public ProveedorService(ProveedorRepository proveedores) {
        this.proveedores = proveedores;
    }

    /** Lista proveedores. Si llegan ids, devuelve solo esos (aunque estén inactivos). */
    @Transactional(readOnly = true)
    public List<ProveedorRespuesta> listar(String filtro, boolean soloActivos, List<Long> ids) {
        List<Proveedor> lista = Normalizacion.hayIds(ids)
                ? proveedores.findByIdInOrderByRazonSocial(ids)
                : proveedores.buscar(Normalizacion.filtro(filtro), soloActivos);
        return lista.stream().map(ProveedorRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public ProveedorRespuesta obtener(Long id) {
        return ProveedorRespuesta.de(buscar(id));
    }

    @Transactional
    public ProveedorRespuesta crear(ProveedorSolicitud s) {
        String documento = s.numeroDocumento().trim();
        if (proveedores.existsByNumeroDocumentoIgnoreCase(documento)) {
            throw new RegistroDuplicadoException("numeroDocumento", DOCUMENTO_REPETIDO);
        }
        Proveedor nuevo = new Proveedor(s.tipoDocumento().trim().toUpperCase(Locale.ROOT), documento,
                s.razonSocial().trim(), Normalizacion.limpiar(s.contacto()), Normalizacion.limpiar(s.telefono()),
                correo(s.correo()), Normalizacion.limpiar(s.direccion()), Normalizacion.limpiar(s.ciudad()));
        return ProveedorRespuesta.de(proveedores.saveAndFlush(nuevo));
    }

    @Transactional
    public ProveedorRespuesta actualizar(Long id, ProveedorSolicitud s) {
        Proveedor proveedor = buscar(id);
        String documento = s.numeroDocumento().trim();
        if (proveedores.existsByNumeroDocumentoIgnoreCaseAndIdNot(documento, id)) {
            throw new RegistroDuplicadoException("numeroDocumento", DOCUMENTO_REPETIDO);
        }
        proveedor.actualizar(s.tipoDocumento().trim().toUpperCase(Locale.ROOT), documento,
                s.razonSocial().trim(), Normalizacion.limpiar(s.contacto()), Normalizacion.limpiar(s.telefono()),
                correo(s.correo()), Normalizacion.limpiar(s.direccion()), Normalizacion.limpiar(s.ciudad()));
        return ProveedorRespuesta.de(proveedores.saveAndFlush(proveedor));
    }

    /** Activar o desactivar. Repetir el mismo estado no cambia nada (la operación es idempotente). */
    @Transactional
    public ProveedorRespuesta cambiarEstado(Long id, boolean activo) {
        Proveedor proveedor = buscar(id);
        proveedor.cambiarEstado(activo);
        return ProveedorRespuesta.de(proveedores.saveAndFlush(proveedor));
    }

    private Proveedor buscar(Long id) {
        return proveedores.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El proveedor solicitado no existe"));
    }

    /** Los correos se guardan en minúsculas. */
    private static String correo(String correo) {
        String limpio = Normalizacion.limpiar(correo);
        return limpio == null ? null : limpio.toLowerCase(Locale.ROOT);
    }
}
