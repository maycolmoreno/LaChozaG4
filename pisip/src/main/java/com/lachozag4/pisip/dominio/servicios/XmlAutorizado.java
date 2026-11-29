package com.lachozag4.pisip.dominio.servicios;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import com.lachozag4.pisip.dominio.entidades.Factura;

/**
 * Arma el "XML autorizado": el comprobante firmado dentro de la respuesta de autorizacion, que es el archivo que
 * el SRI entrega al emisor y que el cliente debe recibir junto al PDF.
 */
public final class XmlAutorizado {

	private static final DateTimeFormatter FECHA = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

	private XmlAutorizado() {
	}

	public static String armar(Factura f) {
		return armar(f.numeroAutorizacion(), f.fechaAutorizacion(), f.ambiente(), f.xml());
	}

	/** Sirve para cualquier comprobante autorizado (factura o nota de credito). */
	public static String armar(String numeroAutorizacion, java.time.LocalDateTime fechaAutorizacion, int ambiente, String xml) {
		String fecha = fechaAutorizacion != null
				? fechaAutorizacion.atZone(ZoneId.of("America/Guayaquil")).format(FECHA) : "";
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><autorizacion><estado>AUTORIZADO</estado>"
				+ "<numeroAutorizacion>" + nvl(numeroAutorizacion) + "</numeroAutorizacion>"
				+ "<fechaAutorizacion>" + fecha + "</fechaAutorizacion>"
				+ "<ambiente>" + (ambiente == 2 ? "PRODUCCION" : "PRUEBAS") + "</ambiente>"
				+ "<comprobante><![CDATA[" + nvl(xml) + "]]></comprobante></autorizacion>";
	}

	private static String nvl(String s) {
		return s == null ? "" : s;
	}
}
