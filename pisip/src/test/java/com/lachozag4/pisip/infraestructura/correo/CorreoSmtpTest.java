package com.lachozag4.pisip.infraestructura.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo.Adjunto;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

class CorreoSmtpTest {

	/** Servidor de correo falso: guarda el mensaje armado en lugar de enviarlo. */
	static class SenderCapturador extends JavaMailSenderImpl {
		final List<MimeMessage> enviados = new ArrayList<>();
		boolean fallar;

		SenderCapturador() {
			setSession(Session.getInstance(new Properties()));
		}

		@Override
		public void send(MimeMessage mensaje) {
			if (fallar) throw new MailSendException("Connection refused");
			enviados.add(mensaje);
		}
	}

	@Test
	void armaElCorreoConRemitenteAsuntoYLosDosAdjuntos() throws Exception {
		var sender = new SenderCapturador();
		var correo = new CorreoSmtp(sender, "facturas@lachoza.ec");

		correo.enviar("La Choza", "cliente@correo.com", "Factura electrónica 001-001-000000007",
				"Estimado/a Juan Pérez, adjuntamos su factura.",
				List.of(new Adjunto("factura.pdf", "application/pdf", "%PDF-1.4 prueba".getBytes()),
						new Adjunto("factura.xml", "application/xml", "<autorizacion/>".getBytes())));

		assertThat(sender.enviados).hasSize(1);
		MimeMessage m = sender.enviados.get(0);
		m.saveChanges();
		assertThat(m.getFrom()[0].toString()).contains("facturas@lachoza.ec").contains("La Choza");
		assertThat(m.getAllRecipients()[0].toString()).isEqualTo("cliente@correo.com");
		assertThat(m.getSubject()).isEqualTo("Factura electrónica 001-001-000000007");

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		m.writeTo(out);
		String crudo = out.toString(java.nio.charset.StandardCharsets.ISO_8859_1);
		assertThat(crudo).contains("filename=factura.pdf").contains("filename=factura.xml")
				.contains("application/pdf").contains("application/xml");
	}

	@Test
	void sinServidorOSinRemitenteNoEstaConfigurado() {
		assertThat(new CorreoSmtp(null, "a@b.com").configurado()).isFalse();
		assertThat(new CorreoSmtp(new SenderCapturador(), " ").configurado()).isFalse();
		assertThat(new CorreoSmtp(new SenderCapturador(), "a@b.com").configurado()).isTrue();
		assertThatThrownBy(() -> new CorreoSmtp(null, "a@b.com").enviar(null, "x@y.com", "a", "b", List.of()))
				.isInstanceOf(CorreoException.class).hasMessageContaining("no está configurado");
	}

	@Test
	void siElServidorFallaDaUnErrorConElMotivo() {
		var sender = new SenderCapturador();
		sender.fallar = true;
		assertThatThrownBy(() -> new CorreoSmtp(sender, "a@b.com").enviar(null, "x@y.com", "a", "b", List.of()))
				.isInstanceOf(CorreoException.class).hasMessageContaining("Connection refused");
	}
}
