package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Cliente;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Usuario;

/**
 * Venta de servicios (ej. ingreso a la piscina) cobrada en el momento en caja,
 * sin mesa ni cocina: crea pedido, cuenta y pago en una sola transaccion.
 */
public interface IVentaDirectaUseCase {

	/**
	 * @param cliente puede ser null (consumidor final)
	 * @return el pedido completado, ligado a una cuenta ya PAGADA
	 */
	Pedido registrar(Usuario usuario, Cliente cliente, List<PedidoDetalle> detalles, String metodo,
			String referencia);
}
