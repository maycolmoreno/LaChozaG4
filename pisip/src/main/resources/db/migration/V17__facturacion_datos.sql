-- Datos para la facturacion electronica (SRI): emisor, tarifa de IVA por producto.
-- Los precios YA incluyen IVA; la tarifa sirve para desglosar base e impuesto.
ALTER TABLE producto ADD COLUMN tarifa_iva NUMERIC(5,2) NOT NULL DEFAULT 15;

ALTER TABLE negocio ADD COLUMN ruc              VARCHAR(13);
ALTER TABLE negocio ADD COLUMN razon_social     VARCHAR(200);
ALTER TABLE negocio ADD COLUMN direccion_matriz VARCHAR(300);
ALTER TABLE negocio ADD COLUMN establecimiento  VARCHAR(3) NOT NULL DEFAULT '001';
ALTER TABLE negocio ADD COLUMN punto_emision    VARCHAR(3) NOT NULL DEFAULT '001';
ALTER TABLE negocio ADD COLUMN leyenda_regimen  VARCHAR(100) NOT NULL DEFAULT 'Contribuyente Régimen RIMPE';
-- 1 = pruebas, 2 = produccion (codigos del SRI)
ALTER TABLE negocio ADD COLUMN ambiente         SMALLINT NOT NULL DEFAULT 1;
