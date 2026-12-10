-- MPAZ PRO 3 - Grupo 6
-- Migracion 01: roles y vinculacion de apoderados.
-- Aplicar una sola vez sobre el esquema anterior.
-- Ya aplicada en la base de datos RDS actual.

BEGIN;

ALTER TABLE public.estudiantes
    ADD COLUMN rol VARCHAR(25)
        NOT NULL DEFAULT 'ESTUDIANTE',
    ADD COLUMN apoderado_id BIGINT;

ALTER TABLE public.estudiantes
    ADD CONSTRAINT chk_estudiantes_rol
    CHECK (
        rol IN (
            'ESTUDIANTE',
            'DOCENTE',
            'APODERADO',
            'ADMINISTRADOR'
        )
    );

ALTER TABLE public.estudiantes
    ADD CONSTRAINT fk_estudiantes_apoderado
    FOREIGN KEY (apoderado_id)
    REFERENCES public.estudiantes(id)
    ON DELETE SET NULL;

CREATE INDEX idx_estudiantes_apoderado
    ON public.estudiantes(apoderado_id);

COMMIT;