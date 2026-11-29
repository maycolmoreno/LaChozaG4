-- Propina: monto voluntario que paga el cliente junto con el pago. No forma parte del saldo de la cuenta
-- (no reduce lo que se debe), pero se registra por pago y entra en la caja y en los reportes.
ALTER TABLE pago ADD COLUMN propina DOUBLE PRECISION NOT NULL DEFAULT 0;
