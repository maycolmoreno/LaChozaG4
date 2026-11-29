package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.entidades.Factura;

class XmlAutorizadoTest {

	@Test
	void envuelveElComprobanteFirmadoComoLoEntregaElSri() throws Exception {
		String comprobante = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><factura id=\"comprobante\"><x>1</x></factura>";
		Factura f = new Factura(1, 10, "001", "001", 7, "2110201101179214673900110020010000000011234567813", 1,
				Factura.AUTORIZADA, LocalDateTime.of(2026, 11, 29, 15, 30), "07", "9999999999999", "CONSUMIDOR FINAL", null,
				null, 3.48, 0.52, 4.00, comprobante, "2110201101179214673900110020010000000011234567813",
				LocalDateTime.of(2026, 11, 29, 15, 31, 5), null, "cajero", null, null);

		String xml = XmlAutorizado.armar(f);

		var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new ByteArrayInputStream(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		assertThat(doc.getDocumentElement().getNodeName()).isEqualTo("autorizacion");
		assertThat(doc.getElementsByTagName("estado").item(0).getTextContent()).isEqualTo("AUTORIZADO");
		assertThat(doc.getElementsByTagName("ambiente").item(0).getTextContent()).isEqualTo("PRUEBAS");
		assertThat(doc.getElementsByTagName("fechaAutorizacion").item(0).getTextContent())
				.isEqualTo("2026-11-29T15:31:05-05:00");
		// el comprobante va intacto dentro del CDATA
		assertThat(doc.getElementsByTagName("comprobante").item(0).getTextContent()).isEqualTo(comprobante);
	}
}
