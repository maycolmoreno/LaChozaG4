package com.lachozag4.pisip.aplicacion.casosuso.resultado;

/** Linea de una cuenta con sus unidades por pagar: cantidad - pagadas (los pagos anulados no cuentan). */
public record ItemPendienteResultado(
		int iddetalle,
		int idpedido,
		String producto,
		int cantidad,
		int pagado,
		int pendiente,
		double precioUnitario) {
}
