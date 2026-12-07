-- ============================================================================
-- inventario-service  ·  datos FICTICIOS de demostracion (ejecutar despues de 01_esquema.sql)
-- Cuenta una historia de octubre a diciembre de 2026 con los productos 1..4, los proveedores 1..2 y
-- los clientes 1..2 de la demostracion de catalogo-service. El stock final se obtiene sumando y restando
-- los movimientos de abajo; deja UN producto por debajo de su minimo (Resma papel carta) para ver las alertas.
-- Incluye las salidas y la devolucion de los despachos DSP-00001 a DSP-00003 (ver sql/despachos/02_datos_demo.sql).
--
--   Bodega 1 BOD-BUN   ARR-500 160   ACE-1L 130   DET-1K  20   RES-CAR  6   <- bajo el minimo (10)
--   Bodega 2 BOD-CAL   ARR-500 250   ACE-1L  40   DET-1K  65
--   Bodega 3 BOD-TUM   (sin existencias: sirve para probar transferencias)
--
-- INSERT IGNORE con ids fijos: se puede ejecutar varias veces sin duplicar nada.
-- ============================================================================
USE logistica_inventario;

INSERT IGNORE INTO bodegas (id, codigo, nombre, ciudad, direccion, responsable, telefono, activo) VALUES
  (1, 'BOD-BUN', 'Bodega Puerto',                'Buenaventura', 'Zona portuaria, calle 2 #5-10', 'Responsable Puerto', '6022400000', TRUE),
  (2, 'BOD-CAL', 'Centro de distribución Cali',  'Cali',         'Autopista sur #30-45',          'Responsable Cali',   '6023800000', TRUE),
  (3, 'BOD-TUM', 'Bodega Tumaco',                'Tumaco',       'Vía al puerto km 2',            'Responsable Tumaco', '6027270000', TRUE);

INSERT IGNORE INTO consecutivos (prefijo, ultimo) VALUES ('ENT', 3), ('SAL', 3), ('TRF', 1);

-- ---------------------------------------------------------------- documentos
INSERT IGNORE INTO entradas (id, numero, fecha, proveedor_id, proveedor_nombre, bodega_id, documento_proveedor, estado, observacion, subtotal, iva, total, usuario, fecha_creacion) VALUES
  (1, 'ENT-00001', '2026-10-06', 1, 'Distribuidora del Pacífico S.A.S.', 1, 'FAC-0912', 'REGISTRADA', 'Primer pedido del trimestre', 2960000.00, 562400.00, 3522400.00, 'coordinador', '2026-10-06 09:00:00'),
  (2, 'ENT-00002', '2026-11-10', 2, 'Mayorista Valle Ltda.',            2, 'FAC-1830', 'REGISTRADA', NULL,                          760000.00, 144400.00,  904400.00, 'auxiliar',    '2026-11-10 10:30:00'),
  (3, 'ENT-00003', '2026-12-01', 1, 'Distribuidora del Pacífico S.A.S.', 1, 'FAC-1001', 'REGISTRADA', 'Reposición de diciembre',     555000.00, 105450.00,  660450.00, 'coordinador', '2026-12-01 08:45:00');

INSERT IGNORE INTO detalle_entrada (id, entrada_id, producto_id, producto_codigo, producto_nombre, cantidad, costo_unitario, subtotal) VALUES
  (1, 1, 1, 'ARR-500', 'Arroz 500 g',        400, 1750.00,  700000.00),
  (2, 1, 2, 'ACE-1L',  'Aceite 1 litro',     200, 7400.00, 1480000.00),
  (3, 1, 3, 'DET-1K',  'Detergente 1 kg',     60, 6100.00,  366000.00),
  (4, 1, 4, 'RES-CAR', 'Resma papel carta',   30, 13800.00, 414000.00),
  (5, 2, 1, 'ARR-500', 'Arroz 500 g',        250, 1800.00,  450000.00),
  (6, 2, 3, 'DET-1K',  'Detergente 1 kg',     50, 6200.00,  310000.00),
  (7, 3, 1, 'ARR-500', 'Arroz 500 g',        100, 1800.00,  180000.00),
  (8, 3, 2, 'ACE-1L',  'Aceite 1 litro',      50, 7500.00,  375000.00);

INSERT IGNORE INTO salidas (id, numero, fecha, tipo, bodega_id, cliente_id, cliente_nombre, motivo, estado, usuario, fecha_creacion) VALUES
  (1, 'SAL-00001', '2026-10-20', 'VENTA', 1, 1, 'Supermercado La Bahía', 'Pedido semanal del supermercado', 'REGISTRADA', 'auxiliar',    '2026-10-20 14:00:00'),
  (2, 'SAL-00002', '2026-11-22', 'VENTA', 1, 2, 'Tienda Don Pedro',      'Venta de mostrador',               'REGISTRADA', 'auxiliar',    '2026-11-22 16:20:00'),
  (3, 'SAL-00003', '2026-12-03', 'MERMA', 1, NULL, NULL,                 'Resmas humedecidas por una filtración', 'REGISTRADA', 'coordinador', '2026-12-03 11:15:00');

INSERT IGNORE INTO detalle_salida (id, salida_id, producto_id, producto_codigo, producto_nombre, cantidad) VALUES
  (1, 1, 1, 'ARR-500', 'Arroz 500 g',       150),
  (2, 1, 2, 'ACE-1L',  'Aceite 1 litro',     60),
  (3, 1, 3, 'DET-1K',  'Detergente 1 kg',    20),
  (4, 2, 1, 'ARR-500', 'Arroz 500 g',       120),
  (5, 2, 4, 'RES-CAR', 'Resma papel carta',  10),
  (6, 3, 4, 'RES-CAR', 'Resma papel carta',  14);

INSERT IGNORE INTO transferencias (id, numero, fecha, bodega_origen_id, bodega_destino_id, responsable, observacion, usuario, fecha_creacion) VALUES
  (1, 'TRF-00001', '2026-11-28', 1, 2, 'Responsable Puerto', 'Abastecer el centro de distribución de Cali', 'coordinador', '2026-11-28 09:30:00');

INSERT IGNORE INTO detalle_transferencia (id, transferencia_id, producto_id, producto_codigo, producto_nombre, cantidad) VALUES
  (1, 1, 2, 'ACE-1L', 'Aceite 1 litro',  40),
  (2, 1, 3, 'DET-1K', 'Detergente 1 kg', 15);

-- ---------------------------------------------------------------- stock actual
INSERT IGNORE INTO existencias (id, producto_id, bodega_id, cantidad, producto_codigo, producto_nombre, unidad_medida, costo_unitario, fecha_actualizacion) VALUES
  (1, 1, 1, 160, 'ARR-500', 'Arroz 500 g',        'UND', 1800.00,  '2026-12-06 08:15:00'),
  (2, 2, 1, 130, 'ACE-1L',  'Aceite 1 litro',     'LT',  7500.00,  '2026-12-04 16:30:00'),
  (3, 3, 1,  20, 'DET-1K',  'Detergente 1 kg',    'KG',  6200.00,  '2026-12-06 08:15:00'),
  (4, 4, 1,   6, 'RES-CAR', 'Resma papel carta',  'PAQ', 14000.00, '2026-12-03 11:15:00'),
  (5, 1, 2, 250, 'ARR-500', 'Arroz 500 g',        'UND', 1800.00,  '2026-11-10 10:30:00'),
  (6, 2, 2,  40, 'ACE-1L',  'Aceite 1 litro',     'LT',  7500.00,  '2026-11-28 09:30:00'),
  (7, 3, 2,  65, 'DET-1K',  'Detergente 1 kg',    'KG',  6200.00,  '2026-11-28 09:30:00');

-- ---------------------------------------------------------------- kardex (en orden cronologico)
INSERT IGNORE INTO movimientos (id, fecha, tipo, concepto, producto_id, producto_codigo, producto_nombre, bodega_id, cantidad, saldo, referencia, usuario) VALUES
  ( 1, '2026-10-06 09:00:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 1, 'ARR-500', 'Arroz 500 g',       1, 400, 400, 'Entrada ENT-00001', 'coordinador'),
  ( 2, '2026-10-06 09:00:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 2, 'ACE-1L',  'Aceite 1 litro',    1, 200, 200, 'Entrada ENT-00001', 'coordinador'),
  ( 3, '2026-10-06 09:00:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 3, 'DET-1K',  'Detergente 1 kg',   1,  60,  60, 'Entrada ENT-00001', 'coordinador'),
  ( 4, '2026-10-06 09:00:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 4, 'RES-CAR', 'Resma papel carta', 1,  30,  30, 'Entrada ENT-00001', 'coordinador'),
  ( 5, '2026-10-20 14:00:00', 'SALIDA',  'VENTA',             1, 'ARR-500', 'Arroz 500 g',       1, 150, 250, 'Salida SAL-00001',  'auxiliar'),
  ( 6, '2026-10-20 14:00:00', 'SALIDA',  'VENTA',             2, 'ACE-1L',  'Aceite 1 litro',    1,  60, 140, 'Salida SAL-00001',  'auxiliar'),
  ( 7, '2026-10-20 14:00:00', 'SALIDA',  'VENTA',             3, 'DET-1K',  'Detergente 1 kg',   1,  20,  40, 'Salida SAL-00001',  'auxiliar'),
  ( 8, '2026-11-10 10:30:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 1, 'ARR-500', 'Arroz 500 g',       2, 250, 250, 'Entrada ENT-00002', 'auxiliar'),
  ( 9, '2026-11-10 10:30:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 3, 'DET-1K',  'Detergente 1 kg',   2,  50,  50, 'Entrada ENT-00002', 'auxiliar'),
  (10, '2026-11-22 16:20:00', 'SALIDA',  'VENTA',             1, 'ARR-500', 'Arroz 500 g',       1, 120, 130, 'Salida SAL-00002',  'auxiliar'),
  (11, '2026-11-22 16:20:00', 'SALIDA',  'VENTA',             4, 'RES-CAR', 'Resma papel carta', 1,  10,  20, 'Salida SAL-00002',  'auxiliar'),
  (12, '2026-11-28 09:30:00', 'SALIDA',  'TRANSFERENCIA',     2, 'ACE-1L',  'Aceite 1 litro',    1,  40, 100, 'Transferencia TRF-00001', 'coordinador'),
  (13, '2026-11-28 09:30:00', 'ENTRADA', 'TRANSFERENCIA',     2, 'ACE-1L',  'Aceite 1 litro',    2,  40,  40, 'Transferencia TRF-00001', 'coordinador'),
  (14, '2026-11-28 09:30:00', 'SALIDA',  'TRANSFERENCIA',     3, 'DET-1K',  'Detergente 1 kg',   1,  15,  25, 'Transferencia TRF-00001', 'coordinador'),
  (15, '2026-11-28 09:30:00', 'ENTRADA', 'TRANSFERENCIA',     3, 'DET-1K',  'Detergente 1 kg',   2,  15,  65, 'Transferencia TRF-00001', 'coordinador'),
  (16, '2026-12-01 08:45:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 1, 'ARR-500', 'Arroz 500 g',       1, 100, 230, 'Entrada ENT-00003', 'coordinador'),
  (17, '2026-12-01 08:45:00', 'ENTRADA', 'ENTRADA_PROVEEDOR', 2, 'ACE-1L',  'Aceite 1 litro',    1,  50, 150, 'Entrada ENT-00003', 'coordinador'),
  (18, '2026-12-03 11:15:00', 'SALIDA',  'MERMA',             4, 'RES-CAR', 'Resma papel carta', 1,  14,   6, 'Salida SAL-00003',  'coordinador');

-- ---------------------------------------------------------------- despachos (los pide despachos-service)
-- Cada operacion lleva su CLAVE de idempotencia: repetir la peticion con la misma clave NO mueve el stock otra vez.
INSERT IGNORE INTO operaciones (id, clave, concepto, referencia, bodega_id, fecha) VALUES
  (1, 'DSP-00001-SALIDA',     'DESPACHO',   'Despacho DSP-00001',            1, '2026-12-03 15:00:00'),
  (2, 'DSP-00002-SALIDA',     'DESPACHO',   'Despacho DSP-00002',            1, '2026-12-04 09:00:00'),
  (3, 'DSP-00002-DEVOLUCION', 'DEVOLUCION', 'Devolución despacho DSP-00002', 1, '2026-12-04 16:30:00'),
  (4, 'DSP-00003-SALIDA',     'DESPACHO',   'Despacho DSP-00003',            1, '2026-12-06 08:15:00');

INSERT IGNORE INTO movimientos (id, fecha, tipo, concepto, producto_id, producto_codigo, producto_nombre, bodega_id, cantidad, saldo, referencia, usuario, operacion_clave) VALUES
  (19, '2026-12-03 15:00:00', 'SALIDA',  'DESPACHO',   1, 'ARR-500', 'Arroz 500 g',        1, 40, 190, 'Despacho DSP-00001',            'auxiliar',      'DSP-00001-SALIDA'),
  (20, '2026-12-03 15:00:00', 'SALIDA',  'DESPACHO',   2, 'ACE-1L',  'Aceite 1 litro',     1, 20, 130, 'Despacho DSP-00001',            'auxiliar',      'DSP-00001-SALIDA'),
  (21, '2026-12-04 09:00:00', 'SALIDA',  'DESPACHO',   2, 'ACE-1L',  'Aceite 1 litro',     1, 10, 120, 'Despacho DSP-00002',            'auxiliar',      'DSP-00002-SALIDA'),
  (22, '2026-12-04 16:30:00', 'ENTRADA', 'DEVOLUCION', 2, 'ACE-1L',  'Aceite 1 litro',     1, 10, 130, 'Devolución despacho DSP-00002', 'transportador', 'DSP-00002-DEVOLUCION'),
  (23, '2026-12-06 08:15:00', 'SALIDA',  'DESPACHO',   1, 'ARR-500', 'Arroz 500 g',        1, 30, 160, 'Despacho DSP-00003',            'auxiliar',      'DSP-00003-SALIDA'),
  (24, '2026-12-06 08:15:00', 'SALIDA',  'DESPACHO',   3, 'DET-1K',  'Detergente 1 kg',    1,  5,  20, 'Despacho DSP-00003',            'auxiliar',      'DSP-00003-SALIDA');
