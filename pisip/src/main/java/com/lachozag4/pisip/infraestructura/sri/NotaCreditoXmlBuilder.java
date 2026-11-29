package com.lachozag4.pisip.infraestructura.sri;

import static com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.campoAdicional;
import static com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.cortar;
import static com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.dinero;
import static com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.hayTexto;
import static com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.tag;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Comprador;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder.Emisor;

/** Genera el XML de una nota de credito electronica (documento 04, esquema 1.1.0 del SRI) sin firmar. */
public final class NotaCreditoXmlBuilder {

	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private NotaCreditoXmlBuilder() {
	}

	/**
	 * @param numDocModificado numero de la factura que se acredita (001-001-000000007)
	 * @param fechaFactura fecha de emision de esa factura
	 */
	public static String construir(Emisor emisor, Comprador comprador, String claveAcceso, int ambiente, int secuencial,
			LocalDate fecha, String numDocModificado, LocalDate fechaFactura, String motivo,
			NotaCreditoCalculo.Resultado calculo) {

		StringBuilder x = new StringBuilder(4096);
		x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
		x.append("<notaCredito id=\"comprobante\" version=\"1.1.0\">");
		FacturaXmlBuilder.infoTributaria(x, emisor, claveAcceso, ambiente, "04", secuencial);

		x.append("<infoNotaCredito>");
		tag(x, "fechaEmision", fecha.format(FECHA));
		tag(x, "dirEstablecimiento", cortar(emisor.direccionMatriz(), 300));
		tag(x, "tipoIdentificacionComprador", comprador.tipoIdentificacion());
		tag(x, "razonSocialComprador", cortar(comprador.razonSocial(), 300));
		tag(x, "identificacionComprador", comprador.identificacion());
		tag(x, "obligadoContabilidad", "NO");
		tag(x, "codDocModificado", "01");
		tag(x, "numDocModificado", numDocModificado);
		tag(x, "fechaEmisionDocSustento", fechaFactura.format(FECHA));
		tag(x, "totalSinImpuestos", dinero(calculo.totalSinImpuestos()));
		tag(x, "valorModificacion", dinero(calculo.valorModificacion()));
		tag(x, "moneda", "DOLAR");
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
		tag(x, "motivo", cortar(motivo, 300));
		x.append("</infoNotaCredito>");

		x.append("<detalles>");
		for (var l : calculo.lineas()) {
			x.append("<detalle>");
			tag(x, "codigoInterno", cortar(l.codigo(), 25));
			// el numero de linea de la factura permite saber luego cuanto se acredito de cada una
			tag(x, "codigoAdicional", String.valueOf(l.indice()));
			tag(x, "descripcion", cortar(l.descripcion(), 300));
			tag(x, "cantidad", String.valueOf(l.cantidad()));
			tag(x, "precioUnitario", String.format(Locale.ROOT, "%.6f", l.precioUnitario()));
			tag(x, "descuento", "0.00");
			tag(x, "precioTotalSinImpuesto", dinero(l.base()));
			x.append("<impuestos><impuesto>");
			tag(x, "codigo", "2");
			tag(x, "codigoPorcentaje", l.codigoPorcentaje());
			tag(x, "tarifa", dinero(l.tarifa()));
			tag(x, "baseImponible", dinero(l.base()));
			tag(x, "valor", dinero(l.iva()));
			x.append("</impuesto></impuestos>");
			x.append("</detalle>");
		}
		x.append("</detalles>");

		if (hayTexto(comprador.email())) {
			x.append("<infoAdicional>");
			campoAdicional(x, "Email", comprador.email());
			x.append("</infoAdicional>");
		}
		x.append("</notaCredito>");
		return x.toString();
	}
}
