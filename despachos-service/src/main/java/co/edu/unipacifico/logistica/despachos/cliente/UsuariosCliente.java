package co.edu.unipacifico.logistica.despachos.cliente;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a usuarios-service (puerto 8091). Despachos no tiene tabla de usuarios: para asignar un transportador
 * le pregunta a ese servicio si el usuario existe, está habilitado y tiene el rol de transportador, y guarda su
 * login y su nombre para poder mostrarlos aunque usuarios no responda.
 */
@Component
public class UsuariosCliente {

    private static final String SERVICIO = "usuarios";
    private static final String MODULO = "usuarios y accesos";

    private final RestClient rest;

    public UsuariosCliente(@Qualifier("restUsuarios") RestClient rest) {
        this.rest = rest;
    }

    /** El transportador activo con ese id; vacío si no existe, está deshabilitado o no tiene ese rol (404). */
    public Optional<UsuarioTransportador> transportador(Long id) {
        return Llamadas.leerOpcional(SERVICIO, MODULO, () -> rest.get().uri("/api/usuarios/transportadores/{id}", id)
                .retrieve().body(UsuarioTransportador.class));
    }
}
