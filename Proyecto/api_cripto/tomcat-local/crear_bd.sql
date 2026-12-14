-- crear_bd.sql  (solo para correr SIN Docker)
-- Crea la base de datos "cripto" en tu MariaDB local. Después ejecuta
-- db/init/01_esquema.sql y db/init/02_cifrado.sql (ver COMO_CORRER.md).
CREATE DATABASE IF NOT EXISTS cripto CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- Para poder guardar imágenes grandes (también ponlo en my.ini para que sea permanente)
SET GLOBAL max_allowed_packet = 268435456;
