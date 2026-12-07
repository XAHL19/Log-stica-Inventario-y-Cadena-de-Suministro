package co.edu.unipacifico.logistica.inventario.servicio;

import co.edu.unipacifico.logistica.inventario.web.dto.ExistenciaRespuesta;
import co.edu.unipacifico.logistica.inventario.web.dto.MovimientoRespuesta;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Reportes en CSV para abrir en Excel.
 *
 * Formato pensado para Excel en español: UTF-8 con marca BOM (para que respete las tildes), columnas separadas
 * por punto y coma y decimales con coma. Los textos que empiezan por = + - @ se escriben con una comilla delante
 * para que Excel nunca los interprete como una fórmula (un nombre de producto no debe poder ejecutar nada).
 */
@Service
public class ReporteService {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String SEPARADOR = ";";

    /** Existencias por bodega y producto, con su valor. */
    public byte[] inventarioCsv(List<ExistenciaRespuesta> filas) {
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("Bodega;Código;Producto;Unidad;Cantidad;Costo unitario;Valor total\r\n");
        for (ExistenciaRespuesta e : filas) {
            csv.append(String.join(SEPARADOR, texto(e.bodegaNombre()), texto(e.productoCodigo()),
                    texto(e.productoNombre()), texto(e.unidadMedida()), String.valueOf(e.cantidad()),
                    numero(e.costoUnitario()), numero(e.valorTotal()))).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** El kardex (movimientos) tal como se filtró. */
    public byte[] movimientosCsv(List<MovimientoRespuesta> filas) {
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("Fecha;Tipo;Concepto;Código;Producto;Bodega;Cantidad;Saldo;Referencia;Usuario\r\n");
        for (MovimientoRespuesta m : filas) {
            csv.append(String.join(SEPARADOR, m.fecha().format(FECHA_HORA), texto(m.tipo()), texto(m.concepto()),
                    texto(m.productoCodigo()), texto(m.productoNombre()), texto(m.bodegaNombre()),
                    String.valueOf(m.cantidad()), String.valueOf(m.saldo()), texto(m.referencia()),
                    texto(m.usuario()))).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Nombre de archivo con la fecha de generación, por ejemplo "inventario-2026-12-06.csv". */
    public String nombreArchivo(String base) {
        return base + "-" + LocalDate.now() + ".csv";
    }

    // ------------------------------------------------------------------ formato de celdas

    /** Texto seguro para una celda: protege contra fórmulas y escapa comillas, separadores y saltos de línea. */
    static String texto(String valor) {
        if (valor == null) {
            return "";
        }
        String celda = valor;
        if (!celda.isEmpty() && "=+-@".indexOf(celda.charAt(0)) >= 0) {
            celda = "'" + celda;
        }
        if (celda.contains(SEPARADOR) || celda.contains("\"") || celda.contains("\n") || celda.contains("\r")) {
            celda = "\"" + celda.replace("\"", "\"\"") + "\"";
        }
        return celda;
    }

    /** Número con coma decimal. */
    static String numero(BigDecimal valor) {
        return valor == null ? "" : valor.toPlainString().replace('.', ',');
    }
}
