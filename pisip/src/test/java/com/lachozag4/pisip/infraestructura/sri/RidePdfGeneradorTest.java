package com.lachozag4.pisip.infraestructura.sri;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

class RidePdfGeneradorTest {

	static Factura facturaDePrueba(int ambiente, boolean autorizada) {
		var calculo = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono & helado doble", 2, 1.50, 15),
				new LineaVenta("P2", "Entrada niño", 1, 1.00, 0)));
		String clave = ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", ambiente, "001", "001", 7, "12345678");
		String xml = FacturaXmlBuilder.construir(
				new FacturaXmlBuilder.Emisor("1105750077001", "La Choza & Cía", "La Choza", "Calle 1 y Av. 2", "001", "001", true),
				new FacturaXmlBuilder.Comprador("05", "1710034065", "Juan Pérez", "Av. Siempre Viva 123", "juan@correo.com", null),
				clave, ambiente, 7, LocalDate.of(2026, 11, 29), calculo,
				List.of(new FacturaXmlBuilder.PagoFactura("01", calculo.importeTotal())));
		return new Factura(1, 10, "001", "001", 7, clave, ambiente, autorizada ? Factura.AUTORIZADA : Factura.ERROR,
				LocalDateTime.of(2026, 11, 29, 15, 30), "05", "1710034065", "Juan Pérez", "juan@correo.com", null,
				calculo.totalSinImpuestos(), calculo.totalIva(), calculo.importeTotal(), xml,
				autorizada ? clave : null, autorizada ? LocalDateTime.of(2026, 11, 29, 15, 31, 5) : null, null, "cajero",
				null, null);
	}

	private static String textoDe(byte[] pdf) throws Exception {
		PdfReader r = new PdfReader(pdf);
		StringBuilder sb = new StringBuilder();
		PdfTextExtractor ex = new PdfTextExtractor(r);
		for (int i = 1; i <= r.getNumberOfPages(); i++) sb.append(ex.getTextFromPage(i)).append('\n');
		// las celdas angostas parten el texto en varias lineas
		return sb.toString().replaceAll("\\s+", " ");
	}

	@Test
	void generaUnPdfValidoConLosDatosDeLaFactura() throws Exception {
		byte[] pdf = new RidePdfGenerador().generarPdf(facturaDePrueba(1, true));

		assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
		String texto = textoDe(pdf);
		assertThat(texto).contains("La Choza & Cía").contains("1105750077001").contains("001-001-000000007")
				.contains("CONTRIBUYENTE RÉGIMEN RIMPE").contains("Juan Pérez").contains("1710034065")
				.contains("Cono & helado doble").contains("Entrada niño").contains("SUBTOTAL 15%").contains("SUBTOTAL 0%")
				.contains("IVA 15%").contains("VALOR TOTAL").contains("4.00")
				.contains("SIN UTILIZACIÓN DEL SISTEMA FINANCIERO").contains("juan@correo.com")
				.contains("PRUEBAS");
	}

	@Test
	void laNotaDeCreditoSeDibujaConLaFacturaQueModificaYElMotivo() throws Exception {
		String xml = NotaCreditoXmlTest.xmlNota(List.of(new com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.Seleccion(1, 2)));
		var nota = new com.lachozag4.pisip.dominio.entidades.NotaCredito(1, 1, "001-001-000000007", "001", "001", 3,
				"2911202604110575007700110010010000000031234567812", 1, Factura.AUTORIZADA,
				LocalDateTime.of(2026, 11, 30, 9, 0), "Devolución de productos", 2.61, 0.39, 3.00, xml,
				"2911202604110575007700110010010000000031234567812", LocalDateTime.of(2026, 11, 30, 9, 1), null, "cajero",
				null, null);

		byte[] pdf = new RidePdfGenerador().generarPdf(nota);

		assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
		String texto = textoDe(pdf);
		assertThat(texto).contains("NOTA DE CRÉDITO No. 001-001-000000003").contains("1105750077001")
				.contains("Comprobante que se modifica: FACTURA 001-001-000000007")
				.contains("Razón de modificación: Devolución de productos").contains("Cono & helado")
				.contains("VALOR TOTAL3.00").contains("SUBTOTAL 15%").contains("IVA 15%").contains("PRUEBAS");
	}

	@Test
	void unaFacturaSinAutorizarDiceQueEstaPendiente() throws Exception {
		String texto = textoDe(new RidePdfGenerador().generarPdf(facturaDePrueba(1, false)));
		assertThat(texto).contains("PENDIENTE DE AUTORIZACIÓN");
	}

	@Test
	void enProduccionNoMuestraElAvisoDePruebas() throws Exception {
		String texto = textoDe(new RidePdfGenerador().generarPdf(facturaDePrueba(2, true)));
		assertThat(texto).contains("PRODUCCIÓN").doesNotContain("no tiene validez tributaria");
	}
}
