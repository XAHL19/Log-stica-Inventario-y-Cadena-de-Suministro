package co.edu.unipacifico.logistica.portal.cliente;

import co.edu.unipacifico.logistica.portal.dto.CategoriaDto;
import co.edu.unipacifico.logistica.portal.dto.ClienteDto;
import co.edu.unipacifico.logistica.portal.dto.ProductoDto;
import co.edu.unipacifico.logistica.portal.dto.ProveedorDto;
import co.edu.unipacifico.logistica.portal.formulario.CategoriaForm;
import co.edu.unipacifico.logistica.portal.formulario.ClienteForm;
import co.edu.unipacifico.logistica.portal.formulario.ProductoForm;
import co.edu.unipacifico.logistica.portal.formulario.ProveedorForm;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Llamadas a catalogo-service (puerto 8092): productos, categorías, proveedores y clientes.
 * El contrato completo está en los controladores de ese servicio (carpeta web/).
 *
 * Los registros del catálogo no se borran: se activan y desactivan (otros servicios guardan sus ids).
 * La única excepción es una categoría sin productos, que sí se puede eliminar.
 */
@Component
public class CatalogoCliente extends ClienteBase {

    public CatalogoCliente(@Qualifier("restCatalogo") RestClient rest) {
        super(rest, "catalogo");
    }

    // ------------------------------------------------------------------ productos

    /** @param categoriaId null para todas; @param soloActivos true oculta los productos desactivados */
    public List<ProductoDto> productos(String filtro, Long categoriaId, boolean soloActivos) {
        Map<String, Object> consulta = new HashMap<>();
        consulta.put("filtro", filtro);
        consulta.put("categoriaId", categoriaId);
        consulta.put("soloActivos", soloActivos);
        return obtener("/api/productos", consulta, new ParameterizedTypeReference<List<ProductoDto>>() { });
    }

    public ProductoDto producto(long id) {
        return obtener("/api/productos/{id}", ProductoDto.class, id);
    }

    public ProductoDto crearProducto(ProductoForm formulario) {
        return enviar(HttpMethod.POST, "/api/productos", formulario, ProductoDto.class);
    }

    public ProductoDto actualizarProducto(long id, ProductoForm formulario) {
        return enviar(HttpMethod.PUT, "/api/productos/{id}", formulario, ProductoDto.class, id);
    }

    public ProductoDto estadoProducto(long id, boolean activo) {
        return enviar(HttpMethod.PATCH, "/api/productos/{id}/estado", Map.of("activo", activo), ProductoDto.class, id);
    }

    // ------------------------------------------------------------------ categorías

    public List<CategoriaDto> categorias(boolean soloActivas) {
        return obtener("/api/categorias", Map.of("soloActivos", soloActivas),
                new ParameterizedTypeReference<List<CategoriaDto>>() { });
    }

    public CategoriaDto categoria(long id) {
        return obtener("/api/categorias/{id}", CategoriaDto.class, id);
    }

    public CategoriaDto crearCategoria(CategoriaForm formulario) {
        return enviar(HttpMethod.POST, "/api/categorias", formulario, CategoriaDto.class);
    }

    public CategoriaDto actualizarCategoria(long id, CategoriaForm formulario) {
        return enviar(HttpMethod.PUT, "/api/categorias/{id}", formulario, CategoriaDto.class, id);
    }

    public CategoriaDto estadoCategoria(long id, boolean activo) {
        return enviar(HttpMethod.PATCH, "/api/categorias/{id}/estado", Map.of("activo", activo), CategoriaDto.class, id);
    }

    /** Solo funciona si la categoría no tiene productos (422 REGLA_NEGOCIO en caso contrario). */
    public void eliminarCategoria(long id) {
        enviar(HttpMethod.DELETE, "/api/categorias/{id}", null, Void.class, id);
    }

    // ------------------------------------------------------------------ proveedores

    public List<ProveedorDto> proveedores(boolean soloActivos) {
        return obtener("/api/proveedores", Map.of("soloActivos", soloActivos),
                new ParameterizedTypeReference<List<ProveedorDto>>() { });
    }

    public ProveedorDto proveedor(long id) {
        return obtener("/api/proveedores/{id}", ProveedorDto.class, id);
    }

    public ProveedorDto crearProveedor(ProveedorForm formulario) {
        return enviar(HttpMethod.POST, "/api/proveedores", formulario, ProveedorDto.class);
    }

    public ProveedorDto actualizarProveedor(long id, ProveedorForm formulario) {
        return enviar(HttpMethod.PUT, "/api/proveedores/{id}", formulario, ProveedorDto.class, id);
    }

    public ProveedorDto estadoProveedor(long id, boolean activo) {
        return enviar(HttpMethod.PATCH, "/api/proveedores/{id}/estado", Map.of("activo", activo), ProveedorDto.class, id);
    }

    // ------------------------------------------------------------------ clientes

    public List<ClienteDto> clientes(boolean soloActivos) {
        return obtener("/api/clientes", Map.of("soloActivos", soloActivos),
                new ParameterizedTypeReference<List<ClienteDto>>() { });
    }

    public ClienteDto cliente(long id) {
        return obtener("/api/clientes/{id}", ClienteDto.class, id);
    }

    public ClienteDto crearCliente(ClienteForm formulario) {
        return enviar(HttpMethod.POST, "/api/clientes", formulario, ClienteDto.class);
    }

    public ClienteDto actualizarCliente(long id, ClienteForm formulario) {
        return enviar(HttpMethod.PUT, "/api/clientes/{id}", formulario, ClienteDto.class, id);
    }

    public ClienteDto estadoCliente(long id, boolean activo) {
        return enviar(HttpMethod.PATCH, "/api/clientes/{id}/estado", Map.of("activo", activo), ClienteDto.class, id);
    }
}
