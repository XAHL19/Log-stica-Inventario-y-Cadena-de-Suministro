-- ============================================================================
-- usuarios-service  ·  esquema logistica_usuarios
-- Tablas que POSEE este servicio: rol, usuarios, usuarios_roles.
-- Ningun otro servicio las lee: el resto del sistema pregunta por la API
-- (por ejemplo, despachos-service valida a un transportador con GET /api/usuarios/transportadores/{id}).
-- ============================================================================
USE logistica_usuarios;

CREATE TABLE IF NOT EXISTS rol (
  id BIGINT NOT NULL AUTO_INCREMENT,
  nombre VARCHAR(60) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS usuarios (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  login VARCHAR(50) NOT NULL UNIQUE,
  nombre VARCHAR(60),
  apellido VARCHAR(50),
  email VARCHAR(100) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,           -- hash BCrypt, nunca la clave en claro
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  -- Proteccion contra adivinar claves: tras N fallos seguidos la cuenta se bloquea un tiempo.
  intentos_fallidos INT NOT NULL DEFAULT 0,
  bloqueado_hasta DATETIME NULL,
  ultimo_acceso DATETIME NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_modificacion DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS usuarios_roles (
  usuarios_roles_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  usuario_id BIGINT NOT NULL,
  rol_id BIGINT NOT NULL,
  UNIQUE (usuario_id, rol_id),
  FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
  FOREIGN KEY (rol_id) REFERENCES rol(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ROLE_USER: usuario registrado que aun no tiene un rol asignado por el administrador.
INSERT IGNORE INTO rol (nombre) VALUES
  ('ROLE_ADMIN'),
  ('ROLE_COORDINADOR'),
  ('ROLE_AUXILIAR_BODEGA'),
  ('ROLE_TRANSPORTADOR'),
  ('ROLE_USER');
