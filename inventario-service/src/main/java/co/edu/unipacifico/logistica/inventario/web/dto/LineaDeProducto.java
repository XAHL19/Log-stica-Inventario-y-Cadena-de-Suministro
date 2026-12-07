package co.edu.unipacifico.logistica.inventario.web.dto;

/**
 * Lo que tienen en común todas las líneas que llegan en una petición (entrada, salida, transferencia, operación):
 * un producto y una cantidad. Permite validarlas y recorrerlas con el mismo código.
 */
public interface LineaDeProducto {

    Long productoId();

    Integer cantidad();
}
