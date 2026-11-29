-- La tarifa de IVA se mapea como double (igual que el precio): el tipo de la columna debe ser DOUBLE PRECISION.
ALTER TABLE producto ALTER COLUMN tarifa_iva TYPE DOUBLE PRECISION;
