package com.lachozag4.pisip.dominio.servicios;

/**
 * Valida y clasifica la identificacion de un cliente para facturar: cedula, RUC (persona natural, sociedad privada o
 * entidad publica), consumidor final y pasaporte. Los algoritmos son los modulos 10 y 11 publicados por el SRI.
 */
public final class IdentificacionEcuador {

	public enum Tipo { CEDULA, RUC, PASAPORTE, CONSUMIDOR_FINAL }

	public static final String CONSUMIDOR_FINAL = "9999999999999";

	private IdentificacionEcuador() {
	}

	/** Devuelve el tipo, o null si la identificacion no es valida. */
	public static Tipo clasificar(String identificacion) {
		if (identificacion == null) {
			return null;
		}
		String id = identificacion.trim();
		if (id.equals(CONSUMIDOR_FINAL)) {
			return Tipo.CONSUMIDOR_FINAL;
		}
		if (id.matches("\\d{10}")) {
			return cedulaValida(id) ? Tipo.CEDULA : null;
		}
		if (id.matches("\\d{13}")) {
			return rucValido(id) ? Tipo.RUC : null;
		}
		// Pasaporte u otro documento: alfanumerico de 5 a 20 caracteres
		return id.matches("[A-Za-z0-9]{5,20}") && !id.matches("\\d+") ? Tipo.PASAPORTE : null;
	}

	public static boolean cedulaValida(String c) {
		if (c == null || !c.matches("\\d{10}")) {
			return false;
		}
		int provincia = Integer.parseInt(c.substring(0, 2));
		if ((provincia < 1 || provincia > 24) && provincia != 30) {
			return false;
		}
		int tercero = c.charAt(2) - '0';
		if (tercero > 5) {
			return false;
		}
		int suma = 0;
		for (int i = 0; i < 9; i++) {
			int v = (c.charAt(i) - '0') * (i % 2 == 0 ? 2 : 1);
			suma += v > 9 ? v - 9 : v;
		}
		int verificador = (10 - suma % 10) % 10;
		return verificador == c.charAt(9) - '0';
	}

	public static boolean rucValido(String r) {
		if (r == null || !r.matches("\\d{13}")) {
			return false;
		}
		int provincia = Integer.parseInt(r.substring(0, 2));
		if ((provincia < 1 || provincia > 24) && provincia != 30) {
			return false;
		}
		int tercero = r.charAt(2) - '0';
		if (tercero <= 5) { // persona natural: cedula + establecimiento
			return cedulaValida(r.substring(0, 10)) && Integer.parseInt(r.substring(10)) >= 1;
		}
		if (tercero == 9) { // sociedad privada: modulo 11 sobre 9 digitos
			return modulo11(r, new int[] { 4, 3, 2, 7, 6, 5, 4, 3, 2 }, 9) && Integer.parseInt(r.substring(10)) >= 1;
		}
		if (tercero == 6) { // entidad publica: modulo 11 sobre 8 digitos
			return modulo11(r, new int[] { 3, 2, 7, 6, 5, 4, 3, 2 }, 8) && Integer.parseInt(r.substring(9)) >= 1;
		}
		return false;
	}

	private static boolean modulo11(String r, int[] coef, int posVerificador) {
		int suma = 0;
		for (int i = 0; i < coef.length; i++) {
			suma += (r.charAt(i) - '0') * coef[i];
		}
		int residuo = suma % 11;
		int digito = residuo == 0 ? 0 : 11 - residuo;
		return digito == r.charAt(posVerificador) - '0';
	}
}
