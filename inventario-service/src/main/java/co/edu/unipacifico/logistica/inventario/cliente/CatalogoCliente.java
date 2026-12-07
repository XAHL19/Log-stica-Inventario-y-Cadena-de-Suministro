package co.edu.unipacifico.logistica.inventario.cliente;

import co.edu.unipacifico.logistica.inventario.excepcion.ServicioNoDisponibleException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Llamadas a catalogo-service (puerto 8092). Inventario no tiene sus propias tablas de productos, proveedores
 * ni clientes: cuando va a registrar un documento le pregunta al catálogo si existen y están activos.
 *
 * Qué pasa cuando el catálogo falla:
 *   - no responde, se agota el tiempo o contesta con error 5xx   -> ServicioNoDisponibleException (HTTP 503)
 *   - responde 404 (el registro no existe)                       -> el resultado viene vacío
 *
 * Aquí NO se reintenta nada. Estas llamadas solo LEEN, así que reintentar sería seguro, pero se deja la decisión
 * al usuario: un mensaje claro ("el catálogo no responde, intente en un momento") es mejor que esperar más.
 */
@Component
public class CatalogoCliente {

    private static final String SERVICIO = "catalogo";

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
        List<ProductoCatalogo> encontrados = llamar(() -> rest.get()
                .uri("/api/productos?ids={ids}", lista)
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProductoCatalogo>>() { }));
        Map<Long, ProductoCatalogo> porId = new LinkedHashMap<>();
        if (encontrados != null) {
            encontrados.forEach(p -> porId.put(p.id(), p));
        }
        return porId;
    }

    /** Todos los productos activos, con su stock mínimo y máximo (base de las alertas de reposición). */
    public List<ProductoCatalogo> productosActivos() {
        List<ProductoCatalogo> lista = llamar(() -> rest.get()
                .uri("/api/productos?soloActivos=true")
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProductoCatalogo>>() { }));
        return lista == null ? List.of() : lista;
    }

    public Optional<ProveedorCatalogo> proveedor(Long id) {
        return Optional.ofNullable(llamarOpcional(() -> rest.get().uri("/api/proveedores/{id}", id)
                .retrieve().body(ProveedorCatalogo.class)));
    }

    public Optional<ClienteCatalogo> cliente(Long id) {
        return Optional.ofNullable(llamarOpcional(() -> rest.get().uri("/api/clientes/{id}", id)
                .retrieve().body(ClienteCatalogo.class)));
    }

    // ------------------------------------------------------------------ manejo común de fallos

    /** Una llamada que debe tener respuesta; cualquier fallo es "servicio no disponible". */
    private <T> T llamar(Supplier<T> llamada) {
        try {
            return llamada.get();
        }
        catch (RestClientResponseException e) {
            throw noDisponible(e);
        }
        catch (RestClientException e) {
            throw noDisponible(e);   // conexión rechazada o tiempo de espera agotado
        }
    }

    /** Una llamada por id: el 404 significa "no existe" y no es un fallo del servicio. */
    private <T> T llamarOpcional(Supplier<T> llamada) {
        try {
            return llamada.get();
        }
        catch (HttpClientErrorException.NotFound e) {
            return null;
        }
        catch (RestClientException e) {
            throw noDisponible(e);
        }
    }

    private static ServicioNoDisponibleException noDisponible(RestClientException causa) {
        return new ServicioNoDisponibleException(SERVICIO,
                "El módulo de catálogo no responde en este momento. No se registró nada: intente de nuevo en unos instantes.",
                causa);
    }
}
