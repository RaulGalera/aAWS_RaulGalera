-- ============================================================================
--  aJWT · Tabla de usuarios de la API (MySQL 8.0 / MariaDB 10.11)
--  Ejecutar UNA vez en la instancia, con el esquema ya creado (aAWS):
--      sudo mysql biblioteca < ~/sql/05_usuarios_api.sql
--  No contiene contraseñas: los hashes los genera la API con BCrypt.
--  biblioteca_app ya tiene SELECT, INSERT, UPDATE y DELETE sobre biblioteca.*
-- ============================================================================

CREATE TABLE usuario (
    id             INT          NOT NULL AUTO_INCREMENT,
    email          VARCHAR(160) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,          -- BCrypt: 60 caracteres
    rol            VARCHAR(20)  NOT NULL,
    socio_id       INT          NULL,
    fecha_alta     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_usuario        PRIMARY KEY (id),
    CONSTRAINT uq_usuario_email  UNIQUE (email),
    CONSTRAINT uq_usuario_socio  UNIQUE (socio_id),  -- una cuenta por socio
    CONSTRAINT fk_usuario_socio  FOREIGN KEY (socio_id) REFERENCES socio (id)
        ON DELETE CASCADE,                            -- baja del socio = baja de su cuenta
    CONSTRAINT ck_usuario_rol    CHECK (rol IN ('SOCIO', 'BIBLIOTECARIO'))
    -- La regla «SOCIO con socio_id, BIBLIOTECARIO sin él» la aplica UsuarioServicio.
    -- MySQL no admite un CHECK sobre una columna con ON DELETE CASCADE (error 3823).
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- Verificación
SHOW CREATE TABLE usuario;
SELECT COUNT(*) AS usuarios FROM usuario;   -- 0: el bibliotecario lo crea la API al arrancar
