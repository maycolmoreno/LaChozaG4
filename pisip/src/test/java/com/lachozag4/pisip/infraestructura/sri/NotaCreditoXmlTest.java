package com.lachozag4.pisip.infraestructura.sri;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.Seleccion;

class NotaCreditoXmlTest {

	static final FacturaXmlBuilder.Emisor EMISOR = new FacturaXmlBuilder.Emisor("1105750077001", "La Choza & Cía",
			"La Choza", "Calle 1 y Av. 2", "001", "001", true);
	static final FacturaXmlBuilder.Comprador COMPRADOR = new FacturaXmlBuilder.Comprador("05", "1710034065", "Juan Pérez",
			null, "juan@correo.com", null);

	static String xmlFactura() {
		var calculo = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono & helado", 3, 1.50, 15),
				new LineaVenta("P2", "Entrada niño", 1, 1.00, 0)));
		return FacturaXmlBuilder.construir(EMISOR, COMPRADOR,
				ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 7, "12345678"), 1, 7,
				LocalDate.of(2026, 11, 29), calculo, List.of(new FacturaXmlBuilder.PagoFactura("01", calculo.importeTotal())));
	}

	static String xmlNota(List<Seleccion> selecciones) {
		var calculo = NotaCreditoCalculo.calcular(FacturaXmlLector.lineas(xmlFactura()), Map.of(), selecciones);
		String clave = ClaveAcceso.generar("04", LocalDate.of(2026, 11, 30), "1105750077001", 1, "001", "001", 3, "87654321");
		return NotaCreditoXmlBuilder.construir(EMISOR, COMPRADOR, clave, 1, 3, LocalDate.of(2026, 11, 30), "001-001-000000007",
				LocalDate.of(2026, 11, 29), "Devolución de productos", calculo);
	}

	private static Document parsear(String xml) throws Exception {
		return DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	private static List<String> nombresHijos(Element e) {
		List<String> n = new ArrayList<>();
		for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling())
			if (c.getNodeType() == Node.ELEMENT_NODE) n.add(c.getNodeName());
		return n;
	}

	@Test
	void elXmlEsDeNotaDeCreditoConLosDatosDeLaFacturaQueModifica() throws Exception {
		Document doc = parsear(xmlNota(List.of()));
		Element raiz = doc.getDocumentElement();
		assertThat(raiz.getNodeName()).isEqualTo("notaCredito");
		assertThat(raiz.getAttribute("id")).isEqualTo("comprobante");
		assertThat(doc.getElementsByTagName("codDoc").item(0).getTextContent()).isEqualTo("04");
		assertThat(doc.getElementsByTagName("secuencial").item(0).getTextContent()).isEqualTo("000000003");
		assertThat(doc.getElementsByTagName("claveAcceso").item(0).getTextContent().substring(8, 10)).isEqualTo("04");
		assertThat(doc.getElementsByTagName("codDocModificado").item(0).getTextContent()).isEqualTo("01");
		assertThat(doc.getElementsByTagName("numDocModificado").item(0).getTextContent()).isEqualTo("001-001-000000007");
		assertThat(doc.getElementsByTagName("fechaEmisionDocSustento").item(0).getTextContent()).isEqualTo("29/11/2026");
		assertThat(doc.getElementsByTagName("motivo").item(0).getTextContent()).isEqualTo("Devolución de productos");
		assertThat(doc.getElementsByTagName("contribuyenteRimpe").item(0).getTextContent())
				.isEqualTo("CONTRIBUYENTE RÉGIMEN RIMPE");
	}

	@Test
	void losCamposDeInfoNotaCreditoVanEnElOrdenDelEsquemaDelSri() throws Exception {
		Element info = (Element) parsear(xmlNota(List.of())).getElementsByTagName("infoNotaCredito").item(0);
		assertThat(nombresHijos(info)).containsExactly("fechaEmision", "dirEstablecimiento", "tipoIdentificacionComprador",
				"razonSocialComprador", "identificacionComprador", "obligadoContabilidad", "codDocModificado",
				"numDocModificado", "fechaEmisionDocSustento", "totalSinImpuestos", "valorModificacion", "moneda",
				"totalConImpuestos", "motivo");
	}

	@Test
	void cadaDetalleLlevaElCodigoInternoElNumeroDeLineaYSusImpuestos() throws Exception {
		Document doc = parsear(xmlNota(List.of(new Seleccion(1, 2))));
		Element d = (Element) doc.getElementsByTagName("detalle").item(0);
		assertThat(nombresHijos(d)).containsExactly("codigoInterno", "codigoAdicional", "descripcion", "cantidad",
				"precioUnitario", "descuento", "precioTotalSinImpuesto", "impuestos");
		assertThat(doc.getElementsByTagName("cantidad").item(0).getTextContent()).isEqualTo("2");
		// 2 x 1.50 con IVA = 3.00
		assertThat(doc.getElementsByTagName("valorModificacion").item(0).getTextContent()).isEqualTo("3.00");
	}

	@Test
	void loAcreditadoSePuedeLeerDeVueltaParaControlarLosLimites() {
		var acreditado = FacturaXmlLector.acreditado(xmlNota(List.of(new Seleccion(1, 2), new Seleccion(2, 1))));
		assertThat(acreditado).containsEntry(1, 2).containsEntry(2, 1).hasSize(2);
	}

	@Test
	void lasLineasDeLaFacturaSeLeenConSuIvaYSuBase() {
		var lineas = FacturaXmlLector.lineas(xmlFactura());
		assertThat(lineas).hasSize(2);
		assertThat(lineas.get(0).descripcion()).isEqualTo("Cono & helado");
		assertThat(lineas.get(0).cantidad()).isEqualTo(3);
		assertThat(lineas.get(0).tarifa()).isEqualTo(15.0);
		assertThat(lineas.get(0).codigoPorcentaje()).isEqualTo("4");
		assertThat(lineas.get(1).tarifa()).isEqualTo(0.0);
	}
}
