package co.edu.unipacifico.logistica.portal.web;

import co.edu.unipacifico.logistica.portal.cliente.ApiException;
import co.edu.unipacifico.logistica.portal.cliente.CatalogoCliente;
import co.edu.unipacifico.logistica.portal.cliente.DespachosCliente;
import co.edu.unipacifico.logistica.portal.cliente.InventarioCliente;
import co.edu.unipacifico.logistica.portal.cliente.ServicioNoDisponibleException;
import co.edu.unipacifico.logistica.portal.cliente.UsuariosCliente;
import co.edu.unipacifico.logistica.portal.dto.DespachoResumenDto;
import co.edu.unipacifico.logistica.portal.dto.ExistenciaDto;
import co.edu.unipacifico.logistica.portal.dto.ProductoDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenDespachosDto;
import co.edu.unipacifico.logistica.portal.dto.ResumenStockDto;
import co.edu.unipacifico.logistica.portal.dto.SerieMensualDto;
import co.edu.unipacifico.logistica.portal.dto.UsuarioAdmin;
import co.edu.unipacifico.logistica.portal.seguridad.Permisos;
import co.edu.unipacifico.logistica.portal.seguridad.UsuarioPortal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tablero principal, adaptado al rol de quien lo abre:
 *
 *   - Administrador, coordinador y auxiliar de bodega: el pulso de la operación (catálogo, inventario y despachos).
 *   - Transportador: solo sus propios despachos.
 *   - Cuenta sin rol todavía: un aviso para pedir que se lo asignen.
 *
 * Cada bloque depende de un módulo distinto (catálogo, inventario, despachos, usuarios). Si uno no responde, solo ese
 * bloque muestra un aviso y el resto del tablero sigue funcionando: degradación parcial en lugar de una página de error.
 * Además, cuando un módulo falla una vez durante la carga, los demás bloques que lo necesitan ni lo intentan: así un
 * módulo lento no multiplica la espera (ver {@link Modulos}).
 */
@Controller
public class PrincipalController {

    private static final Logger log = LoggerFactory.getLogger(PrincipalController.class);

    /** Nombres de los módulos; sirven para recordar cuál falló y para el registro de eventos. */
    private static final String CATALOGO = "catálogo";
    private static final String INVENTARIO = "inventario";
    private static final String DESPACHOS = "despachos";
    private static final String USUARIOS = "usuarios";

    /** Cuántos meses abarca la gráfica de movimientos. */
    private static final int MESES_DEL_GRAFICO = 6;
    /** Cuántos despachos activos y cuántos productos por reponer se listan en el tablero. */
    private static final int FILAS_EN_EL_TABLERO = 5;

    /** Convierte los datos de la gráfica al JSON que lee js/grafico.js. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * Una cifra clave del tablero.
     *
     * @param titulo    nombre de la cifra
     * @param valor     número a mostrar; null si el módulo que lo calcula no respondió
     * @param sufijo    texto pegado al número (por ejemplo "/5"); puede ser null
     * @param icono     nombre del ícono del sprite, sin el prefijo "i-" (por ejemplo "caja")
     * @param color     "", "verde", "rojo" o "ambar": color del cuadro del ícono
     * @param pie       texto pequeño bajo la cifra
     * @param delta     etiqueta destacada junto al pie (por ejemplo "al día"); puede ser null
     * @param tipoDelta "", "ok", "mal", "aviso" o "neutro": color de la etiqueta
     * @param enlace    página con el detalle; puede ser null
     */
    public record Kpi(String titulo, Long valor, String sufijo, String icono, String color,
                      String pie, String delta, String tipoDelta, String enlace) {
    }

    /** Un acceso rápido a una pantalla. */
    public record Acceso(String titulo, String detalle, String icono, String color, String enlace) {
    }

    /** Una serie de la gráfica: "barra", "area" o "linea" (los tipos que dibuja js/grafico.js). */
    public record SerieGrafico(String nombre, String tipo, List<Long> valores) {
    }

    /** Todo lo que necesita js/grafico.js para dibujar la gráfica. */
    public record DatosGrafico(List<String> etiquetas, String tituloEje, String vacio, List<SerieGrafico> series) {
    }

    private final UsuariosCliente usuarios;
    private final CatalogoCliente catalogo;
    private final InventarioCliente inventario;
    private final DespachosCliente despachos;

    public PrincipalController(UsuariosCliente usuarios, CatalogoCliente catalogo,
                               InventarioCliente inventario, DespachosCliente despachos) {
        this.usuarios = usuarios;
        this.catalogo = catalogo;
        this.inventario = inventario;
        this.despachos = despachos;
    }

    @GetMapping("/principal")
    public String principal(@AuthenticationPrincipal UsuarioPortal usuario, Authentication auth, Model model) {
        Permisos permisos = Permisos.de(auth);
        Modulos modulos = new Modulos();

        // Valores por omisión: así la plantilla nunca recibe listas inexistentes.
        model.addAttribute("kpis", List.<Kpi>of());
        model.addAttribute("accesos", List.<Acceso>of());

        if (permisos.isSoloTransportador()) {
            armarTableroDeTransportador(model, modulos);
        }
        else if (permisos.isBodega()) {
            armarTableroDeOperacion(permisos, model, modulos);
        }
        // Sin rol: la página solo muestra el aviso para que le asignen uno.

        model.addAttribute("ultimoAcceso", usuario == null ? null : usuario.ultimoAcceso());
        return "principal";
    }

    // ------------------------------------------------------------------------------------------------------------
    // Administrador, coordinador y auxiliar de bodega
    // ------------------------------------------------------------------------------------------------------------

    private void armarTableroDeOperacion(Permisos permisos, Model model, Modulos modulos) {
        // Cada consulta se hace una sola vez y alimenta varios bloques (las cifras, la lista y la gráfica).
        List<ProductoDto> productos = consultar(modulos, CATALOGO, () -> catalogo.productos(null, null, true));
        List<ExistenciaDto> existencias = consultar(modulos, INVENTARIO, () -> inventario.existencias(null, null));
        List<ResumenStockDto> alertas = consultar(modulos, INVENTARIO, inventario::alertas);
        ResumenDespachosDto resumen = consultar(modulos, DESPACHOS, despachos::resumen);

        List<Kpi> kpis = new ArrayList<>();
        kpis.add(cifraProductos(productos));
        kpis.add(cifraUnidades(existencias));
        kpis.add(cifraPorReponer(alertas));
        kpis.add(cifraEnRuta(resumen));
        model.addAttribute("kpis", kpis);

        agregarGrafica(model, modulos);
        agregarProductosPorReponer(model, alertas);
        agregarDespachosActivos(model, modulos);

        List<Acceso> accesos = new ArrayList<>();
        if (permisos.isGestionDespachos()) {
            accesos.add(new Acceso("Nuevo despacho", "Preparar el envío de un pedido", "camion", "", "/despachos/crear"));
        }
        accesos.add(new Acceso("Registrar entrada", "Mercancía que llega de un proveedor", "entrada", "verde", "/entradas/crear"));
        accesos.add(new Acceso("Registrar salida", "Venta o consumo de mercancía", "salida", "ambar", "/salidas/crear"));
        accesos.add(new Acceso("Transferir stock", "Mover unidades entre bodegas", "transferencia", "", "/transferencias/crear"));
        accesos.add(new Acceso("Inventario", "Cuánto hay y en qué bodega", "capas", "", "/existencias/"));
        if (!permisos.isGestionDespachos()) {
            accesos.add(new Acceso("Despachos", "Sacar de bodega los pedidos pendientes", "camion", "", "/despachos/"));
        }
        if (permisos.isAdmin()) {
            accesos.add(accesoDeUsuarios(model, modulos));
        }
        model.addAttribute("accesos", accesos);
    }

    private static Kpi cifraProductos(List<ProductoDto> productos) {
        if (productos == null) {
            return cifraNoDisponible("Productos activos", "caja");
        }
        return new Kpi("Productos activos", (long) productos.size(), null, "caja", "",
                "en el catálogo", null, null, "/productos/");
    }

    private static Kpi cifraUnidades(List<ExistenciaDto> existencias) {
        if (existencias == null) {
            return cifraNoDisponible("Unidades en bodega", "capas");
        }
        long unidades = existencias.stream().mapToLong(ExistenciaDto::cantidad).sum();
        long bodegas = existencias.stream().filter(e -> e.cantidad() > 0).map(ExistenciaDto::bodegaId).distinct().count();
        String pie = bodegas == 0 ? "sin existencias registradas"
                : "repartidas en " + bodegas + (bodegas == 1 ? " bodega" : " bodegas");
        return new Kpi("Unidades en bodega", unidades, null, "capas", "", pie, null, null, "/existencias/");
    }

    private static Kpi cifraPorReponer(List<ResumenStockDto> alertas) {
        if (alertas == null) {
            return cifraNoDisponible("Por reponer", "alerta");
        }
        long cuantos = alertas.size();
        return cuantos == 0
                ? new Kpi("Por reponer", 0L, null, "alerta", "verde", "todos sobre su mínimo", "al día", "ok", "/existencias/")
                : new Kpi("Por reponer", cuantos, null, "alerta", "rojo", "por debajo de su mínimo", "reponer", "mal", "/existencias/");
    }

    private static Kpi cifraEnRuta(ResumenDespachosDto resumen) {
        if (resumen == null) {
            return cifraNoDisponible("Despachos en ruta", "camion");
        }
        String pie = resumen.pendientes() == 1 ? "1 pendiente por salir" : resumen.pendientes() + " pendientes por salir";
        // Un despacho "por confirmar" es uno cuya salida el inventario no alcanzó a confirmar: conviene que se vea.
        String delta = resumen.porConfirmar() > 0 ? resumen.porConfirmar() + " por confirmar" : null;
        return new Kpi("Despachos en ruta", resumen.enRuta(), null, "camion", "", pie, delta, "aviso", "/despachos/");
    }

    /** Tarjeta apagada: el módulo que calcula esta cifra no respondió. */
    private static Kpi cifraNoDisponible(String titulo, String icono) {
        return new Kpi(titulo, null, null, icono, "ambar", "No se pudo cargar esta cifra por ahora", null, null, null);
    }

    /** Movimientos de los últimos meses; si inventario no responde, la plantilla muestra un aviso en su lugar. */
    private void agregarGrafica(Model model, Modulos modulos) {
        List<SerieMensualDto> meses = consultar(modulos, INVENTARIO, () -> inventario.mensual(MESES_DEL_GRAFICO));
        if (meses == null) {
            model.addAttribute("graficoError", "El movimiento de inventario no está disponible por ahora. "
                    + "Las demás cifras del tablero sí están al día.");
            return;
        }
        model.addAttribute("grafico", graficoDeMovimientos(meses));
        model.addAttribute("graficoTitulo", "Movimiento de inventario");
        model.addAttribute("graficoNota", "Unidades por mes, últimos " + MESES_DEL_GRAFICO + " meses");
    }

    /** Arma el JSON de la gráfica: entradas como barras y salidas como área suavizada. */
    static String graficoDeMovimientos(List<SerieMensualDto> meses) {
        DatosGrafico datos = new DatosGrafico(
                meses.stream().map(m -> mayuscula(m.etiqueta())).toList(),
                "Unidades",
                "Todavía no hay movimientos en estos meses",
                List.of(new SerieGrafico("Entradas", "barra", meses.stream().map(SerieMensualDto::entradas).toList()),
                        new SerieGrafico("Salidas", "area", meses.stream().map(SerieMensualDto::salidas).toList())));
        return JSON.writeValueAsString(datos);
    }

    private static String mayuscula(String texto) {
        return texto.isEmpty() ? texto : texto.substring(0, 1).toUpperCase(Locale.ROOT) + texto.substring(1);
    }

    /** Los productos más lejos de su mínimo, para saber qué comprar primero. */
    private void agregarProductosPorReponer(Model model, List<ResumenStockDto> alertas) {
        if (alertas == null) {
            model.addAttribute("reponerError", "No pudimos comparar el stock con los mínimos por ahora.");
            return;
        }
        model.addAttribute("reponer", alertas.stream()
                .sorted(Comparator.comparingInt(ResumenStockDto::porcentajeDelMinimo)
                        .thenComparing(ResumenStockDto::nombre, String.CASE_INSENSITIVE_ORDER))
                .limit(FILAS_EN_EL_TABLERO)
                .toList());
        model.addAttribute("totalPorReponer", alertas.size());
    }

    /** Los despachos que todavía no se cierran (pendientes y en ruta), los más recientes primero. */
    private void agregarDespachosActivos(Model model, Modulos modulos) {
        List<DespachoResumenDto> lista = consultar(modulos, DESPACHOS, () -> despachos.listar(null));
        if (lista == null) {
            model.addAttribute("despachosError", "Los despachos no están disponibles por ahora.");
            return;
        }
        model.addAttribute("despachosActivos", lista.stream()
                .filter(d -> !d.cerrado())
                .limit(FILAS_EN_EL_TABLERO)
                .toList());
        // Se cuentan sobre toda la lista (no solo sobre las filas visibles) para no ocultar un despacho a medias.
        model.addAttribute("despachosPorConfirmar", lista.stream().filter(DespachoResumenDto::porConfirmar).count());
    }

    /** Acceso a la gestión de usuarios, con un resumen en el detalle y un aviso si hay cuentas bloqueadas. */
    private Acceso accesoDeUsuarios(Model model, Modulos modulos) {
        String detalle = "Asignar roles y desbloquear cuentas";
        List<UsuarioAdmin> lista = consultar(modulos, USUARIOS, usuarios::listar);
        if (lista != null) {
            long activos = lista.stream().filter(UsuarioAdmin::enabled).count();
            long bloqueadas = lista.stream().filter(UsuarioAdmin::bloqueada).count();
            detalle = activos + (activos == 1 ? " activo" : " activos")
                    + (bloqueadas > 0 ? " · " + bloqueadas + (bloqueadas == 1 ? " bloqueado" : " bloqueados") : "");
            model.addAttribute("cuentasBloqueadas", bloqueadas);
        }
        return new Acceso("Usuarios y roles", detalle, "escudo", "", "/usuarios/");
    }

    // ------------------------------------------------------------------------------------------------------------
    // Transportador
    // ------------------------------------------------------------------------------------------------------------

    /** El transportador solo ve lo suyo: el servicio de despachos ya filtra por quien tiene la sesión. */
    private void armarTableroDeTransportador(Model model, Modulos modulos) {
        ResumenDespachosDto resumen = consultar(modulos, DESPACHOS, despachos::resumen);

        List<Kpi> kpis = new ArrayList<>();
        if (resumen == null) {
            kpis.add(cifraNoDisponible("Por recoger", "reloj"));
            kpis.add(cifraNoDisponible("En ruta", "camion"));
            kpis.add(cifraNoDisponible("Entregados", "check"));
            kpis.add(cifraNoDisponible("Devueltos", "alerta"));
        }
        else {
            kpis.add(new Kpi("Por recoger", resumen.pendientes(), null, "reloj", "ambar",
                    "esperan salir de la bodega", null, null, "/despachos/?estado=PENDIENTE"));
            kpis.add(new Kpi("En ruta", resumen.enRuta(), null, "camion", "",
                    "de camino al cliente", null, null, "/despachos/?estado=EN_RUTA"));
            kpis.add(new Kpi("Entregados", resumen.entregados(), null, "check", "verde",
                    "recibidos por el cliente", null, null, "/despachos/?estado=ENTREGADO"));
            kpis.add(new Kpi("Devueltos", resumen.devueltos(), null, "alerta", resumen.devueltos() > 0 ? "rojo" : "verde",
                    resumen.devueltos() > 0 ? "no los recibió el cliente" : "ninguno hasta ahora", null, null,
                    "/despachos/?estado=DEVUELTO"));
        }
        model.addAttribute("kpis", kpis);

        agregarDespachosActivos(model, modulos);
        model.addAttribute("accesos", List.of(
                new Acceso("Mis despachos", "Todas las entregas que tiene asignadas", "camion", "", "/despachos/")));
    }

    // ------------------------------------------------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------------------------------------------------

    /**
     * Hace una consulta a un módulo y devuelve su resultado, o null si el módulo no pudo responder.
     *
     * El null no es un resultado vacío: significa "no se pudo saber". Quien lo recibe muestra un aviso en lugar de una
     * cifra en cero, que sería mentira. La sesión vencida NO se atrapa aquí: debe llegar al manejador global para
     * llevar a la persona de nuevo al inicio de sesión.
     */
    private <T> T consultar(Modulos modulos, String modulo, Supplier<T> consulta) {
        if (modulos.estaCaido(modulo)) {
            return null;    // ya falló durante esta carga: no se insiste
        }
        try {
            return consulta.get();
        }
        catch (ServicioNoDisponibleException e) {
            modulos.marcarCaido(modulo);
            log.warn("El tablero no pudo consultar el módulo de {}: {}", modulo, e.getMessage());
            return null;
        }
        catch (ApiException e) {
            // El módulo respondió, pero con un error (por ejemplo, una dependencia suya caída): solo este bloque se apaga.
            log.warn("El tablero recibió un error del módulo de {}: {}", modulo, e.getMessage());
            return null;
        }
    }

    /**
     * Qué módulos no respondieron durante esta carga del tablero. Se crea una instancia por petición (no es un campo
     * del controlador, que es único y compartido por todas las personas).
     */
    private static final class Modulos {

        private final Set<String> caidos = new HashSet<>();

        boolean estaCaido(String modulo) {
            return caidos.contains(modulo);
        }

        void marcarCaido(String modulo) {
            caidos.add(modulo);
        }
    }
}
