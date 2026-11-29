package com.lachozag4.pisip.dominio.servicios;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Clave de acceso de 49 digitos de un comprobante electronico del SRI:
 * fecha(8) + tipo de comprobante(2) + RUC(13) + ambiente(1) + serie(6) + secuencial(9) + codigo numerico(8)
 * + tipo de emision(1) + digito verificador (modulo 11).
 */
public final class ClaveAcceso {

	public static final String COD_FACTURA = "01";
	public static final String COD_NOTA_CREDITO = "04";
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("ddMMyyyy");
	private static final SecureRandom ALEATORIO = new SecureRandom();

	private ClaveAcceso() {
	}

	public static String generar(LocalDate fecha, String ruc, int ambiente, String establecimiento,
			String puntoEmision, int secuencial, String codigoNumerico) {
		return generar(COD_FACTURA, fecha, ruc, ambiente, establecimiento, puntoEmision, secuencial, codigoNumerico);
	}

	/** codDoc: 01 factura, 04 nota de credito. */
	public static String generar(String codDoc, LocalDate fecha, String ruc, int ambiente, String establecimiento,
			String puntoEmision, int secuencial, String codigoNumerico) {
		if (codDoc == null || !codDoc.matches("\\d{2}"))
			throw new IllegalArgumentException("El tipo de comprobante debe tener 2 dígitos");
		if (ruc == null || !ruc.matches("\\d{13}"))
			throw new IllegalArgumentException("El RUC debe tener 13 dígitos");
		if (ambiente != 1 && ambiente != 2)
			throw new IllegalArgumentException("El ambiente debe ser 1 (pruebas) o 2 (producción)");
		if (establecimiento == null || !establecimiento.matches("\\d{3}") || puntoEmision == null
				|| !puntoEmision.matches("\\d{3}"))
			throw new IllegalArgumentException("El establecimiento y el punto de emisión deben tener 3 dígitos");
		if (secuencial < 1 || secuencial > 999_999_999)
			throw new IllegalArgumentException("El secuencial debe estar entre 1 y 999999999");
		if (codigoNumerico == null || !codigoNumerico.matches("\\d{8}"))
			throw new IllegalArgumentException("El código numérico debe tener 8 dígitos");

		String base = fecha.format(FECHA) + codDoc + ruc + ambiente + establecimiento + puntoEmision
				+ String.format("%09d", secuencial) + codigoNumerico + "1";
		return base + digitoVerificador(base);
	}

	/** Modulo 11 con factores 2..7 de derecha a izquierda (10 se escribe 1, 11 se escribe 0). */
	public static int digitoVerificador(String cuarentaYOchoDigitos) {
		int suma = 0;
		int factor = 2;
		for (int i = cuarentaYOchoDigitos.length() - 1; i >= 0; i--) {
			suma += (cuarentaYOchoDigitos.charAt(i) - '0') * factor;
			factor = factor == 7 ? 2 : factor + 1;
		}
		int resultado = 11 - (suma % 11);
		if (resultado == 11)
			return 0;
		if (resultado == 10)
			return 1;
		return resultado;
	}

	public static boolean esValida(String clave) {
		return clave != null && clave.matches("\\d{49}")
				&& digitoVerificador(clave.substring(0, 48)) == clave.charAt(48) - '0';
	}

	/** Codigo numerico aleatorio de 8 digitos que forma parte de la clave. */
	public static String codigoNumericoAleatorio() {
		return String.format("%08d", ALEATORIO.nextInt(100_000_000));
	}
}
