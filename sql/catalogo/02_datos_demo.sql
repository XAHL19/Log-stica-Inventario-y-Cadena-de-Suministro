-- ============================================================================
-- catalogo-service  ·  datos FICTICIOS de demostracion (ejecutar despues de 01_esquema.sql)
-- Los ids son fijos a proposito: inventario-service y despachos-service guardan estos ids
-- (producto 1..4, proveedor 1..2, cliente 1..2) en sus propios datos de demostracion.
-- INSERT IGNORE permite ejecutar el script varias veces sin duplicar nada.
-- ============================================================================
USE logistica_catalogo;

INSERT IGNORE INTO categorias (id, nombre, descripcion, activo) VALUES
  (1, 'Alimentos',  'Productos alimenticios no perecederos', TRUE),
  (2, 'Aseo',       'Productos de limpieza y aseo', TRUE),
  (3, 'Papelería',  'Útiles de oficina y papelería', TRUE);

INSERT IGNORE INTO productos (id, codigo, nombre, descripcion, categoria_id, unidad_medida,
                              precio_compra, precio_venta, stock_minimo, stock_maximo, activo) VALUES
  (1, 'ARR-500', 'Arroz 500 g',        'Paquete de arroz blanco', 1, 'UND',  1800.00,  2500.00, 50, 500, TRUE),
  (2, 'ACE-1L',  'Aceite 1 litro',     'Aceite vegetal',          1, 'LT',   7500.00,  9800.00, 30, 300, TRUE),
  (3, 'DET-1K',  'Detergente 1 kg',    'Detergente en polvo',     2, 'KG',   6200.00,  8500.00, 20, 200, TRUE),
  (4, 'RES-CAR', 'Resma papel carta',  'Resma de 500 hojas',      3, 'PAQ', 14000.00, 18500.00, 10, 100, TRUE);

INSERT IGNORE INTO proveedores (id, tipo_documento, numero_documento, razon_social, contacto, telefono, correo, direccion, ciudad, activo) VALUES
  (1, 'NIT', '900100200-1', 'Distribuidora del Pacífico S.A.S.', 'Área comercial',  '6022411111', 'ventas@pacifico.test',   'Calle 1 #2-3',      'Buenaventura', TRUE),
  (2, 'NIT', '800300400-5', 'Mayorista Valle Ltda.',             'Área de pedidos', '6023822222', 'pedidos@mayorista.test', 'Carrera 10 #20-30', 'Cali',         TRUE);

INSERT IGNORE INTO clientes (id, tipo_documento, numero_documento, nombres, telefono, correo, direccion, ciudad, activo) VALUES
  (1, 'NIT', '901500600-2', 'Supermercado La Bahía', '6022433333', 'compras@labahia.test',         'Barrio Centro, calle 5 #4-12', 'Buenaventura', TRUE),
  (2, 'CC',  '1112223334',  'Tienda Don Pedro',      '3001234567', 'tiendadonpedro@correo.test',  'Barrio La Playita #8-20',      'Buenaventura', TRUE);
