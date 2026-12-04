-- Complementos sobre ConectaYA.sql. Es idempotente: se puede ejecutar varias veces.
-- No toca tus tablas salvo agregar la columna "titulo" a profesionales.

-- Título profesional que muestra la interfaz (ej: "Guía oficial de Turismo")
ALTER TABLE profesionales ADD COLUMN IF NOT EXISTS titulo VARCHAR(120);

-- Notificaciones (la campana de la interfaz); ConectaYA.sql no trae esta tabla
CREATE TABLE IF NOT EXISTS notificaciones (
    id_notificacion BIGSERIAL PRIMARY KEY,
    id_usuario BIGINT NOT NULL REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    texto TEXT NOT NULL,
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notificaciones_usuario
ON notificaciones(id_usuario, leida);
