package com.lachozag4.pisip.infraestructura.sri;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRide;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRideNotaCredito;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

/** Dibuja la factura imprimible (RIDE) en PDF a partir del XML firmado que se envio al SRI. */
public class RidePdfGenerador implements IGeneradorRide, IGeneradorRideNotaCredito {

	private static final Map<String, String> TARIFAS = Map.of("0", "0%", "2", "12%", "3", "14%", "4", "15%", "5", "5%",
			"6", "NO OBJETO", "7", "EXENTO", "10", "13%");
	private static final Map<String, String> FORMAS_PAGO = Map.of("01", "SIN UTILIZACIÓN DEL SISTEMA FINANCIERO",
			"16", "TARJETA DE DÉBITO", "17", "DINERO ELECTRÓNICO", "18", "TARJETA PREPAGO", "19", "TARJETA DE CRÉDITO",
			"20", "OTROS CON UTILIZACIÓN DEL SISTEMA FINANCIERO", "21", "ENDOSO DE TÍTULOS");

	private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 8);
	private static final Font NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
	private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
	private static final Font CLAVE = FontFactory.getFont(FontFactory.COURIER, 7.5f);
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

	@Override
	public byte[] generarPdf(Factura f) {
		try {
			Document xml = leer(f.xml());
			Element trib = hijo(xml.getDocumentElement(), "infoTributaria");
			Element info = hijo(xml.getDocumentElement(), "infoFactura");

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			com.lowagie.text.Document pdf = new com.lowagie.text.Document(PageSize.A4, 32, 32, 32, 32);
			PdfWriter.getInstance(pdf, out);
			pdf.open();

			pdf.add(cabecera("FACTURA No. ", f.numeroAutorizacion(), f.fechaAutorizacion(), trib));
			if (f.ambiente() != 2) {
				PdfPTable aviso = tabla(1, 100);
				aviso.setSpacingBefore(6);
				PdfPCell c = celda(new Phrase("Comprobante emitido en el ambiente de PRUEBAS: no tiene validez tributaria.", NEGRITA), 1);
				c.setBackgroundColor(new Color(255, 243, 205));
				aviso.addCell(c);
				pdf.add(aviso);
			}
			pdf.add(comprador(info));
			pdf.add(detalle(xml.getDocumentElement(), "codigoPrincipal"));
			pdf.add(totales(info, "importeTotal"));
			pdf.add(pagos(info));
			Element adicional = hijo(xml.getDocumentElement(), "infoAdicional");
			if (adicional != null) {
				Paragraph p = new Paragraph("Información adicional", NEGRITA);
				p.setSpacingBefore(8);
				pdf.add(p);
				for (Element c : hijos(adicional, "campoAdicional"))
					pdf.add(new Paragraph(c.getAttribute("nombre") + ": " + c.getTextContent(), NORMAL));
			}
			pdf.close();
			return out.toByteArray();
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo generar el PDF de la factura: " + e.getMessage(), e);
		}
	}

	@Override
	public byte[] generarPdf(NotaCredito n) {
		try {
			Document xml = leer(n.xml());
			Element trib = hijo(xml.getDocumentElement(), "infoTributaria");
			Element info = hijo(xml.getDocumentElement(), "infoNotaCredito");

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			com.lowagie.text.Document pdf = new com.lowagie.text.Document(PageSize.A4, 32, 32, 32, 32);
			PdfWriter.getInstance(pdf, out);
			pdf.open();

			pdf.add(cabecera("NOTA DE CRÉDITO No. ", n.numeroAutorizacion(), n.fechaAutorizacion(), trib));
			if (n.ambiente() != 2) {
				PdfPTable aviso = tabla(1, 100);
				aviso.setSpacingBefore(6);
				PdfPCell c = celda(new Phrase("Comprobante emitido en el ambiente de PRUEBAS: no tiene validez tributaria.", NEGRITA), 1);
				c.setBackgroundColor(new Color(255, 243, 205));
				aviso.addCell(c);
				pdf.add(aviso);
			}
			pdf.add(comprador(info));

			PdfPTable sustento = tabla(2, 100);
			sustento.setSpacingBefore(6);
			sustento.addCell(celda(par("Comprobante que se modifica: ", "FACTURA " + texto(info, "numDocModificado")), 1));
			sustento.addCell(celda(par("Fecha de emisión (comprobante a modificar): ", texto(info, "fechaEmisionDocSustento")), 1));
			PdfPCell razon = celda(par("Razón de modificación: ", texto(info, "motivo")), 2);
			sustento.addCell(razon);
			pdf.add(sustento);

			pdf.add(detalle(xml.getDocumentElement(), "codigoInterno"));
			pdf.add(totales(info, "valorModificacion"));
			Element adicional = hijo(xml.getDocumentElement(), "infoAdicional");
			if (adicional != null) {
				Paragraph p = new Paragraph("Información adicional", NEGRITA);
				p.setSpacingBefore(8);
				pdf.add(p);
				for (Element c : hijos(adicional, "campoAdicional"))
					pdf.add(new Paragraph(c.getAttribute("nombre") + ": " + c.getTextContent(), NORMAL));
			}
			pdf.close();
			return out.toByteArray();
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo generar el PDF de la nota de crédito: " + e.getMessage(), e);
		}
	}

	private PdfPTable cabecera(String titulo, String numeroAutorizacion, java.time.LocalDateTime fechaAutorizacion,
			Element trib) {
		PdfPTable t = tabla(2, 100);
		t.setSpacingAfter(4);

		PdfPCell izq = celda(new Phrase(), 1);
		Paragraph razon = new Paragraph(texto(trib, "razonSocial"), TITULO);
		izq.addElement(razon);
		if (!texto(trib, "nombreComercial").isEmpty())
			izq.addElement(new Paragraph("Nombre comercial: " + texto(trib, "nombreComercial"), NORMAL));
		izq.addElement(new Paragraph("Dirección matriz: " + texto(trib, "dirMatriz"), NORMAL));
		izq.addElement(new Paragraph("Obligado a llevar contabilidad: NO", NORMAL));
		if (!texto(trib, "contribuyenteRimpe").isEmpty())
			izq.addElement(new Paragraph(texto(trib, "contribuyenteRimpe"), NEGRITA));
		t.addCell(izq);

		PdfPCell der = celda(new Phrase(), 1);
		der.addElement(new Paragraph("R.U.C.: " + texto(trib, "ruc"), TITULO));
		der.addElement(new Paragraph(titulo + texto(trib, "estab") + "-" + texto(trib, "ptoEmi") + "-"
				+ texto(trib, "secuencial"), TITULO));
		der.addElement(new Paragraph("Número de autorización:", NEGRITA));
		der.addElement(new Paragraph(numeroAutorizacion != null ? numeroAutorizacion : "PENDIENTE DE AUTORIZACIÓN", CLAVE));
		if (fechaAutorizacion != null)
			der.addElement(new Paragraph("Fecha y hora de autorización: " + fechaAutorizacion.format(FECHA_HORA), NORMAL));
		der.addElement(new Paragraph("Ambiente: " + ("2".equals(texto(trib, "ambiente")) ? "PRODUCCIÓN" : "PRUEBAS"), NORMAL));
		der.addElement(new Paragraph("Emisión: NORMAL", NORMAL));
		der.addElement(new Paragraph("Clave de acceso:", NEGRITA));
		der.addElement(new Paragraph(texto(trib, "claveAcceso"), CLAVE));
		t.addCell(der);
		return t;
	}

	private PdfPTable comprador(Element info) {
		PdfPTable t = tabla(2, 100);
		t.setSpacingBefore(6);
		t.addCell(celda(par("Razón social / nombres: ", texto(info, "razonSocialComprador")), 1));
		t.addCell(celda(par("Identificación: ", texto(info, "identificacionComprador")), 1));
		t.addCell(celda(par("Fecha de emisión: ", texto(info, "fechaEmision")), 1));
		t.addCell(celda(par("Dirección: ", texto(info, "direccionComprador")), 1));
		return t;
	}

	private PdfPTable detalle(Element raiz, String claveCodigo) throws Exception {
		PdfPTable t = tabla(6, 100);
		t.setWidths(new float[] { 12, 8, 42, 14, 12, 12 });
		t.setSpacingBefore(8);
		for (String h : new String[] { "Código", "Cant.", "Descripción", "P. unitario", "Descuento", "Total" })
			t.addCell(encabezado(h));
		for (Element d : hijos(hijo(raiz, "detalles"), "detalle")) {
			t.addCell(celda(new Phrase(texto(d, claveCodigo), NORMAL), 1));
			t.addCell(derecha(texto(d, "cantidad")));
			t.addCell(celda(new Phrase(texto(d, "descripcion"), NORMAL), 1));
			t.addCell(derecha(texto(d, "precioUnitario")));
			t.addCell(derecha(texto(d, "descuento")));
			t.addCell(derecha(texto(d, "precioTotalSinImpuesto")));
		}
		return t;
	}

	private PdfPTable totales(Element info, String claveTotal) throws Exception {
		PdfPTable t = tabla(2, 48);
		t.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_RIGHT);
		t.setSpacingBefore(8);
		List<String[]> filas = new ArrayList<>();
		List<Element> impuestos = hijos(hijo(info, "totalConImpuestos"), "totalImpuesto");
		for (Element ti : impuestos)
			filas.add(new String[] { "SUBTOTAL " + tarifa(texto(ti, "codigoPorcentaje")), texto(ti, "baseImponible") });
		filas.add(new String[] { "SUBTOTAL SIN IMPUESTOS", texto(info, "totalSinImpuestos") });
		for (Element ti : impuestos)
			filas.add(new String[] { "IVA " + tarifa(texto(ti, "codigoPorcentaje")), texto(ti, "valor") });
		for (String[] fila : filas) {
			t.addCell(celda(new Phrase(fila[0], NORMAL), 1));
			t.addCell(derecha(fila[1]));
		}
		t.addCell(celda(new Phrase("VALOR TOTAL", NEGRITA), 1));
		PdfPCell total = derecha(texto(info, claveTotal));
		total.setPhrase(new Phrase(texto(info, claveTotal), NEGRITA));
		t.addCell(total);
		return t;
	}

	private PdfPTable pagos(Element info) {
		PdfPTable t = tabla(2, 48);
		t.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_RIGHT);
		t.setSpacingBefore(8);
		t.addCell(encabezado("Forma de pago"));
		t.addCell(encabezado("Valor"));
		for (Element p : hijos(hijo(info, "pagos"), "pago")) {
			t.addCell(celda(new Phrase(FORMAS_PAGO.getOrDefault(texto(p, "formaPago"), texto(p, "formaPago")), NORMAL), 1));
			t.addCell(derecha(texto(p, "total")));
		}
		return t;
	}

	// ───────────── Utilidades ─────────────

	private static String tarifa(String codigo) {
		return TARIFAS.getOrDefault(codigo, codigo);
	}

	private static PdfPTable tabla(int columnas, float ancho) {
		PdfPTable t = new PdfPTable(columnas);
		t.setWidthPercentage(ancho);
		return t;
	}

	private static Phrase par(String etiqueta, String valor) {
		Phrase p = new Phrase();
		p.add(new com.lowagie.text.Chunk(etiqueta, NEGRITA));
		p.add(new com.lowagie.text.Chunk(valor, NORMAL));
		return p;
	}

	private static PdfPCell celda(Phrase contenido, int colspan) {
		PdfPCell c = new PdfPCell(contenido);
		c.setColspan(colspan);
		c.setPadding(4);
		c.setBorderWidth(0.6f);
		return c;
	}

	private static PdfPCell derecha(String texto) {
		PdfPCell c = celda(new Phrase(texto, NORMAL), 1);
		c.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_RIGHT);
		return c;
	}

	private static PdfPCell encabezado(String texto) {
		PdfPCell c = celda(new Phrase(texto, NEGRITA), 1);
		c.setBackgroundColor(new Color(235, 235, 235));
		return c;
	}

	private static Document leer(String xml) throws Exception {
		DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
		dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		return dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	private static Element hijo(Element padre, String nombre) {
		if (padre == null) return null;
		for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling())
			if (n.getNodeType() == Node.ELEMENT_NODE && nombre.equals(n.getNodeName())) return (Element) n;
		return null;
	}

	private static List<Element> hijos(Element padre, String nombre) {
		List<Element> lista = new ArrayList<>();
		if (padre == null) return lista;
		for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling())
			if (n.getNodeType() == Node.ELEMENT_NODE && nombre.equals(n.getNodeName())) lista.add((Element) n);
		return lista;
	}

	private static String texto(Element padre, String nombre) {
		Element e = hijo(padre, nombre);
		return e == null ? "" : e.getTextContent();
	}
}
