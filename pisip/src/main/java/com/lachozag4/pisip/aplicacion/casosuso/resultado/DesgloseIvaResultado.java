package com.lachozag4.pisip.aplicacion.casosuso.resultado;

import java.util.List;

/** IVA de una cuenta cuando los precios ya lo incluyen: un renglon por tarifa y los totales. */
public record DesgloseIvaResultado(List<Linea> lineas, double subtotalSinIva, double totalIva, double total) {

	public record Linea(double tarifa, double base, double iva, double total) {
	}
}
