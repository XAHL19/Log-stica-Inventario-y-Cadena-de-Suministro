package co.edu.unipacifico.logistica.portal;

import co.edu.unipacifico.logistica.portal.dto.DespachoDto;
import co.edu.unipacifico.logistica.portal.dto.DespachoResumenDto;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.ProductoDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenDespachosDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenStockDto;
import co.edu.unipacifico.logistica.portal.dto.UsuarioAdmin;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Fabricas de objetos para las pruebas del portal. Cada una arma un dato con lo mínimo necesario, así una prueba
 * muestra solo lo que le importa (por ejemplo, la cantidad de una existencia) y no un constructor de veinte campos.
 */
public final class DatosDePrueba {

    private DatosDePrueba() {
    }

    public static ProductoDto producto(long id, String codigo, String nombre) {
        return new ProductoDto(id, codigo, nombre, null, 1L, "Alimentos", "UND", new BigDecimal("1800"),
                new BigDecimal("2500"), 10, 100, true, LocalDateTime.now(), LocalDateTime.now());
    }

    public static ExistenciaDto existencia(long productoId, long bodegaId, int cantidad) {
        return new ExistenciaDto(productoId * 100 + bodegaId, productoId, "P-" + productoId, "Producto " + productoId, "UND",
                bodegaId, "B-" + bodegaId, "Bodega " + bodegaId, cantidad, new BigDecimal("1000"),
                new BigDecimal("1000").multiply(BigDecimal.valueOf(cantidad)), LocalDateTime.now());
    }

    /** Stock total de un producto frente a su mínimo y máximo; el nivel se deduce igual que lo hace el servicio. */
    public static ResumenStockDto resumenDeStock(long productoId, String nombre, int total, int minimo, int maximo) {
        String nivel = total < minimo ? "BAJO" : (total > maximo ? "EXCESO" : "NORMAL");
        return new ResumenStockDto(productoId, "P-" + productoId, nombre, "UND", total, minimo, maximo, nivel,
                Math.max(0, maximo - total));
    }

    public static ResumenDespachosDto resumenDeDespachos(long pendientes, long enRuta, long entregados, long devueltos,
                                                         long cancelados, long porConfirmar) {
        return new ResumenDespachosDto(pendientes + enRuta + entregados + devueltos + cancelados,
                pendientes, enRuta, entregados, devueltos, cancelados, porConfirmar);
    }

    public static DespachoResumenDto despachoEnLista(long id, String estado, String pendienteConfirmar) {
        return new DespachoResumenDto(id, String.format("DSP-%05d", id), LocalDate.now(), "Supermercado La Bahía",
                "Bodega Puerto", "Tomás Transportador", estado, etiquetaDe(estado), pendienteConfirmar,
                new BigDecimal("59500"), LocalDateTime.now());
    }

    /** Un despacho completo, sin productos ni historial: sirve para los mensajes que arma el controlador. */
    public static DespachoDto despacho(long id, String estado) {
        return new DespachoDto(id, String.format("DSP-%05d", id), LocalDate.now(), 1L, "Supermercado La Bahía", 1L,
                "Bodega Puerto", "Calle 1 # 2-3", 4L, "transportador", "Tomás Transportador", "ABC123", null, null,
                estado, etiquetaDe(estado), null, null, new BigDecimal("50000"), new BigDecimal("9500"),
                new BigDecimal("59500"), "coordinador", LocalDateTime.now(), null, null, List.of(), List.of());
    }

    public static UsuarioAdmin usuario(long id, String login, boolean activo, boolean bloqueada) {
        return new UsuarioAdmin(id, login, login, login + "@ejemplo.test", activo, List.of("ROLE_AUXILIAR_BODEGA"), null, bloqueada);
    }

    private static String etiquetaDe(String estado) {
        return switch (estado) {
            case "PENDIENTE" -> "Pendiente";
            case "EN_RUTA" -> "En ruta";
            case "ENTREGADO" -> "Entregado";
            case "DEVUELTO" -> "Devuelto";
            case "CANCELADO" -> "Cancelado";
            default -> estado;
        };
    }
}
