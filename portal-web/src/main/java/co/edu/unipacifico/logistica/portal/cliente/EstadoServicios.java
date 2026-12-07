package co.edu.unipacifico.logistica.portal.cliente;

import co.edu.unipacifico.logistica.portal.config.PropiedadesPortal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Component;

/**
 * Pregunta a cada microservicio si está vivo (GET /actuator/health) para mostrar el estado en el tablero.
 *
 * Es lo que permite ver la "caída parcial": si se detiene inventario-service, aquí aparece en rojo mientras
 * el resto sigue en verde. Las consultas son rápidas (1 segundo de máximo) y se guardan 3 segundos
 * para no sobrecargar a los servicios cuando varias personas abren el tablero a la vez.
 */
@Component
public class EstadoServicios {

    /** Estado de un servicio en un instante. */
    public record Estado(String nombre, String url, boolean arriba) {
    }

    private static final long VIGENCIA_MS = 3_000;

    private final Map<String, String> servicios = new LinkedHashMap<>();
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofMillis(800))
            .build();

    private volatile List<Estado> ultimo = List.of();
    private volatile long vigenteHasta = 0;

    public EstadoServicios(PropiedadesPortal propiedades) {
        servicios.put("usuarios", propiedades.usuariosUrl());
        servicios.put("catalogo", propiedades.catalogoUrl());
        servicios.put("inventario", propiedades.inventarioUrl());
        servicios.put("despachos", propiedades.despachosUrl());
    }

    /** Estado de los cuatro servicios (consulta en paralelo; el resultado vale 3 segundos). */
    public List<Estado> consultar() {
        long ahora = System.currentTimeMillis();
        if (ahora < vigenteHasta && !ultimo.isEmpty()) {
            return ultimo;
        }
        List<CompletableFuture<Estado>> consultas = servicios.entrySet().stream()
                .map(e -> CompletableFuture.supplyAsync(() -> new Estado(e.getKey(), e.getValue(), responde(e.getValue()))))
                .toList();
        ultimo = consultas.stream().map(CompletableFuture::join).toList();
        vigenteHasta = System.currentTimeMillis() + VIGENCIA_MS;
        return ultimo;
    }

    private boolean responde(String urlBase) {
        try {
            HttpRequest peticion = HttpRequest.newBuilder(URI.create(urlBase + "/actuator/health"))
                    .timeout(Duration.ofSeconds(1)).GET().build();
            HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            return respuesta.statusCode() == 200 && respuesta.body().contains("\"UP\"");
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        catch (Exception e) {
            return false;
        }
    }
}
