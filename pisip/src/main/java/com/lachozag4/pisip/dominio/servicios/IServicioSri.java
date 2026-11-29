package com.lachozag4.pisip.dominio.servicios;

import java.time.LocalDateTime;
import java.util.List;

/** Puerto hacia el SRI: firma el comprobante, lo envia y consulta su autorizacion. */
public interface IServicioSri {

	record MensajeSri(String identificador, String mensaje, String informacionAdicional, String tipo) {
		public String comoTexto() {
			StringBuilder sb = new StringBuilder();
			if (identificador != null && !identificador.isBlank()) sb.append('[').append(identificador).append("] ");
			if (mensaje != null) sb.append(mensaje);
			if (informacionAdicional != null && !informacionAdicional.isBlank()) sb.append(": ").append(informacionAdicional);
			return sb.toString();
		}
	}

	/** estado: RECIBIDA o DEVUELTA. */
	record RespuestaRecepcion(String estado, List<MensajeSri> mensajes) {
		public boolean recibida() {
			return "RECIBIDA".equalsIgnoreCase(estado);
		}
	}

	/** estado: AUTORIZADO, NO AUTORIZADO o EN PROCESO (o null si el SRI aun no tiene el comprobante). */
	record RespuestaAutorizacion(String estado, String numeroAutorizacion, LocalDateTime fechaAutorizacion,
			List<MensajeSri> mensajes) {
		public boolean autorizado() {
			return "AUTORIZADO".equalsIgnoreCase(estado);
		}
	}

	/** true si hay una firma electronica configurada para firmar. */
	boolean firmaConfigurada();

	/** Firma el XML de la factura (XAdES-BES). */
	String firmar(String xmlFactura);

	/** Envia el comprobante firmado al SRI. Si el SRI no responde lanza SriNoDisponibleException. */
	RespuestaRecepcion enviar(String xmlFirmado, int ambiente);

	/** Consulta si el SRI ya autorizo el comprobante. Si el SRI no responde lanza SriNoDisponibleException. */
	RespuestaAutorizacion consultarAutorizacion(String claveAcceso, int ambiente);
}
