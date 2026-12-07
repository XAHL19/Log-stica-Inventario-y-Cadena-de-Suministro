-- ============================================================================
-- despachos-service  ·  datos FICTICIOS de demostracion (ejecutar despues de 01_esquema.sql)
-- Cuatro despachos, uno en cada situacion interesante. Las salidas y la devolucion de los tres primeros ya estan
-- reflejadas en el kardex de inventario (ver sql/inventario/02_datos_demo.sql), con las claves de operacion
-- DSP-00001-SALIDA, DSP-00002-SALIDA, DSP-00002-DEVOLUCION y DSP-00003-SALIDA.
--
--   DSP-00001  ENTREGADO   Supermercado La Bahia   bodega 1   40 arroz + 20 aceite
--   DSP-00002  DEVUELTO    Tienda Don Pedro        bodega 1   10 aceite (el cliente no estaba)
--   DSP-00003  EN_RUTA     Supermercado La Bahia   bodega 1   30 arroz + 5 detergente
--   DSP-00004  PENDIENTE   Tienda Don Pedro        bodega 2   50 arroz + 10 detergente  (aun no sale de la bodega)
--
-- El transportador es el usuario 4 de usuarios-service (cuenta "transportador"). Los precios son los de venta del
-- catalogo y el IVA es el 19 %. INSERT IGNORE con ids fijos: se puede ejecutar varias veces sin duplicar nada.
-- ============================================================================
USE logistica_despachos;

INSERT IGNORE INTO consecutivos (prefijo, ultimo) VALUES ('DSP', 4);

INSERT IGNORE INTO despachos (id, numero, fecha, cliente_id, cliente_nombre, bodega_id, bodega_nombre, direccion_entrega,
                              transportador_id, transportador_login, transportador_nombre, vehiculo, numero_guia, observacion,
                              estado, operacion_pendiente, motivo_devolucion, subtotal, iva, total, usuario,
                              fecha_creacion, fecha_salida, fecha_entrega) VALUES
  (1, 'DSP-00001', '2026-12-03', 1, 'Supermercado La Bahía', 1, 'Bodega Puerto', 'Barrio Centro, calle 5 #4-12, Buenaventura',
      4, 'transportador', 'Tomás Transportador', 'SXA-482', 'GU-2026-0001', 'Pedido semanal del supermercado',
      'ENTREGADO', NULL, NULL, 296000.00, 56240.00, 352240.00, 'coordinador',
      '2026-12-03 14:00:00', '2026-12-03 15:00:00', '2026-12-04 10:00:00'),
  (2, 'DSP-00002', '2026-12-04', 2, 'Tienda Don Pedro', 1, 'Bodega Puerto', 'Barrio La Playita #8-20, Buenaventura',
      4, 'transportador', 'Tomás Transportador', 'SXA-482', 'GU-2026-0002', NULL,
      'DEVUELTO', NULL, 'El cliente no se encontraba en la dirección de entrega', 98000.00, 18620.00, 116620.00, 'coordinador',
      '2026-12-04 08:30:00', '2026-12-04 09:00:00', NULL),
  (3, 'DSP-00003', '2026-12-05', 1, 'Supermercado La Bahía', 1, 'Bodega Puerto', 'Barrio Centro, calle 5 #4-12, Buenaventura',
      4, 'transportador', 'Tomás Transportador', 'SXA-482', NULL, 'Entregar antes del mediodía',
      'EN_RUTA', NULL, NULL, 117500.00, 22325.00, 139825.00, 'coordinador',
      '2026-12-05 09:30:00', '2026-12-06 08:15:00', NULL),
  (4, 'DSP-00004', '2026-12-06', 2, 'Tienda Don Pedro', 2, 'Centro de distribución Cali', 'Carrera 10 #20-30, Cali',
      4, 'transportador', 'Tomás Transportador', NULL, NULL, NULL,
      'PENDIENTE', NULL, NULL, 210000.00, 39900.00, 249900.00, 'coordinador',
      '2026-12-06 16:00:00', NULL, NULL);

INSERT IGNORE INTO detalle_despacho (id, despacho_id, producto_id, producto_codigo, producto_nombre, cantidad, precio_unitario, subtotal) VALUES
  (1, 1, 1, 'ARR-500', 'Arroz 500 g',      40, 2500.00, 100000.00),
  (2, 1, 2, 'ACE-1L',  'Aceite 1 litro',   20, 9800.00, 196000.00),
  (3, 2, 2, 'ACE-1L',  'Aceite 1 litro',   10, 9800.00,  98000.00),
  (4, 3, 1, 'ARR-500', 'Arroz 500 g',      30, 2500.00,  75000.00),
  (5, 3, 3, 'DET-1K',  'Detergente 1 kg',   5, 8500.00,  42500.00),
  (6, 4, 1, 'ARR-500', 'Arroz 500 g',      50, 2500.00, 125000.00),
  (7, 4, 3, 'DET-1K',  'Detergente 1 kg',  10, 8500.00,  85000.00);

INSERT IGNORE INTO seguimiento_despacho (id, despacho_id, estado, fecha, usuario, detalle) VALUES
  (1, 1, 'PENDIENTE', '2026-12-03 14:00:00', 'coordinador',   'Orden creada. Transportador: Tomás Transportador'),
  (2, 1, 'EN_RUTA',   '2026-12-03 15:00:00', 'auxiliar',      'Salió de Bodega Puerto'),
  (3, 1, 'ENTREGADO', '2026-12-04 10:00:00', 'transportador', 'Entregado al cliente'),
  (4, 2, 'PENDIENTE', '2026-12-04 08:30:00', 'coordinador',   'Orden creada. Transportador: Tomás Transportador'),
  (5, 2, 'EN_RUTA',   '2026-12-04 09:00:00', 'auxiliar',      'Salió de Bodega Puerto'),
  (6, 2, 'DEVUELTO',  '2026-12-04 16:30:00', 'transportador', 'Devuelto: El cliente no se encontraba en la dirección de entrega. La mercancía regresó a Bodega Puerto'),
  (7, 3, 'PENDIENTE', '2026-12-05 09:30:00', 'coordinador',   'Orden creada. Transportador: Tomás Transportador'),
  (8, 3, 'EN_RUTA',   '2026-12-06 08:15:00', 'auxiliar',      'Salió de Bodega Puerto'),
  (9, 4, 'PENDIENTE', '2026-12-06 16:00:00', 'coordinador',   'Orden creada. Transportador: Tomás Transportador');
