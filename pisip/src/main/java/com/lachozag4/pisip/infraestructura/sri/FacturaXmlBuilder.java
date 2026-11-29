package com.lachozag4.pisip.infraestructura.sri;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;

/** Genera el XML de una factura electronica (esquema 1.1.0 del SRI) sin firmar. */
public final class FacturaXmlBuilder {

	public static final String TEXTO_RIMPE = "CONTRIBUYENTE RÉGIMEN RIMPE";
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private FacturaXmlBuilder() {
	}

	public record Emisor(String ruc, String razonSocial, String nombreComercial, String direccionMatriz,
			String establecimiento, String puntoEmision, boolean contribuyenteRimpe) {
	}

	/** tipoIdentificacion: 04 RUC, 05 cedula, 06 pasaporte, 07 consumidor final. */
	public record Comprador(String tipoIdentificacion, String identificacion, String razonSocial, String direccion,
			String email, String telefono) {
	}

	/** formaPago segun la tabla del SRI: 01 efectivo, 19 tarjeta de credito, 20 otros con sistema financiero... */
	public record PagoFactura(String formaPago, double total) {
	}

	public static String construir(Emisor emisor, Comprador comprador, String claveAcceso, int ambiente, int secuencial,
			LocalDate fecha, FacturaCalculo.Resultado calculo, List<PagoFactura> pagos) {

		StringBuilder x = new StringBuilder(4096);
		x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
		x.append("<factura id=\"comprobante\" version=\"1.1.0\">");
		infoTributaria(x, emisor, claveAcceso, ambiente, "01", secuencial);

		x.append("<infoFactura>");
		tag(x, "fechaEmision", fecha.format(FECHA));
		tag(x, "dirEstablecimiento", cortar(emisor.direccionMatriz(), 300));
		tag(x, "obligadoContabilidad", "NO");
		tag(x, "tipoIdentificacionComprador", comprador.tipoIdentificacion());
		tag(x, "razonSocialComprador", cortar(comprador.razonSocial(), 300));
		tag(x, "identificacionComprador", comprador.identificacion());
		if (hayTexto(comprador.direccion())) tag(x, "direccionComprador", cortar(comprador.direccion(), 300));
		tag(x, "totalSinImpuestos", dinero(calculo.totalSinImpuestos()));
		tag(x, "totalDescuento", "0.00");
		x.append("<totalConImpuestos>");
		for (var imp : calculo.impuestos()) {
			x.append("<totalImpuesto>");
			tag(x, "codigo", "2");
			tag(x, "codigoPorcentaje", imp.codigoPorcentaje());
			tag(x, "baseImponible", dinero(imp.base()));
			tag(x, "valor", dinero(imp.valor()));
			x.append("</totalImpuesto>");
		}
		x.append("</totalConImpuestos>");
		tag(x, "propina", "0.00");
		tag(x, "importeTotal", dinero(calculo.importeTotal()));
		tag(x, "moneda", "DOLAR");
		x.append("<pagos>");
		for (var pago : pagos) {
			x.append("<pago>");
			tag(x, "formaPago", pago.formaPago());
			tag(x, "total", dinero(pago.total()));
			x.append("</pago>");
		}
		x.append("</pagos>");
		x.append("</infoFactura>");

		x.append("<detalles>");
		for (var l : calculo.lineas()) {
			x.append("<detalle>");
			tag(x, "codigoPrincipal", cortar(l.codigo(), 25));
			tag(x, "descripcion", cortar(l.descripcion(), 300));
			tag(x, "cantidad", String.valueOf(l.cantidad()));
			tag(x, "precioUnitario", String.format(Locale.ROOT, "%.6f", l.precioUnitarioSinIva()));
			tag(x, "descuento", "0.00");
			tag(x, "precioTotalSinImpuesto", dinero(l.baseSinIva()));
			x.append("<impuestos><impuesto>");
			tag(x, "codigo", "2");
			tag(x, "codigoPorcentaje", l.codigoPorcentaje());
			tag(x, "tarifa", dinero(l.tarifaIva()));
			tag(x, "baseImponible", dinero(l.baseSinIva()));
			tag(x, "valor", dinero(l.iva()));
			x.append("</impuesto></impuestos>");
			x.append("</detalle>");
		}
		x.append("</detalles>");

		boolean conEmail = hayTexto(comprador.email());
		boolean conTelefono = hayTexto(comprador.telefono());
		if (conEmail || conTelefono) {
			x.append("<infoAdicional>");
			if (conEmail) campoAdicional(x, "Email", comprador.email());
			if (conTelefono) campoAdicional(x, "Teléfono", comprador.telefono());
			x.append("</infoAdicional>");
		}

		x.append("</factura>");
		return x.toString();
	}

	/** Bloque infoTributaria, igual en todos los comprobantes (codDoc: 01 factura, 04 nota de credito). */
	static void infoTributaria(StringBuilder x, Emisor emisor, String claveAcceso, int ambiente, String codDoc,
			int secuencial) {
		x.append("<infoTributaria>");
		tag(x, "ambiente", String.valueOf(ambiente));
		tag(x, "tipoEmision", "1");
		tag(x, "razonSocial", cortar(emisor.razonSocial(), 300));
		if (hayTexto(emisor.nombreComercial())) tag(x, "nombreComercial", cortar(emisor.nombreComercial(), 300));
		tag(x, "ruc", emisor.ruc());
		tag(x, "claveAcceso", claveAcceso);
		tag(x, "codDoc", codDoc);
		tag(x, "estab", emisor.establecimiento());
		tag(x, "ptoEmi", emisor.puntoEmision());
		tag(x, "secuencial", String.format("%09d", secuencial));
		tag(x, "dirMatriz", cortar(emisor.direccionMatriz(), 300));
		if (emisor.contribuyenteRimpe()) tag(x, "contribuyenteRimpe", TEXTO_RIMPE);
		x.append("</infoTributaria>");
	}

	static void campoAdicional(StringBuilder x, String nombre, String valor) {
		x.append("<campoAdicional nombre=\"").append(escapar(nombre)).append("\">")
				.append(escapar(cortar(valor, 300))).append("</campoAdicional>");
	}

	static void tag(StringBuilder x, String nombre, String valor) {
		x.append('<').append(nombre).append('>').append(escapar(valor)).append("</").append(nombre).append('>');
	}

	static String dinero(double valor) {
		return String.format(Locale.ROOT, "%.2f", valor);
	}

	static boolean hayTexto(String s) {
		return s != null && !s.isBlank();
	}

	static String cortar(String s, int max) {
		String t = s == null ? "" : s.trim();
		return t.length() > max ? t.substring(0, max) : t;
	}

	static String escapar(String s) {
		StringBuilder sb = new StringBuilder(s.length() + 8);
		for (char c : s.toCharArray()) {
			switch (c) {
				case '&' -> sb.append("&amp;");
				case '<' -> sb.append("&lt;");
				case '>' -> sb.append("&gt;");
				case '"' -> sb.append("&quot;");
				case '\'' -> sb.append("&apos;");
				default -> sb.append(c);
			}
		}
		return sb.toString();
	}
}
