-- Anulacion de pagos: el pago se conserva como registro y deja de contar en cuenta, caja y reportes.
ALTER TABLE pago ADD COLUMN anulado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE pago ADD COLUMN fecha_anulacion TIMESTAMP NULL;
ALTER TABLE pago ADD COLUMN usuario_anulacion VARCHAR(100) NULL;
ALTER TABLE pago ADD COLUMN motivo_anulacion VARCHAR(200) NULL;
