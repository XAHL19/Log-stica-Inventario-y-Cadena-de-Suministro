-- ============================================================================
-- inventario-service  ·  esquema logistica_inventario
-- Tablas que POSEE este servicio: bodegas, existencias (stock), movimientos (kardex), entradas,
-- salidas, transferencias y las claves de las operaciones que le piden otros servicios.
--
-- Regla de oro de los microservicios: aqui NO hay llaves foraneas hacia otro esquema.
-- Los productos, proveedores y clientes viven en catalogo-service; este servicio guarda su ID y
-- una COPIA del codigo y del nombre en el momento del movimiento (asi el kardex y los documentos
-- se pueden leer aunque el catalogo este detenido, y siguen diciendo lo que decian ese dia).
-- ============================================================================
USE logistica_inventario;

CREATE TABLE IF NOT EXISTS bodegas (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(20) NOT NULL UNIQUE,
  nombre VARCHAR(100) NOT NULL,
  ciudad VARCHAR(80) NOT NULL,
  direccion VARCHAR(200) NULL,
  responsable VARCHAR(100) NULL,
  telefono VARCHAR(30) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_actualizacion DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Stock actual de cada producto en cada bodega. Una sola fila por pareja (producto, bodega).
CREATE TABLE IF NOT EXISTS existencias (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  producto_id BIGINT NOT NULL,                       -- id en catalogo-service (sin llave foranea)
  bodega_id BIGINT NOT NULL,
  cantidad INT NOT NULL DEFAULT 0,
  producto_codigo VARCHAR(30) NOT NULL,              -- copia del catalogo al ultimo movimiento
  producto_nombre VARCHAR(120) NOT NULL,
  unidad_medida VARCHAR(20) NOT NULL,
  costo_unitario DECIMAL(14,2) NOT NULL DEFAULT 0,   -- ultimo precio de compra conocido: sirve para valorar el inventario
  fecha_actualizacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_existencia UNIQUE (producto_id, bodega_id),
  CONSTRAINT fk_existencias_bodega FOREIGN KEY (bodega_id) REFERENCES bodegas(id),
  -- Ultima defensa contra el stock negativo: aunque un programa se salte las reglas del servicio, la base lo rechaza.
  CONSTRAINT ck_existencias_cantidad CHECK (cantidad >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Claves de idempotencia. Cuando otro servicio (despachos) pide mover stock, manda una CLAVE unica por operacion;
-- si repite la peticion con la misma clave (por un corte de red, por ejemplo) NO se mueve el stock dos veces.
CREATE TABLE IF NOT EXISTS operaciones (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  clave VARCHAR(80) NOT NULL UNIQUE,
  concepto VARCHAR(20) NOT NULL,                     -- DESPACHO o DEVOLUCION
  referencia VARCHAR(60) NOT NULL,                   -- por ejemplo "Despacho DSP-00001"
  bodega_id BIGINT NOT NULL,
  fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_operaciones_bodega FOREIGN KEY (bodega_id) REFERENCES bodegas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Kardex: cada cambio de stock deja una fila (nunca se modifica ni se borra).
-- tipo: ENTRADA o SALIDA.
-- concepto: ENTRADA_PROVEEDOR, VENTA, MERMA, AJUSTE, CONSUMO_INTERNO, TRANSFERENCIA, DESPACHO, DEVOLUCION o ANULACION.
CREATE TABLE IF NOT EXISTS movimientos (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  fecha DATETIME NOT NULL,
  tipo VARCHAR(10) NOT NULL,
  concepto VARCHAR(20) NOT NULL,
  producto_id BIGINT NOT NULL,
  producto_codigo VARCHAR(30) NOT NULL,
  producto_nombre VARCHAR(120) NOT NULL,
  bodega_id BIGINT NOT NULL,
  cantidad INT NOT NULL,
  saldo INT NOT NULL,                                -- stock que quedo en la bodega despues del movimiento
  referencia VARCHAR(60) NOT NULL,
  usuario VARCHAR(50) NULL,
  operacion_clave VARCHAR(80) NULL,                  -- solo si lo pidio otro servicio
  CONSTRAINT fk_movimientos_bodega FOREIGN KEY (bodega_id) REFERENCES bodegas(id),
  CONSTRAINT ck_movimientos_tipo CHECK (tipo IN ('ENTRADA', 'SALIDA')),
  CONSTRAINT ck_movimientos_cantidad CHECK (cantidad > 0),
  INDEX ix_movimientos_fecha (fecha),
  INDEX ix_movimientos_producto (producto_id),
  INDEX ix_movimientos_operacion (operacion_clave)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Ultimo numero usado de cada documento (ENT-00001, SAL-00001, TRF-00001). Se bloquea la fila al pedir el siguiente,
-- de modo que dos usuarios registrando a la vez nunca reciben el mismo numero.
CREATE TABLE IF NOT EXISTS consecutivos (
  prefijo VARCHAR(10) NOT NULL PRIMARY KEY,
  ultimo BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =========================================================
-- Entradas de mercancia por proveedor
-- =========================================================
CREATE TABLE IF NOT EXISTS entradas (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(20) NOT NULL UNIQUE,
  fecha DATE NOT NULL,
  proveedor_id BIGINT NOT NULL,                      -- id en catalogo-service
  proveedor_nombre VARCHAR(120) NOT NULL,            -- copia de la razon social
  bodega_id BIGINT NOT NULL,
  documento_proveedor VARCHAR(40) NULL,              -- numero de la factura o remision del proveedor
  estado VARCHAR(15) NOT NULL,                       -- REGISTRADA o ANULADA
  observacion VARCHAR(255) NULL,
  subtotal DECIMAL(14,2) NOT NULL,
  iva DECIMAL(14,2) NOT NULL,
  total DECIMAL(14,2) NOT NULL,
  usuario VARCHAR(50) NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_entradas_bodega FOREIGN KEY (bodega_id) REFERENCES bodegas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS detalle_entrada (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  entrada_id BIGINT NOT NULL,
  producto_id BIGINT NOT NULL,
  producto_codigo VARCHAR(30) NOT NULL,
  producto_nombre VARCHAR(120) NOT NULL,
  cantidad INT NOT NULL,
  costo_unitario DECIMAL(14,2) NOT NULL,
  subtotal DECIMAL(14,2) NOT NULL,
  CONSTRAINT fk_detalle_entrada FOREIGN KEY (entrada_id) REFERENCES entradas(id),
  CONSTRAINT ck_detalle_entrada CHECK (cantidad > 0 AND costo_unitario >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =========================================================
-- Salidas de mercancia (venta, merma, ajuste, consumo interno)
-- =========================================================
CREATE TABLE IF NOT EXISTS salidas (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(20) NOT NULL UNIQUE,
  fecha DATE NOT NULL,
  tipo VARCHAR(20) NOT NULL,                         -- VENTA, MERMA, AJUSTE, CONSUMO_INTERNO
  bodega_id BIGINT NOT NULL,
  cliente_id BIGINT NULL,                            -- solo en las ventas; id en catalogo-service
  cliente_nombre VARCHAR(120) NULL,
  motivo VARCHAR(255) NOT NULL,
  estado VARCHAR(15) NOT NULL,                       -- REGISTRADA o ANULADA
  usuario VARCHAR(50) NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_salidas_bodega FOREIGN KEY (bodega_id) REFERENCES bodegas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS detalle_salida (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  salida_id BIGINT NOT NULL,
  producto_id BIGINT NOT NULL,
  producto_codigo VARCHAR(30) NOT NULL,
  producto_nombre VARCHAR(120) NOT NULL,
  cantidad INT NOT NULL,
  CONSTRAINT fk_detalle_salida FOREIGN KEY (salida_id) REFERENCES salidas(id),
  CONSTRAINT ck_detalle_salida CHECK (cantidad > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =========================================================
-- Transferencias entre bodegas
-- =========================================================
CREATE TABLE IF NOT EXISTS transferencias (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(20) NOT NULL UNIQUE,
  fecha DATE NOT NULL,
  bodega_origen_id BIGINT NOT NULL,
  bodega_destino_id BIGINT NOT NULL,
  responsable VARCHAR(100) NULL,
  observacion VARCHAR(255) NULL,
  usuario VARCHAR(50) NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_transferencias_origen FOREIGN KEY (bodega_origen_id) REFERENCES bodegas(id),
  CONSTRAINT fk_transferencias_destino FOREIGN KEY (bodega_destino_id) REFERENCES bodegas(id),
  CONSTRAINT ck_transferencias_bodegas CHECK (bodega_origen_id <> bodega_destino_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS detalle_transferencia (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  transferencia_id BIGINT NOT NULL,
  producto_id BIGINT NOT NULL,
  producto_codigo VARCHAR(30) NOT NULL,
  producto_nombre VARCHAR(120) NOT NULL,
  cantidad INT NOT NULL,
  CONSTRAINT fk_detalle_transferencia FOREIGN KEY (transferencia_id) REFERENCES transferencias(id),
  CONSTRAINT ck_detalle_transferencia CHECK (cantidad > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
