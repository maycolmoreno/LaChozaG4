package com.lachozag4.pisip.infraestructura.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo.Adjunto;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;

/** Envio de verdad por SMTP contra un servidor de correo de prueba (GreenMail) con usuario y clave. */
class CorreoSmtpRealTest {

    @RegisterExtension
    static GreenMailExtension servidor = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("facturas@lachoza.ec", "clave123"));

    private static CorreoSmtp correo(String clave) {
        return CorreoSmtp.desde("localhost", ServerSetupTest.SMTP.getPort(), "facturas@lachoza.ec", clave, null);
    }

    @Test
    void entregaElCorreoConLosAdjuntosIntactos() throws Exception {
        byte[] pdf = "%PDF-1.4 contenido de prueba con tildes: á é í ó ú ñ".getBytes("ISO-8859-1");
        byte[] xml = "<autorizacion><estado>AUTORIZADO</estado></autorizacion>".getBytes("UTF-8");

        correo("clave123").enviar("La Choza", "cliente@correo.com", "Factura electrónica 001-001-000000007 - La Choza",
                "Estimado/a Juan Pérez,\n\nAdjuntamos su factura.\n",
                List.of(new Adjunto("factura-001-001-000000007.pdf", "application/pdf", pdf),
                        new Adjunto("factura-001-001-000000007.xml", "application/xml", xml)));

        MimeMessage[] recibidos = servidor.getReceivedMessages();
        assertThat(recibidos).hasSize(1);
        MimeMessage m = recibidos[0];
        assertThat(m.getSubject()).isEqualTo("Factura electrónica 001-001-000000007 - La Choza");
        assertThat(m.getFrom()[0].toString()).contains("facturas@lachoza.ec").contains("La Choza");
        assertThat(m.getAllRecipients()[0].toString()).isEqualTo("cliente@correo.com");

        Map<String, byte[]> adjuntos = new HashMap<>();
        String texto = null;
        Multipart mp = (Multipart) m.getContent();
        for (int i = 0; i < mp.getCount(); i++) {
            BodyPart parte = mp.getBodyPart(i);
            if (parte.getFileName() != null) {
                try (InputStream in = parte.getInputStream()) {
                    adjuntos.put(parte.getFileName(), in.readAllBytes());
                }
            } else if (parte.getContent() instanceof String s) {
                texto = s;
            } else if (parte.getContent() instanceof Multipart interno) {
                // el texto viene dentro de una parte "related/alternative"
                for (int k = 0; k < interno.getCount(); k++)
                    if (interno.getBodyPart(k).getContent() instanceof String s) texto = s;
            }
        }
        assertThat(adjuntos).containsOnlyKeys("factura-001-001-000000007.pdf", "factura-001-001-000000007.xml");
        assertThat(adjuntos.get("factura-001-001-000000007.pdf")).isEqualTo(pdf);
        assertThat(adjuntos.get("factura-001-001-000000007.xml")).isEqualTo(xml);
        assertThat(texto).contains("Juan Pérez");
    }

    @Test
    void conUnaClaveIncorrectaDaUnErrorSinEnviarNada() {
        assertThatThrownBy(() -> correo("clave-mala").enviar(null, "cliente@correo.com", "x", "y", List.of()))
                .isInstanceOf(CorreoException.class).hasMessageContaining("No se pudo enviar el correo");
        assertThat(servidor.getReceivedMessages()).isEmpty();
    }

    @Test
    void losFallosComunesSeExplicanEnPalabrasSimples() {
        // clave incorrecta
        assertThatThrownBy(() -> correo("clave-mala").enviar(null, "a@b.com", "x", "y", List.of()))
                .isInstanceOf(CorreoException.class).hasMessageContaining("usuario o clave incorrectos");
        // servidor mal escrito
        assertThatThrownBy(() -> CorreoSmtp.desde("servidor-que-no-existe.invalid", 587, "u@x.com", "c", null)
                .enviar(null, "a@b.com", "x", "y", List.of()))
                .isInstanceOf(CorreoException.class).hasMessageContaining("no se encontró el servidor");
        // puerto donde no escucha nadie
        assertThatThrownBy(() -> CorreoSmtp.desde("localhost", 1, "u@x.com", "c", null)
                .enviar(null, "a@b.com", "x", "y", List.of()))
                .isInstanceOf(CorreoException.class).hasMessageContaining("no se pudo conectar al servidor");
    }

    @Test
    void sinServidorQuedaSinConfigurar() {
        assertThat(CorreoSmtp.desde("", 587, "u", "c", "u").configurado()).isFalse();
        assertThat(CorreoSmtp.desde(null, 587, null, null, null).configurado()).isFalse();
        assertThat(CorreoSmtp.desde("localhost", 587, "u@x.com", "c", null).configurado()).isTrue();
    }
}
