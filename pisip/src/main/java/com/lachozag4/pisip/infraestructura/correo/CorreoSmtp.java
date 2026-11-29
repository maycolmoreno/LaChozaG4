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

	private static String causaRaiz(Throwable e) {
		Throwable t = e;
		while (t.getCause() != null && t.getCause() != t) t = t.getCause();
		return t.getMessage() != null ? t.getMessage() : e.getClass().getSimpleName();
	}
}
