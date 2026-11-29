package com.lachozag4.pisip.dominio.entidades;

import java.time.LocalDateTime;

/** Nota de credito electronica: acredita total o parcialmente una factura autorizada. */
public record NotaCredito(
		int idnota,
		int idfactura,
		/** Numero de la factura acreditada (001-001-000000007). */
		String numeroFactura,
		String establecimiento,
		String puntoEmision,
		int secuencial,
		String claveAcceso,
		int ambiente,
		String estado,
		LocalDateTime fechaEmision,
		String motivo,
		double subtotal,
		double iva,
		double total,
		String xml,
		String numeroAutorizacion,
		LocalDateTime fechaAutorizacion,
		String mensajes,
		String usuario,
		LocalDateTime correoEnviado,
		String correoError) {

	/** Numero legible: 001-001-000000003. */
	public String numero() {
		return establecimiento + "-" + puntoEmision + "-" + String.format("%09d", secuencial);
	}

	/** Cuenta como acreditacion vigente (una RECHAZADA no acredita nada). */
	public boolean vigente() {
		return !Factura.RECHAZADA.equals(estado);
	}

	public NotaCredito conId(int nuevoId) {
		return new NotaCredito(nuevoId, idfactura, numeroFactura, establecimiento, puntoEmision, secuencial, claveAcceso,
				ambiente, estado, fechaEmision, motivo, subtotal, iva, total, xml, numeroAutorizacion, fechaAutorizacion,
				mensajes, usuario, correoEnviado, correoError);
	}

	public NotaCredito conResultado(String nuevoEstado, String autorizacion, LocalDateTime fechaAut, String textoMensajes) {
		return new NotaCredito(idnota, idfactura, numeroFactura, establecimiento, puntoEmision, secuencial, claveAcceso,
				ambiente, nuevoEstado, fechaEmision, motivo, subtotal, iva, total, xml,
				autorizacion != null ? autorizacion : numeroAutorizacion, fechaAut != null ? fechaAut : fechaAutorizacion,
				textoMensajes, usuario, correoEnviado, correoError);
	}

	public NotaCredito conCorreo(LocalDateTime enviado, String error) {
		return new NotaCredito(idnota, idfactura, numeroFactura, establecimiento, puntoEmision, secuencial, claveAcceso,
				ambiente, estado, fechaEmision, motivo, subtotal, iva, total, xml, numeroAutorizacion, fechaAutorizacion,
				mensajes, usuario, enviado, error);
	}
}
