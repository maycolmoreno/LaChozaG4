-- Ajustes del negocio: una sola fila por instalacion. Permite usar el mismo sistema para otros negocios
-- (heladeria, etc.) cambiando nombre, logo y textos sin tocar el codigo.
CREATE TABLE negocio (
    idnegocio        INTEGER PRIMARY KEY,
    nombre           VARCHAR(100) NOT NULL,
    tipo             VARCHAR(60)  NOT NULL DEFAULT 'Restaurante',
    logo_url         VARCHAR(300),
    simbolo_moneda   VARCHAR(5)   NOT NULL DEFAULT '$',
    pie_comprobante  VARCHAR(200),
    CONSTRAINT negocio_una_fila CHECK (idnegocio = 1)
);

INSERT INTO negocio (idnegocio, nombre, tipo, logo_url, simbolo_moneda, pie_comprobante)
VALUES (1, 'La Choza', 'Restaurante', '/assets/images/logolachoza.jpg', '$', 'Gracias por su visita');
