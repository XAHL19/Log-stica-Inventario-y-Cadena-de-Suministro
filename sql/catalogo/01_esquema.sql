-- ============================================================================
-- catalogo-service  ·  esquema logistica_catalogo
-- Tablas que POSEE este servicio: categorias, productos, proveedores, clientes.
-- Ningun otro servicio las lee. inventario-service y despachos-service guardan solamente el id
-- de un producto, proveedor o cliente (sin llave foranea, porque viven en otra base de datos)
-- y le preguntan a esta API por los datos:  GET /api/productos?ids=1,2,3
-- Por eso aqui los registros no se borran: se desactivan (columna activo).
-- ============================================================================
USE logistica_catalogo;

CREATE TABLE IF NOT EXISTS categorias (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(80) NOT NULL UNIQUE,
  descripcion VARCHAR(255) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS productos (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(30) NOT NULL UNIQUE,            -- SKU, siempre en mayusculas
  nombre VARCHAR(120) NOT NULL,
  descripcion VARCHAR(255) NULL,
  categoria_id BIGINT NOT NULL,                  -- la categoria vive en este mismo esquema: aqui si hay llave foranea
  unidad_medida VARCHAR(20) NOT NULL,            -- UND, KG, LT, CAJA, PAQ, M
  precio_compra DECIMAL(14,2) NOT NULL,
  precio_venta DECIMAL(14,2) NOT NULL,
  stock_minimo INT NOT NULL,                     -- inventario-service avisa cuando el saldo baja de este valor
  stock_maximo INT NOT NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_actualizacion DATETIME NULL,
  CONSTRAINT fk_productos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias(id),
  -- Reglas de integridad tambien en la base: si algun programa se salta la API, la base las sigue exigiendo.
  CONSTRAINT ck_productos_precios CHECK (precio_compra >= 0 AND precio_venta >= 0),
  CONSTRAINT ck_productos_stock CHECK (stock_minimo >= 0 AND stock_maximo >= stock_minimo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS proveedores (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tipo_documento VARCHAR(20) NOT NULL,           -- NIT, CC, CE...
  numero_documento VARCHAR(30) NOT NULL UNIQUE,
  razon_social VARCHAR(120) NOT NULL,
  contacto VARCHAR(100) NULL,
  telefono VARCHAR(30) NULL,
  correo VARCHAR(120) NULL,
  direccion VARCHAR(200) NULL,
  ciudad VARCHAR(80) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_actualizacion DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS clientes (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tipo_documento VARCHAR(20) NOT NULL,           -- NIT, CC, CE...
  numero_documento VARCHAR(30) NOT NULL UNIQUE,
  nombres VARCHAR(120) NOT NULL,                 -- nombre de la persona o razon social
  telefono VARCHAR(30) NULL,
  correo VARCHAR(120) NULL,
  direccion VARCHAR(200) NULL,
  ciudad VARCHAR(80) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_actualizacion DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
