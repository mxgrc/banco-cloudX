CREATE TABLE IF NOT EXISTS inscripciones (
 id UUID PRIMARY KEY, usuario_sub VARCHAR(255) NOT NULL, beneficio_id UUID NOT NULL,
 fecha_inscripcion TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT uk_inscripcion_usuario_beneficio UNIQUE(usuario_sub,beneficio_id)
);
