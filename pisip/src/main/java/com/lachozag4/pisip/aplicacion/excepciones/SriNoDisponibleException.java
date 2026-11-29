package com.lachozag4.pisip.aplicacion.excepciones;

/** El SRI no respondio (sin red, tiempo agotado o error del servidor): la factura queda pendiente de reintento. */
public class SriNoDisponibleException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SriNoDisponibleException(String message, Throwable cause) {
		super(message, cause);
	}

	public SriNoDisponibleException(String message) {
		super(message);
	}
}
