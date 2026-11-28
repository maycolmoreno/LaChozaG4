-- Productos que son servicios (ej. ingreso a la piscina): sin inventario y sin cocina.
ALTER TABLE producto ADD COLUMN controla_stock BOOLEAN NOT NULL DEFAULT TRUE;

-- Categoria y tarifas de piscina (idempotente).
INSERT INTO categoria (nombre, descripcion, estado)
SELECT 'Piscina', 'Ingreso a la piscina', TRUE
WHERE NOT EXISTS (SELECT 1 FROM categoria WHERE nombre = 'Piscina');

INSERT INTO producto (nombre, precio, stock_actual, descripcion, estado, fk_categoria_id, controla_stock)
SELECT 'Entrada adulto', 2.0, 0, 'Ingreso a la piscina - adulto', TRUE, c.idcategoria, FALSE
FROM categoria c
WHERE c.nombre = 'Piscina'
  AND NOT EXISTS (SELECT 1 FROM producto p WHERE p.nombre = 'Entrada adulto' AND p.fk_categoria_id = c.idcategoria);

INSERT INTO producto (nombre, precio, stock_actual, descripcion, estado, fk_categoria_id, controla_stock)
SELECT 'Entrada niño', 1.0, 0, 'Ingreso a la piscina - niño', TRUE, c.idcategoria, FALSE
FROM categoria c
WHERE c.nombre = 'Piscina'
  AND NOT EXISTS (SELECT 1 FROM producto p WHERE p.nombre = 'Entrada niño' AND p.fk_categoria_id = c.idcategoria);
