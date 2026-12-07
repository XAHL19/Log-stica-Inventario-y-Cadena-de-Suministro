-- ============================================================================
-- usuarios-service  ·  datos FICTICIOS de demostracion (ejecutar despues de 01_esquema.sql)
-- Un usuario por rol. Clave de todos: Demo2026*   (solo para laboratorio)
-- Los ids quedan 1..4 en este orden; despachos-service guarda el id del transportador (4).
-- ============================================================================
USE logistica_usuarios;

INSERT IGNORE INTO usuarios (login, nombre, apellido, email, password, enabled) VALUES
  ('admin',         'Ana',     'Administradora', 'admin@logistica.test',         '$2a$10$EXfTQRUfD3LwDEJKs9ChuOwHlSBgfTbfQ1NkXd6gf3LOjAt/ckqNe', TRUE),
  ('coordinador',   'Carlos',  'Coordinador',    'coordinador@logistica.test',   '$2a$10$EXfTQRUfD3LwDEJKs9ChuOwHlSBgfTbfQ1NkXd6gf3LOjAt/ckqNe', TRUE),
  ('auxiliar',      'Beatriz', 'Auxiliar',       'auxiliar@logistica.test',      '$2a$10$EXfTQRUfD3LwDEJKs9ChuOwHlSBgfTbfQ1NkXd6gf3LOjAt/ckqNe', TRUE),
  ('transportador', 'Tomás',   'Transportador',  'transportador@logistica.test', '$2a$10$EXfTQRUfD3LwDEJKs9ChuOwHlSBgfTbfQ1NkXd6gf3LOjAt/ckqNe', TRUE);

INSERT IGNORE INTO usuarios_roles (usuario_id, rol_id)
SELECT u.id, r.id FROM usuarios u JOIN rol r ON
  (u.login = 'admin'         AND r.nombre = 'ROLE_ADMIN') OR
  (u.login = 'coordinador'   AND r.nombre = 'ROLE_COORDINADOR') OR
  (u.login = 'auxiliar'      AND r.nombre = 'ROLE_AUXILIAR_BODEGA') OR
  (u.login = 'transportador' AND r.nombre = 'ROLE_TRANSPORTADOR');
