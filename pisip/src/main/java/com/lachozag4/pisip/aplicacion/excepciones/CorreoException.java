package com.lachozag4.pisip.aplicacion.excepciones;

/** No se pudo enviar un correo (servidor SMTP caido, credenciales incorrectas, direccion rechazada...). */
public class CorreoException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public CorreoException(String message, Throwable cause) {
		super(message, cause);
	}

	public CorreoException(String message) {
		super(message);
	}
}
