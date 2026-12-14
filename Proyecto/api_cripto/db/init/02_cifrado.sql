-- =====================================================================
-- 02_cifrado.sql
-- Columnas extra de imagenes_cifradas que usa el módulo de cifrado.
-- Se puede ejecutar varias veces sin error (ADD COLUMN IF NOT EXISTS).
-- En una BD que ya existe, ejecútalo a mano (ver README, "Opción B").
-- =====================================================================

ALTER TABLE imagenes_cifradas
  -- PIXELES: se cifran los bytes RGB (la imagen cifrada se puede visualizar)
  -- ARCHIVO: se cifra el archivo completo tal cual (BMP/PNG/JPG)
  ADD COLUMN IF NOT EXISTS contenido        ENUM('PIXELES','ARCHIVO') NOT NULL DEFAULT 'PIXELES' AFTER iv,
  ADD COLUMN IF NOT EXISTS parametros       VARCHAR(64)               NULL     AFTER contenido,   -- p. ej. n=3 (Hill), bits=1024 (RSA)
  ADD COLUMN IF NOT EXISTS nombre_original  VARCHAR(255)              NULL     AFTER parametros,
  ADD COLUMN IF NOT EXISTS tamano_plano     BIGINT                    NULL     AFTER tamano_bytes, -- bytes antes de cifrar
  ADD COLUMN IF NOT EXISTS sha256_plano     CHAR(64)                  NULL     AFTER tamano_plano; -- para validar el descifrado
