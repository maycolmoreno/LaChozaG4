-- Firma electronica (.p12) y correo SMTP administrables desde el sistema (una sola fila cada uno).
-- Las claves se guardan CIFRADAS (AES-256-GCM) con una llave maestra que vive fuera de la base de datos.
CREATE TABLE firma_electronica (
    id             INTEGER PRIMARY KEY,
    archivo        BYTEA        NOT NULL,
    clave_cifrada  TEXT         NOT NULL,
    titular        VARCHAR(300) NOT NULL,
    valido_desde   DATE         NOT NULL,
    valido_hasta   DATE         NOT NULL,
    subida_por     VARCHAR(100),
    fecha          TIMESTAMP    NOT NULL,
    CONSTRAINT firma_una_fila CHECK (id = 1)
);

CREATE TABLE configuracion_correo (
    id              INTEGER PRIMARY KEY,
    host            VARCHAR(200) NOT NULL,
    puerto          INTEGER      NOT NULL,
    usuario         VARCHAR(200),
    clave_cifrada   TEXT,
    remitente       VARCHAR(200) NOT NULL,
    actualizado_por VARCHAR(100),
    fecha           TIMESTAMP    NOT NULL,
    CONSTRAINT correo_una_fila CHECK (id = 1)
);
