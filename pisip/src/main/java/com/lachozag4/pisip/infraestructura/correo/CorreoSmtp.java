package com.lachozag4.pisip.infraestructura.correo;

import java.io.UnsupportedEncodingException;
import java.util.List;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/** Envio por SMTP. El servidor, el usuario y la clave se configuran en el servidor (variables MAIL_*). */
public class CorreoSmtp implements IEnviadorCorreo {

	private final JavaMailSender sender;
	private final String remitente;

	/** Arma el enviador con los datos del servidor. Sin servidor (host vacio) queda sin configurar. */
	public static CorreoSmtp desde(String host, int puerto, String usuario, String clave, String remitente) {
		String u = usuario == null ? "" : usuario.trim();
		org.springframework.mail.javamail.JavaMailSenderImpl sender = null;
		if (host != null && !host.isBlank()) {
			sender = new org.springframework.mail.javamail.JavaMailSenderImpl();
			sender.setHost(host.trim());
			sender.setPort(puerto);
			sender.setDefaultEncoding("UTF-8");
			if (!u.isEmpty()) {
				sender.setUsername(u);
				sender.setPassword(clave);
			}
			java.util.Properties p = sender.getJavaMailProperties();
			p.put("mail.smtp.auth", String.valueOf(!u.isEmpty()));
			if (puerto == 465) p.put("mail.smtp.ssl.enable", "true");
			else p.put("mail.smtp.starttls.enable", "true");
			p.put("mail.smtp.connectiontimeout", "10000");
			p.put("mail.smtp.timeout", "15000");
			p.put("mail.smtp.writetimeout", "15000");
		}
		return new CorreoSmtp(sender, remitente != null && !remitente.isBlank() ? remitente : u);
	}

	/** sender null = correo sin configurar. */
	public CorreoSmtp(JavaMailSender sender, String remitente) {
		this.sender = sender;
		this.remitente = remitente == null ? "" : remitente.trim();
	}

	@Override
	public boolean configurado() {
		return sender != null && !remitente.isEmpty();
	}

	@Override
	public void enviar(String nombreRemitente, String para, String asunto, String cuerpo, List<Adjunto> adjuntos) {
		if (!configurado())
			throw new CorreoException("El correo del servidor no está configurado");
		try {
			MimeMessage mensaje = sender.createMimeMessage();
			MimeMessageHelper h = new MimeMessageHelper(mensaje, true, "UTF-8");
			if (nombreRemitente == null || nombreRemitente.isBlank()) h.setFrom(remitente);
			else h.setFrom(remitente, nombreRemitente);
			h.setTo(para);
			h.setSubject(asunto);
			h.setText(cuerpo, false);
			for (Adjunto a : adjuntos == null ? List.<Adjunto>of() : adjuntos)
				h.addAttachment(a.nombre(), new ByteArrayResource(a.contenido()), a.tipoMime());
			sender.send(mensaje);
		} catch (MailException | MessagingException | UnsupportedEncodingException e) {
			throw new CorreoException("No se pudo enviar el correo: " + causaRaiz(e), e);
		}
	}

	/** Explica en palabras simples los fallos mas comunes al configurar un servidor de correo. */
	static String causaRaiz(Throwable e) {
		Throwable t = e;
		Throwable raiz = e;
		for (int i = 0; t != null && i < 10; i++, t = t.getCause()) {
			if (t instanceof java.net.UnknownHostException)
				return "no se encontró el servidor '" + t.getMessage() + "': revisa cómo está escrito";
			if (t instanceof jakarta.mail.AuthenticationFailedException)
				return "usuario o clave incorrectos (con Gmail usa una contraseña de aplicación, no tu clave normal)";
			if (t instanceof java.net.SocketTimeoutException)
				return "el servidor tardó demasiado en responder: revisa el servidor y el puerto";
			if (t instanceof java.net.ConnectException)
				return "no se pudo conectar al servidor: revisa el servidor y el puerto (587 o 465)";
			raiz = t;
		}
		return raiz.getMessage() != null ? raiz.getMessage() : e.getClass().getSimpleName();
	}
}
