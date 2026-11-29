-- Division de la cuenta por productos: cada pago puede ligarse a las unidades de pedido_detalle que paga.
-- Con esto cada linea tiene unidades pendientes (cantidad - pagadas) y cada comensal paga lo suyo.
-- Si se borra la linea (pedido pendiente editado) el pago se conserva: fk_detalle pasa a NULL.
CREATE TABLE IF NOT EXISTS pago_item (
    idpagoitem       SERIAL           PRIMARY KEY,
    fk_pago          INTEGER          NOT NULL REFERENCES pago(idpago) ON DELETE CASCADE,
    fk_detalle       INTEGER          NULL REFERENCES pedido_detalle(idpedidodetalle) ON DELETE SET NULL,
    producto         VARCHAR(200)     NOT NULL,
    cantidad         INTEGER          NOT NULL CHECK (cantidad > 0),
    precio_unitario  DOUBLE PRECISION NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_pago_item_detalle ON pago_item(fk_detalle);
CREATE INDEX IF NOT EXISTS idx_pago_item_pago ON pago_item(fk_pago);
