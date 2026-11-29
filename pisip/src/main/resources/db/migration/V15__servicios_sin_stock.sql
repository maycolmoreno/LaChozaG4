-- Un servicio (controla_stock = false, p. ej. la entrada a la piscina) no tiene inventario.
-- Antes de corregir el descuento de stock, enviar pedidos con servicios les restaba unidades y podian quedar
-- en negativo. Se normalizan a 0.
UPDATE producto SET stock_actual = 0 WHERE controla_stock = FALSE AND stock_actual <> 0;
