-- =====================================================================
-- 01_esquema.sql
-- Se ejecuta automáticamente SOLO la primera vez que se crea el volumen
-- de la base de datos (docker compose up con el volumen vacío).
-- Base de datos: cripto   (MYSQL_DATABASE en docker-compose.yml)
-- =====================================================================

-- ---------------------------------------------------------------------
-- Imágenes SIN cifrar
--   origen = ORIGINAL   -> la que subió el usuario
--   origen = DESCIFRADA -> la imagen recuperada después de descifrar
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS imagenes
(
  id_imagen       INT AUTO_INCREMENT PRIMARY KEY,
  nombre          VARCHAR(255)                       NOT NULL,
  formato         ENUM('bmp','png','jpg','jpeg')     NOT NULL,
  ancho           INT                                NOT NULL,   -- píxeles
  alto            INT                                NOT NULL,   -- píxeles
  tamano_bytes    BIGINT                             NOT NULL,   -- tamaño del archivo
  origen          ENUM('ORIGINAL','DESCIFRADA')      NOT NULL DEFAULT 'ORIGINAL',
  imagen          LONGBLOB                           NOT NULL,   -- archivo tal cual
  fecha_creacion  TIMESTAMP                          NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Imágenes CIFRADAS
--   Se guardan los bytes cifrados + los metadatos necesarios para
--   descifrar y reconstruir la imagen (dimensiones, formato, IV).
--   La LLAVE NO se guarda: el usuario la debe proporcionar al descifrar.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS imagenes_cifradas
(
  id_cifrada        INT AUTO_INCREMENT PRIMARY KEY,
  id_imagen         INT                                NULL,       -- imagen original (si existe)
  algoritmo         ENUM('HILL','DES','AES','RSA')     NOT NULL,
  modo              ENUM('ECB','CBC','CFB')            NULL,       -- NULL para RSA
  iv                VARBINARY(32)                      NULL,       -- vector de inicialización (CBC/CFB)
  formato_original  ENUM('bmp','png','jpg','jpeg')     NOT NULL,
  ancho             INT                                NOT NULL,
  alto              INT                                NOT NULL,
  tamano_bytes      BIGINT                             NOT NULL,   -- tamaño de los datos cifrados
  datos             LONGBLOB                           NOT NULL,   -- bytes cifrados
  fecha_creacion    TIMESTAMP                          NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cifrada_imagen FOREIGN KEY (id_imagen)
    REFERENCES imagenes (id_imagen) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
