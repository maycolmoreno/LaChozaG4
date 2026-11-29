package com.lachozag4.pisip.infraestructura.sri;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.security.KeyStore;
import java.time.LocalDate;
import java.util.List;

import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Comprador;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Emisor;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.PagoFactura;

/** Prueba el XML de la factura, su firma XAdES-BES y la lectura de las respuestas del SRI. */
class SriInfraTest {

	@TempDir
	static Path tmp;

	static Path p12;

	@BeforeAll
	static void crearCertificadoDePrueba() throws Exception {
		p12 = tmp.resolve("prueba.p12");
		String keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
		Process p = new ProcessBuilder(keytool, "-genkeypair", "-alias", "prueba", "-keyalg", "RSA", "-keysize", "2048",
				"-validity", "30", "-storetype", "PKCS12", "-keystore", p12.toString(), "-storepass", "secreto",
				"-dname", "CN=Prueba SRI, O=Choza, C=EC").redirectErrorStream(true).start();
		p.getInputStream().readAllBytes();
		assertThat(p.waitFor()).isZero();
	}

	private static String facturaDePrueba() {
		var calculo = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono & helado <doble>", 2, 1.50, 15),
				new LineaVenta("P2", "Entrada niño", 1, 1.00, 15)));
		String clave = ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 7, "12345678");
		return FacturaXmlBuilder.construir(
				new Emisor("1105750077001", "La Choza & Cía", "La Choza", "Calle 1 y Av. 2", "001", "001", true),
				new Comprador("07", "9999999999999", "CONSUMIDOR FINAL", null, "cliente@correo.com", null), clave, 1, 7,
				LocalDate.of(2026, 11, 29), calculo, List.of(new PagoFactura("01", calculo.importeTotal())));
	}

	private static Document parsear(String xml) throws Exception {
		DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
		f.setNamespaceAware(true);
		return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void elXmlEsValidoYTraeLosDatosDeLaFactura() throws Exception {
		String xml = facturaDePrueba();
		Document doc = parsear(xml); // si no es XML bien formado falla aqui
		assertThat(doc.getDocumentElement().getNodeName()).isEqualTo("factura");
		assertThat(doc.getElementsByTagName("claveAcceso").item(0).getTextContent()).hasSize(49);
		assertThat(doc.getElementsByTagName("secuencial").item(0).getTextContent()).isEqualTo("000000007");
		assertThat(doc.getElementsByTagName("contribuyenteRimpe").item(0).getTextContent())
				.isEqualTo("CONTRIBUYENTE RÉGIMEN RIMPE");
		assertThat(doc.getElementsByTagName("razonSocial").item(0).getTextContent()).isEqualTo("La Choza & Cía");
		assertThat(doc.getElementsByTagName("detalle").getLength()).isEqualTo(2);
		assertThat(doc.getElementsByTagName("descripcion").item(0).getTextContent()).isEqualTo("Cono & helado <doble>");
		// 2 x 1.50 + 1.00 = 4.00 con IVA
		assertThat(doc.getElementsByTagName("importeTotal").item(0).getTextContent()).isEqualTo("4.00");
	}

	@Test
	void firmaYLaFirmaSeValida() throws Exception {
		String firmado = new XadesBesFirmador(p12.toString(), "secreto".toCharArray()).firmar(facturaDePrueba());

		Document doc = parsear(firmado);
		Element raiz = doc.getDocumentElement();
		raiz.setIdAttribute("id", true);
		var firmas = doc.getElementsByTagNameNS(XadesBesFirmador.DS, "Signature");
		assertThat(firmas.getLength()).isEqualTo(1);
		assertThat(doc.getElementsByTagNameNS(XadesBesFirmador.XADES, "QualifyingProperties").getLength()).isEqualTo(1);
		assertThat(doc.getElementsByTagNameNS(XadesBesFirmador.DS, "Reference").getLength()).isEqualTo(3);

		Element propiedades = (Element) doc.getElementsByTagNameNS(XadesBesFirmador.XADES, "SignedProperties").item(0);
		propiedades.setIdAttribute("Id", true);
		Element keyInfo = (Element) doc.getElementsByTagNameNS(XadesBesFirmador.DS, "KeyInfo").item(0);
		keyInfo.setIdAttribute("Id", true);

		KeyStore ks = KeyStore.getInstance("PKCS12");
		try (var in = new java.io.FileInputStream(p12.toFile())) {
			ks.load(in, "secreto".toCharArray());
		}
		X509Certificate cert = (X509Certificate) ks.getCertificate("prueba");

		DOMValidateContext ctx = new DOMValidateContext(cert.getPublicKey(), firmas.item(0));
		ctx.setProperty("org.jcp.xml.dsig.secureValidation", Boolean.FALSE); // el SRI exige SHA-1
		XMLSignature firma = XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(ctx);
		assertThat(firma.validate(ctx)).as("la firma debe validar").isTrue();
	}

	@Test
	void siSeAlteraElXmlFirmadoLaFirmaYaNoValida() throws Exception {
		String firmado = new XadesBesFirmador(p12.toString(), "secreto".toCharArray()).firmar(facturaDePrueba());
		String alterado = firmado.replace("<importeTotal>4.00</importeTotal>", "<importeTotal>0.01</importeTotal>");
		assertThat(alterado).isNotEqualTo(firmado);

		Document doc = parsear(alterado);
		doc.getDocumentElement().setIdAttribute("id", true);
		var firmas = doc.getElementsByTagNameNS(XadesBesFirmador.DS, "Signature");
		((Element) doc.getElementsByTagNameNS(XadesBesFirmador.XADES, "SignedProperties").item(0)).setIdAttribute("Id", true);
		((Element) doc.getElementsByTagNameNS(XadesBesFirmador.DS, "KeyInfo").item(0)).setIdAttribute("Id", true);

		KeyStore ks = KeyStore.getInstance("PKCS12");
		try (var in = new java.io.FileInputStream(p12.toFile())) {
			ks.load(in, "secreto".toCharArray());
		}
		X509Certificate cert = (X509Certificate) ks.getCertificate("prueba");
		DOMValidateContext ctx = new DOMValidateContext(cert.getPublicKey(), firmas.item(0));
		ctx.setProperty("org.jcp.xml.dsig.secureValidation", Boolean.FALSE);
		assertThat(XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(ctx).validate(ctx)).isFalse();
	}

	@Test
	void firmaConClaveIncorrectaDaUnErrorClaro() {
		org.assertj.core.api.Assertions.assertThatThrownBy(
				() -> new XadesBesFirmador(p12.toString(), "otra".toCharArray()))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("firma electrónica");
	}

	@Test
	void leeLaRespuestaDeRecepcionDevuelta() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
				+ "<ns2:validarComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.recepcion\">"
				+ "<RespuestaRecepcionComprobante><estado>DEVUELTA</estado><comprobantes><comprobante>"
				+ "<claveAcceso>2110201101179214673900110020010000000011234567813</claveAcceso><mensajes><mensaje>"
				+ "<identificador>35</identificador><mensaje>ARCHIVO NO CUMPLE ESTRUCTURA XML</mensaje>"
				+ "<informacionAdicional>Elemento no esperado</informacionAdicional><tipo>ERROR</tipo></mensaje></mensajes>"
				+ "</comprobante></comprobantes></RespuestaRecepcionComprobante></ns2:validarComprobanteResponse>"
				+ "</soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearRecepcion(soap);
		assertThat(r.recibida()).isFalse();
		assertThat(r.estado()).isEqualTo("DEVUELTA");
		assertThat(r.mensajes()).hasSize(1);
		assertThat(r.mensajes().get(0).identificador()).isEqualTo("35");
		assertThat(r.mensajes().get(0).comoTexto()).contains("ARCHIVO NO CUMPLE ESTRUCTURA XML")
				.contains("Elemento no esperado");
	}

	@Test
	void leeLaRespuestaDeRecepcionRecibida() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
				+ "<ns2:validarComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.recepcion\">"
				+ "<RespuestaRecepcionComprobante><estado>RECIBIDA</estado><comprobantes/></RespuestaRecepcionComprobante>"
				+ "</ns2:validarComprobanteResponse></soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearRecepcion(soap);
		assertThat(r.recibida()).isTrue();
		assertThat(r.mensajes()).isEmpty();
	}

	@Test
	void leeLaRespuestaDeAutorizacion() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
				+ "<ns2:autorizacionComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.autorizacion\">"
				+ "<RespuestaAutorizacionComprobante><claveAccesoConsultada>2110201101179214673900110020010000000011234567813"
				+ "</claveAccesoConsultada><numeroComprobantes>1</numeroComprobantes><autorizaciones><autorizacion>"
				+ "<estado>AUTORIZADO</estado><numeroAutorizacion>2110201101179214673900110020010000000011234567813"
				+ "</numeroAutorizacion><fechaAutorizacion>2026-11-29T15:30:05.123-05:00</fechaAutorizacion>"
				+ "<ambiente>PRUEBAS</ambiente><comprobante>&lt;factura/&gt;</comprobante><mensajes/></autorizacion>"
				+ "</autorizaciones></RespuestaAutorizacionComprobante></ns2:autorizacionComprobanteResponse>"
				+ "</soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearAutorizacion(soap);
		assertThat(r.autorizado()).isTrue();
		assertThat(r.numeroAutorizacion()).isEqualTo("2110201101179214673900110020010000000011234567813");
		assertThat(r.fechaAutorizacion()).isNotNull();
		assertThat(r.fechaAutorizacion().getHour()).isEqualTo(15);
	}

	@Test
	void sinAutorizacionTodaviaDevuelveEstadoNulo() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
				+ "<ns2:autorizacionComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.autorizacion\">"
				+ "<RespuestaAutorizacionComprobante><claveAccesoConsultada>x</claveAccesoConsultada>"
				+ "<numeroComprobantes>0</numeroComprobantes><autorizaciones/></RespuestaAutorizacionComprobante>"
				+ "</ns2:autorizacionComprobanteResponse></soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearAutorizacion(soap);
		assertThat(r.estado()).isNull();
		assertThat(r.autorizado()).isFalse();
	}

	@Test
	void unNoAutorizadoTraeSusMensajes() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body>"
				+ "<ns2:autorizacionComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.autorizacion\">"
				+ "<RespuestaAutorizacionComprobante><autorizaciones><autorizacion><estado>NO AUTORIZADO</estado>"
				+ "<mensajes><mensaje><identificador>39</identificador><mensaje>FIRMA INVALIDA</mensaje>"
				+ "<tipo>ERROR</tipo></mensaje></mensajes></autorizacion></autorizaciones>"
				+ "</RespuestaAutorizacionComprobante></ns2:autorizacionComprobanteResponse></soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearAutorizacion(soap);
		assertThat(r.autorizado()).isFalse();
		assertThat(r.estado()).isEqualTo("NO AUTORIZADO");
		assertThat(r.mensajes()).extracting(m -> m.comoTexto()).containsExactly("[39] FIRMA INVALIDA");
	}

	@Test
	void leeUnaRespuestaEnLatin1ConTildes() {
		String soap = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
				+ "<soap:Body><ns2:autorizacionComprobanteResponse xmlns:ns2=\"http://ec.gob.sri.ws.autorizacion\">"
				+ "<RespuestaAutorizacionComprobante><autorizaciones><autorizacion><estado>NO AUTORIZADO</estado><mensajes><mensaje>"
				+ "<identificador>56</identificador><mensaje>ERROR ESTABLECIMIENTO CERRADO</mensaje>"
				+ "<informacionAdicional>El establecimiento 001 está cerrado</informacionAdicional><tipo>ERROR</tipo></mensaje>"
				+ "</mensajes></autorizacion></autorizaciones></RespuestaAutorizacionComprobante>"
				+ "</ns2:autorizacionComprobanteResponse></soap:Body></soap:Envelope>";
		var r = SriSoapCliente.parsearAutorizacion(soap.getBytes(StandardCharsets.ISO_8859_1));
		assertThat(r.mensajes().get(0).comoTexto()).contains("está cerrado");
	}

	@Test
	void unFaultDelSriSeTrataComoServicioNoDisponible() {
		String soap = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\"><soap:Body><soap:Fault>"
				+ "<faultcode>soap:Server</faultcode><faultstring>Error interno</faultstring></soap:Fault></soap:Body></soap:Envelope>";
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> SriSoapCliente.parsearRecepcion(soap))
				.isInstanceOf(com.lachozag4.pisip.aplicacion.excepciones.SriNoDisponibleException.class)
				.hasMessageContaining("Error interno");
	}
}
