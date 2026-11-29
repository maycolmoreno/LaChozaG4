package com.lachozag4.pisip.dominio.entidades;

import java.time.LocalDateTime;

/** Factura electronica emitida al SRI. */
public record Factura(
		int idfactura,
		int idcuenta,
		String establecimiento,
		String puntoEmision,
		int secuencial,
		String claveAcceso,
		int ambiente,
		String estado,
		LocalDateTime fechaEmision,
		String tipoIdentificacion,
		String identificacion,
		String razonSocial,
		String email,
		String direccion,
		double subtotal,
		double iva,
		double total,
		String xml,
		String numeroAutorizacion,
		LocalDateTime fechaAutorizacion,
		String mensajes,
		String usuario) {

	/** Guardada y firmada, aun no enviada. */
	public static final String PENDIENTE = "PENDIENTE";
	/** El SRI la recibio y falta su autorizacion. */
	public static final String ENVIADA = "ENVIADA";
	public static final String AUTORIZADA = "AUTORIZADA";
	/** El SRI la devolvio o no la autorizo: hay que emitir una nueva. */
	public static final String RECHAZADA = "RECHAZADA";
	/** No se pudo hablar con el SRI: se puede reintentar. */
	public static final String ERROR = "ERROR";

	/** Numero legible: 001-001-000000123. */
	public String numero() {
		return establecimiento + "-" + puntoEmision + "-" + String.format("%09d", secuencial);
	}

	/** Cuenta como factura vigente de la cuenta (una RECHAZADA permite emitir otra). */
	public boolean vigente() {
		return !RECHAZADA.equals(estado);
	}

	public Factura conId(int nuevoId) {
		return new Factura(nuevoId, idcuenta, establecimiento, puntoEmision, secuencial, claveAcceso, ambiente, estado,
				fechaEmision, tipoIdentificacion, identificacion, razonSocial, email, direccion, subtotal, iva, total, xml,
				numeroAutorizacion, fechaAutorizacion, mensajes, usuario);
	}

	public Factura conResultado(String nuevoEstado, String autorizacion, LocalDateTime fechaAut, String textoMensajes) {
		return new Factura(idfactura, idcuenta, establecimiento, puntoEmision, secuencial, claveAcceso, ambiente,
				nuevoEstado, fechaEmision, tipoIdentificacion, identificacion, razonSocial, email, direccion, subtotal, iva,
				total, xml, autorizacion != null ? autorizacion : numeroAutorizacion,
				fechaAut != null ? fechaAut : fechaAutorizacion, textoMensajes, usuario);
	}
}
