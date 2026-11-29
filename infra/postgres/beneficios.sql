CREATE TABLE IF NOT EXISTS categorias (id UUID PRIMARY KEY, nombre VARCHAR(100) NOT NULL, CONSTRAINT uk_categoria_nombre UNIQUE(nombre));
CREATE TABLE IF NOT EXISTS beneficios (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 nombre VARCHAR(150) NOT NULL, descripcion VARCHAR(2000) NOT NULL,
 descuento NUMERIC(5,2) NOT NULL CHECK(descuento>0 AND descuento<=100),
 disponible BOOLEAN NOT NULL, categoria_id UUID,
 CONSTRAINT fk_beneficio_categoria FOREIGN KEY(categoria_id) REFERENCES categorias(id)
);
