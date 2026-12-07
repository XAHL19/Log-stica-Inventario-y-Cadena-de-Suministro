package co.edu.unipacifico.logistica.despachos.cliente;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a catalogo-service (puerto 8092). Despachos no tiene tablas de clientes ni de productos: cuando va a
 * crear un despacho le pregunta al catálogo si existen y están activos, y guarda una copia del nombre.
 */
@Component
public class CatalogoCliente {

    private static final String SERVICIO = "catalogo";
    private static final String MODULO = "catálogo";

    private final RestClient rest;

    public CatalogoCliente(@Qualifier("restCatalogo") RestClient rest) {
        this.rest = rest;
    }

    /** Varios productos de una sola vez (GET /api/productos?ids=1,2,3), indexados por id. Incluye los inactivos. */
    public Map<Long, ProductoCatalogo> productos(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        String lista = ids.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        List<ProductoCatalogo> encontrados = Llamadas.leer(SERVICIO, MODULO, () -> rest.get()
                .uri("/api/productos?ids={ids}", lista)
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProductoCatalogo>>() { }));
        Map<Long, ProductoCatalogo> porId = new LinkedHashMap<>();
        if (encontrados != null) {
            encontrados.forEach(p -> porId.put(p.id(), p));
        }
        return porId;
    }

    public Optional<ClienteCatalogo> cliente(Long id) {
        return Llamadas.leerOpcional(SERVICIO, MODULO, () -> rest.get().uri("/api/clientes/{id}", id)
                .retrieve().body(ClienteCatalogo.class));
    }
}
