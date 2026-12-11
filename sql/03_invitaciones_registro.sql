-- Aplicar antes de desplegar el nuevo backend, con respaldo previo de PostgreSQL.
BEGIN;
CREATE TABLE IF NOT EXISTS public.invitacion_registro (
    codigo_hash VARCHAR(64) PRIMARY KEY,
    correo VARCHAR(180) NOT NULL,
    rol VARCHAR(25) NOT NULL CHECK (rol IN ('DOCENTE','APODERADO','ADMINISTRADOR')),
    creador_id BIGINT NOT NULL REFERENCES public.estudiantes(id) ON DELETE CASCADE,
    vence_en TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_invitacion_registro_vence ON public.invitacion_registro(vence_en);
COMMIT;
