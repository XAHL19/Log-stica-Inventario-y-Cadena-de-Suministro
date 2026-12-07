package co.edu.unipacifico.logistica.portal.formulario;

import co.edu.unipacifico.logistica.portal.dto.ProductoDto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Formulario de producto. Sus campos son los mismos del JSON de POST/PUT /api/productos. */
public class ProductoForm {

    @NotBlank(message = "El código (SKU) es obligatorio")
    @Size(max = 30, message = "El código (SKU) admite máximo 30 caracteres")
    private String codigo;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 120, message = "El nombre admite máximo 120 caracteres")
    private String nombre;

    @Size(max = 255, message = "La descripción admite máximo 255 caracteres")
    private String descripcion;

    @NotNull(message = "Seleccione la categoría")
    private Long categoriaId;

    @NotBlank(message = "La unidad de medida es obligatoria")
    @Size(max = 20, message = "La unidad de medida admite máximo 20 caracteres")
    private String unidadMedida = "UND";

    @NotNull(message = "El precio de compra es obligatorio")
    @DecimalMin(value = "0.00", message = "El precio de compra no puede ser negativo")
    @Digits(integer = 12, fraction = 2, message = "El precio de compra admite hasta 12 enteros y 2 decimales")
    private BigDecimal precioCompra;

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.00", message = "El precio de venta no puede ser negativo")
    @Digits(integer = 12, fraction = 2, message = "El precio de venta admite hasta 12 enteros y 2 decimales")
    private BigDecimal precioVenta;

    @NotNull(message = "El stock mínimo es obligatorio")
    @Min(value = 0, message = "El stock mínimo no puede ser negativo")
    private Integer stockMinimo;

    @NotNull(message = "El stock máximo es obligatorio")
    @Min(value = 0, message = "El stock máximo no puede ser negativo")
    private Integer stockMaximo;

    /** Carga el formulario con los datos de un producto existente (pantalla de edición). */
    public static ProductoForm de(ProductoDto p) {
        ProductoForm f = new ProductoForm();
        f.codigo = p.codigo();
        f.nombre = p.nombre();
        f.descripcion = p.descripcion();
        f.categoriaId = p.categoriaId();
        f.unidadMedida = p.unidadMedida();
        f.precioCompra = p.precioCompra();
        f.precioVenta = p.precioVenta();
        f.stockMinimo = p.stockMinimo();
        f.stockMaximo = p.stockMaximo();
        return f;
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Long getCategoriaId() { return categoriaId; }
    public void setCategoriaId(Long categoriaId) { this.categoriaId = categoriaId; }

    public String getUnidadMedida() { return unidadMedida; }
    public void setUnidadMedida(String unidadMedida) { this.unidadMedida = unidadMedida; }

    public BigDecimal getPrecioCompra() { return precioCompra; }
    public void setPrecioCompra(BigDecimal precioCompra) { this.precioCompra = precioCompra; }

    public BigDecimal getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(BigDecimal precioVenta) { this.precioVenta = precioVenta; }

    public Integer getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(Integer stockMinimo) { this.stockMinimo = stockMinimo; }

    public Integer getStockMaximo() { return stockMaximo; }
    public void setStockMaximo(Integer stockMaximo) { this.stockMaximo = stockMaximo; }
}
