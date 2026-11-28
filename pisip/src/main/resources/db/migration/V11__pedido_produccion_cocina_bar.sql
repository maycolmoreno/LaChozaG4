-- Separacion cocina / barra: cada parte de un pedido registra cuando termino.
-- Un pedido mixto pasa a LISTO_PARA_ENTREGA cuando ambas partes estan listas.
ALTER TABLE pedido ADD COLUMN fecha_cocina_lista TIMESTAMP NULL;
ALTER TABLE pedido ADD COLUMN fecha_bar_lista TIMESTAMP NULL;
