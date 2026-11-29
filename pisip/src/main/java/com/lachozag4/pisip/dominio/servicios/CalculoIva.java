package com.lachozag4.pisip.dominio.servicios;

/**
 * IVA cuando el precio YA lo incluye (caso de este negocio): se saca la base dividiendo para (1 + tarifa).
 * Todo se redondea a centavos.
 */
public final class CalculoIva {

	/** Tarifa general vigente, usada si un producto no trae tarifa. */
	public static final double TARIFA_GENERAL = 15.0;

	private CalculoIva() {
	}

	public static double redondear(double valor) {
		return Math.round(valor * 100.0) / 100.0;
	}

	/** Valor sin IVA de un importe que ya incluye IVA. */
	public static double base(double importeConIva, double tarifa) {
		return redondear(importeConIva / (1 + tarifa / 100.0));
	}

	/** IVA contenido en un importe que ya lo incluye. */
	public static double iva(double importeConIva, double tarifa) {
		return redondear(redondear(importeConIva) - base(importeConIva, tarifa));
	}
}
