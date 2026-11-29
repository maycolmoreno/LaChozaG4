-- La nota de credito guarda el numero de la factura que acredita (001-001-000000007) para mostrarlo en los listados.
ALTER TABLE nota_credito ADD COLUMN numero_factura VARCHAR(20) NOT NULL DEFAULT '';
ALTER TABLE nota_credito ALTER COLUMN numero_factura DROP DEFAULT;
