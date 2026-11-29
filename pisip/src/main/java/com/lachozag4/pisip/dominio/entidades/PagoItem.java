package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;

/** Unidades de una linea de pedido que cubre un pago (division de la cuenta por productos). */
public class PagoItem implements Serializable {

	private static final long serialVersionUID = 1L;

	private final int iddetalle;
	private final String producto;
	private final int cantidad;
	private final double precioUnitario;

	public PagoItem(int iddetalle, String producto, int cantidad, double precioUnitario) {
		this.iddetalle = iddetalle;
		this.producto = producto;
		this.cantidad = cantidad;
		this.precioUnitario = precioUnitario;
	}

	public int getIddetalle() {
		return iddetalle;
	}

	public String getProducto() {
		return producto;
	}

	public int getCantidad() {
		return cantidad;
	}

	public double getPrecioUnitario() {
		return precioUnitario;
	}

	public double subtotal() {
		return cantidad * precioUnitario;
	}
}
