package co.edu.unipacifico.logistica.portal.cliente;

import co.edu.unipacifico.logistica.portal.dto.BodegaDto;
import co.edu.unipacifico.logistica.portal.dto.EntradaDto;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.MovimientoDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenStockDto;
import co.edu.unipacifico.logistica.portal.dto.SalidaDto;
import co.edu.unipacifico.logistica.portal.dto.SerieMensualDto;
import co.edu.unipacifico.logistica.portal.dto.TransferenciaDto;
import co.edu.unipacifico.logistica.portal.formulario.BodegaForm;
import co.edu.unipacifico.logistica.portal.formulario.EntradaForm;
import co.edu.unipacifico.logistica.portal.formulario.SalidaForm;
import co.edu.unipacifico.logistica.portal.formulario.TransferenciaForm;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a inventario-service (puerto 8093): bodegas, entradas, salidas, transferencias, existencias,
 * kardex y reportes. El contrato completo está en los controladores de ese servicio (carpeta web/).
 *
 * Los documentos (entradas, salidas, transferencias) no se editan ni se borran: se registran y, si hubo un error,
 * se anulan (entradas y salidas). Las bodegas se activan y desactivan.
 *
 * Estas llamadas NO se reintentan solas. Si una escritura se queda sin respuesta, el controlador le explica al
 * usuario que el documento pudo haberse registrado (ver ServicioNoDisponibleException#respuestaPerdida).
 */
@Component
public class InventarioCliente extends ClienteBase {

    public InventarioCliente(@Qualifier("restInventario") RestClient rest) {
        super(rest, "inventario");
    }

    // ------------------------------------------------------------------ bodegas

    /** @param soloActivas true oculta las bodegas desactivadas */
    public List<BodegaDto> bodegas(String filtro, boolean soloActivas) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("filtro", filtro);
        consulta.put("soloActivas", soloActivas);
        return obtener("/api/bodegas", consulta, new ParameterizedTypeReference<List<BodegaDto>>() { });
    }

    public BodegaDto bodega(long id) {
        return obtener("/api/bodegas/{id}", BodegaDto.class, id);
    }

    public BodegaDto crearBodega(BodegaForm formulario) {
        return enviar(HttpMethod.POST, "/api/bodegas", formulario, BodegaDto.class);
    }

    public BodegaDto actualizarBodega(long id, BodegaForm formulario) {
        return enviar(HttpMethod.PUT, "/api/bodegas/{id}", formulario, BodegaDto.class, id);
    }

    /** Desactivar falla con 422 si la bodega todavía guarda mercancía. */
    public BodegaDto estadoBodega(long id, boolean activo) {
        return enviar(HttpMethod.PATCH, "/api/bodegas/{id}/estado", Map.of("activo", activo), BodegaDto.class, id);
    }

    // ------------------------------------------------------------------ entradas

    /** Las últimas entradas, sin líneas. */
    public List<EntradaDto> entradas() {
        return obtener("/api/entradas", new ParameterizedTypeReference<List<EntradaDto>>() { });
    }

    public EntradaDto entrada(long id) {
        return obtener("/api/entradas/{id}", EntradaDto.class, id);
    }

    public EntradaDto registrarEntrada(EntradaForm formulario) {
        return enviar(HttpMethod.POST, "/api/entradas", formulario, EntradaDto.class);
    }

    public EntradaDto anularEntrada(long id) {
        return enviar(HttpMethod.POST, "/api/entradas/{id}/anulacion", null, EntradaDto.class, id);
    }

    // ------------------------------------------------------------------ salidas

    public List<SalidaDto> salidas() {
        return obtener("/api/salidas", new ParameterizedTypeReference<List<SalidaDto>>() { });
    }

    public SalidaDto salida(long id) {
        return obtener("/api/salidas/{id}", SalidaDto.class, id);
    }

    public SalidaDto registrarSalida(SalidaForm formulario) {
        return enviar(HttpMethod.POST, "/api/salidas", formulario, SalidaDto.class);
    }

    public SalidaDto anularSalida(long id) {
        return enviar(HttpMethod.POST, "/api/salidas/{id}/anulacion", null, SalidaDto.class, id);
    }

    // ------------------------------------------------------------------ transferencias

    public List<TransferenciaDto> transferencias() {
        return obtener("/api/transferencias", new ParameterizedTypeReference<List<TransferenciaDto>>() { });
    }

    public TransferenciaDto transferencia(long id) {
        return obtener("/api/transferencias/{id}", TransferenciaDto.class, id);
    }

    public TransferenciaDto registrarTransferencia(TransferenciaForm formulario) {
        return enviar(HttpMethod.POST, "/api/transferencias", formulario, TransferenciaDto.class);
    }

    // ------------------------------------------------------------------ existencias

    /** Stock por producto y bodega. Los dos filtros son opcionales. */
    public List<ExistenciaDto> existencias(Long bodegaId, Long productoId) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("bodegaId", bodegaId);
        consulta.put("productoId", productoId);
        return obtener("/api/existencias", consulta, new ParameterizedTypeReference<List<ExistenciaDto>>() { });
    }

    /** Stock total de cada producto frente a su mínimo y máximo. Necesita el catálogo: puede fallar con 503. */
    public List<ResumenStockDto> resumen() {
        return obtener("/api/existencias/resumen", new ParameterizedTypeReference<List<ResumenStockDto>>() { });
    }

    /** Solo los productos por debajo de su mínimo. */
    public List<ResumenStockDto> alertas() {
        return obtener("/api/existencias/alertas", new ParameterizedTypeReference<List<ResumenStockDto>>() { });
    }

    // ------------------------------------------------------------------ kardex

    /** Movimientos más recientes primero; todos los filtros son opcionales y las fechas son inclusivas. */
    public List<MovimientoDto> movimientos(Long productoId, Long bodegaId, String tipo, String concepto,
                                           LocalDate desde, LocalDate hasta, Integer limite) {
        return obtener("/api/movimientos", filtrosDeMovimientos(productoId, bodegaId, tipo, concepto, desde, hasta, limite),
                new ParameterizedTypeReference<List<MovimientoDto>>() { });
    }

    /** Unidades que entraron y salieron en cada uno de los últimos meses (para la gráfica del tablero). */
    public List<SerieMensualDto> mensual(int meses) {
        return obtener("/api/movimientos/mensual", Map.of("meses", meses),
                new ParameterizedTypeReference<List<SerieMensualDto>>() { });
    }

    // ------------------------------------------------------------------ reportes (CSV)

    public byte[] inventarioCsv(Long bodegaId, Long productoId) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("bodegaId", bodegaId);
        consulta.put("productoId", productoId);
        return obtenerBytes("/api/reportes/inventario.csv", consulta);
    }

    public byte[] movimientosCsv(Long productoId, Long bodegaId, String tipo, String concepto,
                                 LocalDate desde, LocalDate hasta) {
        return obtenerBytes("/api/reportes/movimientos.csv",
                filtrosDeMovimientos(productoId, bodegaId, tipo, concepto, desde, hasta, null));
    }

    private static Map<String, Object> filtrosDeMovimientos(Long productoId, Long bodegaId, String tipo, String concepto,
                                                            LocalDate desde, LocalDate hasta, Integer limite) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("productoId", productoId);
        consulta.put("bodegaId", bodegaId);
        consulta.put("tipo", tipo);
        consulta.put("concepto", concepto);
        consulta.put("desde", desde);
        consulta.put("hasta", hasta);
        consulta.put("limite", limite);
        return consulta;
    }
}
