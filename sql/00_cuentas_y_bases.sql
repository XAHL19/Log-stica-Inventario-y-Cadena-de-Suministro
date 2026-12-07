-- ============================================================================
-- PASO 0 - Se ejecuta UNA sola vez, con el usuario administrador (root) de MariaDB.
--
-- Crea un esquema (base de datos) por cada microservicio y una cuenta por servicio.
-- Cada cuenta solo tiene permisos sobre SU esquema, de modo que un servicio NO puede
-- leer ni modificar las tablas de otro: la unica puerta entre servicios es su API HTTP.
--
--   Servicio             Esquema                 Cuenta           Clave de laboratorio
--   usuarios-service     logistica_usuarios      svc_usuarios     lab_usuarios_2026
--   catalogo-service     logistica_catalogo      svc_catalogo     lab_catalogo_2026
--   inventario-service   logistica_inventario    svc_inventario   lab_inventario_2026
--   despachos-service    logistica_despachos     svc_despachos    lab_despachos_2026
--
-- Las claves son EXCLUSIVAS de laboratorio (no son claves reales). Si las cambia aqui,
-- cambielas tambien en el application.properties de cada servicio o con las variables
-- de entorno <SERVICIO>_DB_CLAVE (ver README).
--
-- Cada cuenta se crea para 'localhost' y '127.0.0.1' porque, segun la configuracion de
-- MariaDB, una conexion TCP local se identifica con uno u otro nombre.
-- CREATE OR REPLACE USER deja el script repetible: vuelve a dejar la cuenta como aqui se define.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS logistica_usuarios   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS logistica_catalogo   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS logistica_inventario CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS logistica_despachos  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- usuarios-service
CREATE OR REPLACE USER 'svc_usuarios'@'localhost' IDENTIFIED BY 'lab_usuarios_2026';
CREATE OR REPLACE USER 'svc_usuarios'@'127.0.0.1' IDENTIFIED BY 'lab_usuarios_2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_usuarios.* TO 'svc_usuarios'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_usuarios.* TO 'svc_usuarios'@'127.0.0.1';

-- catalogo-service
CREATE OR REPLACE USER 'svc_catalogo'@'localhost' IDENTIFIED BY 'lab_catalogo_2026';
CREATE OR REPLACE USER 'svc_catalogo'@'127.0.0.1' IDENTIFIED BY 'lab_catalogo_2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_catalogo.* TO 'svc_catalogo'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_catalogo.* TO 'svc_catalogo'@'127.0.0.1';

-- inventario-service
CREATE OR REPLACE USER 'svc_inventario'@'localhost' IDENTIFIED BY 'lab_inventario_2026';
CREATE OR REPLACE USER 'svc_inventario'@'127.0.0.1' IDENTIFIED BY 'lab_inventario_2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_inventario.* TO 'svc_inventario'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_inventario.* TO 'svc_inventario'@'127.0.0.1';

-- despachos-service
CREATE OR REPLACE USER 'svc_despachos'@'localhost' IDENTIFIED BY 'lab_despachos_2026';
CREATE OR REPLACE USER 'svc_despachos'@'127.0.0.1' IDENTIFIED BY 'lab_despachos_2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_despachos.* TO 'svc_despachos'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON logistica_despachos.* TO 'svc_despachos'@'127.0.0.1';

FLUSH PRIVILEGES;
