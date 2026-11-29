package com.lachozag4.pisip.infraestructura.sri;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaFactura;

/** Lee del XML de una factura (o nota de credito) ya emitida las lineas que se necesitan para acreditarla. */
public final class FacturaXmlLector {

	private FacturaXmlLector() {
	}

	/** Lineas de una factura, numeradas desde 1 en el orden del XML. */
	public static List<LineaFactura> lineas(String xmlFactura) {
		try {
			Element raiz = leer(xmlFactura).getDocumentElement();
			List<LineaFactura> lineas = new ArrayList<>();
			int indice = 0;
			for (Element d : hijos(hijo(raiz, "detalles"), "detalle")) {
				indice++;
				Element imp = hijo(hijo(d, "impuestos"), "impuesto");
				lineas.add(new LineaFactura(indice, texto(d, "codigoPrincipal"), texto(d, "descripcion"),
						(int) Math.round(Double.parseDouble(texto(d, "cantidad"))),
						Double.parseDouble(texto(d, "precioUnitario")),
						Double.parseDouble(texto(d, "precioTotalSinImpuesto")), Double.parseDouble(texto(imp, "tarifa")),
						texto(imp, "codigoPorcentaje")));
			}
			return lineas;
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo leer el XML de la factura: " + e.getMessage(), e);
		}
	}

	/** Cantidad acreditada por linea de la factura en una nota de credito (usa codigoAdicional como numero de linea). */
	public static Map<Integer, Integer> acreditado(String xmlNotaCredito) {
		try {
			Map<Integer, Integer> mapa = new LinkedHashMap<>();
			Element raiz = leer(xmlNotaCredito).getDocumentElement();
			for (Element d : hijos(hijo(raiz, "detalles"), "detalle")) {
				mapa.merge(Integer.parseInt(texto(d, "codigoAdicional")),
						(int) Math.round(Double.parseDouble(texto(d, "cantidad"))), Integer::sum);
			}
			return mapa;
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo leer el XML de la nota de crédito: " + e.getMessage(), e);
		}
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
