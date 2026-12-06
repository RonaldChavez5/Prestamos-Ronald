-- Esquema de identidad, seguimiento y entrenamiento. Compatible con H2 (modo PostgreSQL) y PostgreSQL.
-- Alimentación y contenido agregan sus tablas en su propio módulo, sin compartir entidades.

CREATE TABLE IF NOT EXISTS usuarios (
    id          UUID PRIMARY KEY,
    nombre      VARCHAR(80)  NOT NULL,
    correo      VARCHAR(254) NOT NULL UNIQUE,
    hash_clave  VARCHAR(100) NOT NULL,
    rol         VARCHAR(10)  NOT NULL CHECK (rol IN ('COACH', 'ALUMNO')),
    creado      TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Un alumno tiene como máximo un coach vigente (la clave primaria lo garantiza).
CREATE TABLE IF NOT EXISTS asignaciones (
    alumno_id  UUID PRIMARY KEY REFERENCES usuarios (id) ON DELETE CASCADE,
    coach_id   UUID NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    desde      TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_asignaciones_coach ON asignaciones (coach_id);

CREATE TABLE IF NOT EXISTS ejercicios (
    id        UUID PRIMARY KEY,
    coach_id  UUID NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    nombre    VARCHAR(100) NOT NULL,
    grupo     VARCHAR(20)  NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ejercicios_coach ON ejercicios (coach_id, id);

CREATE TABLE IF NOT EXISTS rutinas (
    id         UUID PRIMARY KEY,
    coach_id   UUID NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    alumno_id  UUID NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    nombre     VARCHAR(100) NOT NULL,
    objetivo   VARCHAR(500) NOT NULL,
    dias       VARCHAR(80)  NOT NULL,
    version    BIGINT       NOT NULL CHECK (version >= 0)
);
CREATE INDEX IF NOT EXISTS idx_rutinas_alumno ON rutinas (alumno_id, id);

-- Entidades internas del agregado Rutina: se reemplazan junto con la raíz.
CREATE TABLE IF NOT EXISTS rutina_ejercicios (
    id                 UUID PRIMARY KEY,
    rutina_id          UUID NOT NULL REFERENCES rutinas (id) ON DELETE CASCADE,
    ejercicio_id       UUID NOT NULL REFERENCES ejercicios (id),
    orden              INT  NOT NULL,
    series             INT  NOT NULL,
    repeticiones       INT  NOT NULL,
    descanso_segundos  INT  NOT NULL,
    notas              VARCHAR(300) NOT NULL,
    CONSTRAINT uq_rutina_orden UNIQUE (rutina_id, orden),
    CONSTRAINT uq_rutina_ejercicio UNIQUE (rutina_id, ejercicio_id)
);
CREATE INDEX IF NOT EXISTS idx_rutina_ejercicios_ejercicio ON rutina_ejercicios (ejercicio_id);

CREATE TABLE IF NOT EXISTS planes_alimentacion (
    id UUID PRIMARY KEY,
    coach_id UUID NOT NULL REFERENCES usuarios(id),
    alumno_id UUID NOT NULL REFERENCES usuarios(id),
    version BIGINT NOT NULL CHECK (version >= 0),
    datos TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_planes_alumno ON planes_alimentacion (alumno_id, id);

CREATE TABLE IF NOT EXISTS contenido_ejercicios (
    ejercicio_id UUID PRIMARY KEY REFERENCES ejercicios(id) ON DELETE CASCADE,
    coach_id UUID NOT NULL REFERENCES usuarios(id),
    version BIGINT NOT NULL CHECK (version >= 0),
    datos TEXT NOT NULL
);

