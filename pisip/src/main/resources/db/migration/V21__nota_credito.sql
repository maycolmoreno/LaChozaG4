-- Notas de credito electronicas (documento 04 del SRI): acreditan total o parcialmente una factura autorizada.

-- Cada tipo de comprobante (01 factura, 04 nota de credito) lleva su propia numeracion.
ALTER TABLE secuencial_factura ADD COLUMN tipo VARCHAR(2) NOT NULL DEFAULT '01';
ALTER TABLE secuencial_factura DROP CONSTRAINT secuencial_factura_pkey;
ALTER TABLE secuencial_factura ADD PRIMARY KEY (tipo, ambiente, establecimiento, punto_emision);

CREATE TABLE nota_credito (
    idnota               SERIAL PRIMARY KEY,
    idfactura            INTEGER NOT NULL REFERENCES factura (idfactura),
    establecimiento      VARCHAR(3)  NOT NULL,
    punto_emision        VARCHAR(3)  NOT NULL,
    secuencial           INTEGER     NOT NULL,
    clave_acceso         VARCHAR(49) NOT NULL UNIQUE,
    ambiente             SMALLINT    NOT NULL,
    estado               VARCHAR(20) NOT NULL,
    fecha_emision        TIMESTAMP   NOT NULL,
    motivo               VARCHAR(300) NOT NULL,
    subtotal             DOUBLE PRECISION NOT NULL,
    iva                  DOUBLE PRECISION NOT NULL,
    total                DOUBLE PRECISION NOT NULL,
    xml                  TEXT,
    numero_autorizacion  VARCHAR(49),
    fecha_autorizacion   TIMESTAMP,
    mensajes             TEXT,
    usuario              VARCHAR(100),
    correo_enviado       TIMESTAMP,
    correo_error         TEXT,
    CONSTRAINT nota_credito_numero_unico UNIQUE (ambiente, establecimiento, punto_emision, secuencial)
);

CREATE INDEX idx_nota_credito_factura ON nota_credito (idfactura);
CREATE INDEX idx_nota_credito_fecha ON nota_credito (fecha_emision);
