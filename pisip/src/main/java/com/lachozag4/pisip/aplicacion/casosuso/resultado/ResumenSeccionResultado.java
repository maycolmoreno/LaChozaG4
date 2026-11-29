package com.lachozag4.pisip.aplicacion.casosuso.resultado;

/** Ventas de una seccion del negocio (categoria: Restaurante, Piscina, Heladeria...) en el reporte diario. */
public record ResumenSeccionResultado(
		int idCategoria,
		String nombreSeccion,
		int cantidadVendida,
		double totalVendido) {
}
