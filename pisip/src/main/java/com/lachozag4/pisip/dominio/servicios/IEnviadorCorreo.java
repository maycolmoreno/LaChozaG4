package com.lachozag4.pisip.dominio.servicios;

import java.util.List;

/** Puerto para enviar correos con archivos adjuntos. */
public interface IEnviadorCorreo {

	record Adjunto(String nombre, String tipoMime, byte[] contenido) {
	}

	/** true si el servidor tiene configurado el correo (servidor SMTP y remitente). */
	boolean configurado();

	/** Envia el correo en texto plano. Si falla lanza CorreoException. */
	void enviar(String nombreRemitente, String para, String asunto, String cuerpo, List<Adjunto> adjuntos);
}
