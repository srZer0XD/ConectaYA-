ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS dni varchar(8) CHECK (dni ~ '^[0-9]{8}$');

-- Compatibilidad con las cuentas ficticias de la versión anterior.
-- Ajusta únicamente el teléfono compartido por esas tres cuentas de demostración.
UPDATE usuarios u SET telefono = d.telefono
FROM (VALUES ('rosa@conectaya.com','987000112'), ('mario@conectaya.com','987000113'),
             ('lucia@conectaya.com','987000114')) d(email,telefono)
WHERE u.email=d.email AND u.telefono='987000111'
  AND NOT EXISTS (SELECT 1 FROM usuarios otro WHERE otro.telefono=d.telefono);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM usuarios GROUP BY lower(email) HAVING count(*) > 1)
       OR EXISTS (SELECT 1 FROM usuarios WHERE nullif(regexp_replace(telefono,'[^0-9]','','g'),'') IS NOT NULL
                  GROUP BY regexp_replace(telefono,'[^0-9]','','g') HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Hay correos o teléfonos duplicados en usuarios. Resuelve los duplicados antes de instalar las mejoras.';
    END IF;
END;
$$;
CREATE UNIQUE INDEX IF NOT EXISTS usuarios_dni_unico ON usuarios(dni);
CREATE UNIQUE INDEX IF NOT EXISTS usuarios_correo_unico ON usuarios(lower(email));
CREATE UNIQUE INDEX IF NOT EXISTS usuarios_telefono_unico
  ON usuarios ((nullif(regexp_replace(telefono,'[^0-9]','','g'),'')));

CREATE TABLE IF NOT EXISTS fotos_servicio (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    servicio bigint NOT NULL REFERENCES servicios(id_servicio) ON DELETE CASCADE,
    posicion smallint NOT NULL CHECK (posicion BETWEEN 0 AND 6),
    tipo text NOT NULL,
    contenido bytea NOT NULL,
    UNIQUE (servicio, posicion) DEFERRABLE INITIALLY DEFERRED
);
CREATE TABLE IF NOT EXISTS fotos_usuario (
    usuario bigint PRIMARY KEY REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    id uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    tipo text NOT NULL,
    contenido bytea NOT NULL
);
