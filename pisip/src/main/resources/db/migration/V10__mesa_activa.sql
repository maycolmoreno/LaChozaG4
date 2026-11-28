-- Eliminacion logica de mesas, separada del estado libre/ocupada (mesa.estado).
-- Antes, 'eliminar' dejaba estado = false, igual que una mesa ocupada.
ALTER TABLE mesa ADD COLUMN activa BOOLEAN NOT NULL DEFAULT TRUE;
