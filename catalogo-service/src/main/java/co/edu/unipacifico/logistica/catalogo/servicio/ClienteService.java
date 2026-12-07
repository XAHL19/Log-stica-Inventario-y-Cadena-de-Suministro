package co.edu.unipacifico.logistica.catalogo.servicio;

import co.edu.unipacifico.logistica.catalogo.dominio.Cliente;
import co.edu.unipacifico.logistica.catalogo.excepcion.RecursoNoEncontradoException;
import co.edu.unipacifico.logistica.catalogo.excepcion.RegistroDuplicadoException;
import co.edu.unipacifico.logistica.catalogo.repositorio.ClienteRepository;
import co.edu.unipacifico.logistica.catalogo.web.dto.ClienteRespuesta;
import co.edu.unipacifico.logistica.catalogo.web.dto.ClienteSolicitud;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de los clientes:
 *  - el número de documento no se repite
 *  - un cliente no se elimina: despachos guarda su id en cada orden. Se desactiva.
 */
@Service
public class ClienteService {

    private static final String DOCUMENTO_REPETIDO = "El número de documento ya está registrado";

    private final ClienteRepository clientes;

    public ClienteService(ClienteRepository clientes) {
        this.clientes = clientes;
    }

    /** Lista clientes. Si llegan ids, devuelve solo esos (aunque estén inactivos). */
    @Transactional(readOnly = true)
    public List<ClienteRespuesta> listar(String filtro, boolean soloActivos, List<Long> ids) {
        List<Cliente> lista = Normalizacion.hayIds(ids)
                ? clientes.findByIdInOrderByNombres(ids)
                : clientes.buscar(Normalizacion.filtro(filtro), soloActivos);
        return lista.stream().map(ClienteRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public ClienteRespuesta obtener(Long id) {
        return ClienteRespuesta.de(buscar(id));
    }

    @Transactional
    public ClienteRespuesta crear(ClienteSolicitud s) {
        String documento = s.numeroDocumento().trim();
        if (clientes.existsByNumeroDocumentoIgnoreCase(documento)) {
            throw new RegistroDuplicadoException("numeroDocumento", DOCUMENTO_REPETIDO);
        }
        Cliente nuevo = new Cliente(s.tipoDocumento().trim().toUpperCase(Locale.ROOT), documento,
                s.nombres().trim(), Normalizacion.limpiar(s.telefono()), correo(s.correo()),
                Normalizacion.limpiar(s.direccion()), Normalizacion.limpiar(s.ciudad()));
        return ClienteRespuesta.de(clientes.saveAndFlush(nuevo));
    }

    @Transactional
    public ClienteRespuesta actualizar(Long id, ClienteSolicitud s) {
        Cliente cliente = buscar(id);
        String documento = s.numeroDocumento().trim();
        if (clientes.existsByNumeroDocumentoIgnoreCaseAndIdNot(documento, id)) {
            throw new RegistroDuplicadoException("numeroDocumento", DOCUMENTO_REPETIDO);
        }
        cliente.actualizar(s.tipoDocumento().trim().toUpperCase(Locale.ROOT), documento,
                s.nombres().trim(), Normalizacion.limpiar(s.telefono()), correo(s.correo()),
                Normalizacion.limpiar(s.direccion()), Normalizacion.limpiar(s.ciudad()));
        return ClienteRespuesta.de(clientes.saveAndFlush(cliente));
    }

    /** Activar o desactivar. Repetir el mismo estado no cambia nada (la operación es idempotente). */
    @Transactional
    public ClienteRespuesta cambiarEstado(Long id, boolean activo) {
        Cliente cliente = buscar(id);
        cliente.cambiarEstado(activo);
        return ClienteRespuesta.de(clientes.saveAndFlush(cliente));
    }

    private Cliente buscar(Long id) {
        return clientes.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El cliente solicitado no existe"));
    }

    /** Los correos se guardan en minúsculas. */
    private static String correo(String correo) {
        String limpio = Normalizacion.limpiar(correo);
        return limpio == null ? null : limpio.toLowerCase(Locale.ROOT);
    }
}
