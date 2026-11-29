-- Registro del envio de la factura por correo al cliente.
ALTER TABLE factura ADD COLUMN correo_enviado TIMESTAMP;
ALTER TABLE factura ADD COLUMN correo_error   TEXT;
