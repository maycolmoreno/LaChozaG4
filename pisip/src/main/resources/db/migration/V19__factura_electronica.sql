-- Facturas electronicas emitidas al SRI.
CREATE TABLE factura (
    idfactura            SERIAL PRIMARY KEY,
    idcuenta             INTEGER NOT NULL REFERENCES cuenta (idcuenta),
    establecimiento      VARCHAR(3)  NOT NULL,
    punto_emision        VARCHAR(3)  NOT NULL,
    secuencial           INTEGER     NOT NULL,
    clave_acceso         VARCHAR(49) NOT NULL UNIQUE,
    ambiente             SMALLINT    NOT NULL,
    estado               VARCHAR(20) NOT NULL,
    fecha_emision        TIMESTAMP   NOT NULL,
    tipo_identificacion  VARCHAR(2)  NOT NULL,
    identificacion       VARCHAR(20) NOT NULL,
    razon_social         VARCHAR(300) NOT NULL,
    email                VARCHAR(150),
    direccion            VARCHAR(300),
    subtotal             DOUBLE PRECISION NOT NULL,
    iva                  DOUBLE PRECISION NOT NULL,
    total                DOUBLE PRECISION NOT NULL,
    xml                  TEXT,
    numero_autorizacion  VARCHAR(49),
    fecha_autorizacion   TIMESTAMP,
    mensajes             TEXT,
    usuario              VARCHAR(100),
    CONSTRAINT factura_numero_unico UNIQUE (ambiente, establecimiento, punto_emision, secuencial)
);

CREATE INDEX idx_factura_cuenta ON factura (idcuenta);
CREATE INDEX idx_factura_fecha ON factura (fecha_emision);

-- Ultimo secuencial usado por ambiente y punto de emision (se incrementa de forma atomica).
CREATE TABLE secuencial_factura (
    ambiente         SMALLINT NOT NULL,
    establecimiento  VARCHAR(3) NOT NULL,
    punto_emision    VARCHAR(3) NOT NULL,
    ultimo           INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (ambiente, establecimiento, punto_emision)
);
