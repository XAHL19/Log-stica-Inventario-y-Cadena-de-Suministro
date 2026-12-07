-- ============================================================================
-- despachos-service  ·  esquema logistica_despachos
-- Tablas que POSEE este servicio: los despachos (pedidos de entrega), sus lineas, su seguimiento y el
-- contador de numeracion (DSP-00001...).
--
-- Regla de oro de los microservicios: aqui NO hay llaves foraneas hacia otro esquema.
-- El cliente y los productos viven en catalogo-service, el transportador en usuarios-service y la bodega en
-- inventario-service; este servicio guarda su ID y una COPIA del nombre en el momento de crear el despacho
-- (asi el despacho se lee igual aunque despues cambie el dato original o ese servicio este detenido).
-- ============================================================================
USE logistica_despachos;

-- Ultimo numero usado de cada documento (DSP-00001, DSP-00002...). Se bloquea la fila al pedir el siguiente,
-- de modo que dos usuarios creando a la vez nunca reciben el mismo numero.
CREATE TABLE IF NOT EXISTS consecutivos (
  prefijo VARCHAR(10) NOT NULL PRIMARY KEY,
  ultimo BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- estado: PENDIENTE -> EN_RUTA -> ENTREGADO o DEVUELTO;  PENDIENTE -> CANCELADO.  (maquina de estados, ver EstadoDespacho)
--
-- operacion_pendiente: normalmente NULL. Cuando se le pide a inventario sacar o devolver mercancia, el despacho anota
-- ANTES de llamar que esa operacion esta "en el aire" (SALIDA o DEVOLUCION). Si la respuesta se pierde, esa marca
-- evita perder el hilo: el despacho solo admite repetir la misma orden, que inventario reconoce por su clave
-- (DSP-00001-SALIDA) y no ejecuta dos veces. Se borra cuando la operacion queda confirmada o descartada.
CREATE TABLE IF NOT EXISTS despachos (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(20) NOT NULL UNIQUE,
  fecha DATE NOT NULL,
  cliente_id BIGINT NOT NULL,                        -- id en catalogo-service (sin llave foranea)
  cliente_nombre VARCHAR(120) NOT NULL,              -- copia del nombre del cliente
  bodega_id BIGINT NOT NULL,                         -- id en inventario-service
  bodega_nombre VARCHAR(100) NOT NULL,
  direccion_entrega VARCHAR(200) NOT NULL,
  transportador_id BIGINT NOT NULL,                  -- id en usuarios-service
  transportador_login VARCHAR(50) NOT NULL,          -- con este login el transportador ve solo SUS despachos
  transportador_nombre VARCHAR(120) NOT NULL,
  vehiculo VARCHAR(20) NULL,
  numero_guia VARCHAR(40) NULL,
  observacion VARCHAR(255) NULL,
  estado VARCHAR(15) NOT NULL,
  operacion_pendiente VARCHAR(15) NULL,
  motivo_devolucion VARCHAR(255) NULL,
  subtotal DECIMAL(14,2) NOT NULL,
  iva DECIMAL(14,2) NOT NULL,
  total DECIMAL(14,2) NOT NULL,
  usuario VARCHAR(50) NULL,                          -- quien lo creo (login del token)
  fecha_creacion DATETIME NOT NULL,
  fecha_salida DATETIME NULL,                        -- cuando la mercancia salio de la bodega
  fecha_entrega DATETIME NULL,
  CONSTRAINT ck_despachos_estado CHECK (estado IN ('PENDIENTE', 'EN_RUTA', 'ENTREGADO', 'DEVUELTO', 'CANCELADO')),
  CONSTRAINT ck_despachos_operacion CHECK (operacion_pendiente IS NULL OR operacion_pendiente IN ('SALIDA', 'DEVOLUCION')),
  INDEX ix_despachos_estado (estado),
  INDEX ix_despachos_transportador (transportador_login)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS detalle_despacho (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  despacho_id BIGINT NOT NULL,
  producto_id BIGINT NOT NULL,                       -- id en catalogo-service
  producto_codigo VARCHAR(30) NOT NULL,              -- copia del catalogo al crear el despacho
  producto_nombre VARCHAR(120) NOT NULL,
  cantidad INT NOT NULL,
  precio_unitario DECIMAL(14,2) NOT NULL,
  subtotal DECIMAL(14,2) NOT NULL,
  CONSTRAINT fk_detalle_despacho FOREIGN KEY (despacho_id) REFERENCES despachos(id),
  CONSTRAINT ck_detalle_despacho CHECK (cantidad > 0 AND precio_unitario >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Historia del despacho: una fila por cada cosa que le paso (nunca se modifica ni se borra).
CREATE TABLE IF NOT EXISTS seguimiento_despacho (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  despacho_id BIGINT NOT NULL,
  estado VARCHAR(15) NOT NULL,                       -- estado en el que quedo el despacho tras este evento
  fecha DATETIME NOT NULL,
  usuario VARCHAR(50) NULL,
  detalle VARCHAR(255) NOT NULL,
  CONSTRAINT fk_seguimiento_despacho FOREIGN KEY (despacho_id) REFERENCES despachos(id),
  INDEX ix_seguimiento_despacho (despacho_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
