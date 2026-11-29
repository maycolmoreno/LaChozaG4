package com.lachozag4.pisip.infraestructura.sri;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.lachozag4.pisip.aplicacion.excepciones.SriNoDisponibleException;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.MensajeSri;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaAutorizacion;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.RespuestaRecepcion;

/**
 * Cliente de los servicios web del SRI (recepcion y autorizacion de comprobantes, modo offline). Habla SOAP 1.1
 * directamente por HTTPS, sin librerias adicionales.
 */
public class SriSoapCliente {

	private static final String HOST_PRUEBAS = "https://celcer.sri.gob.ec";
	private static final String HOST_PRODUCCION = "https://cel.sri.gob.ec";
	private static final String RUTA_RECEPCION = "/comprobantes-electronicos-ws/RecepcionComprobantesOffline";
	private static final String RUTA_AUTORIZACION = "/comprobantes-electronicos-ws/AutorizacionComprobantesOffline";

	private final HttpClient http;
	private final Duration tiempoEspera;

	public SriSoapCliente(Duration tiempoEspera) {
		this.tiempoEspera = tiempoEspera;
		this.http = HttpClient.newBuilder().connectTimeout(tiempoEspera).build();
	}

	public RespuestaRecepcion recibir(String xmlFirmado, int ambiente) {
		String cuerpo = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\""
				+ " xmlns:ec=\"http://ec.gob.sri.ws.recepcion\"><soapenv:Header/><soapenv:Body>"
				+ "<ec:validarComprobante><xml>"
				+ Base64.getEncoder().encodeToString(xmlFirmado.getBytes(StandardCharsets.UTF_8))
				+ "</xml></ec:validarComprobante></soapenv:Body></soapenv:Envelope>";
		return parsearRecepcion(enviar(host(ambiente) + RUTA_RECEPCION, cuerpo));
	}

	public RespuestaAutorizacion autorizar(String claveAcceso, int ambiente) {
		String cuerpo = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\""
				+ " xmlns:ec=\"http://ec.gob.sri.ws.autorizacion\"><soapenv:Header/><soapenv:Body>"
				+ "<ec:autorizacionComprobante><claveAccesoComprobante>" + claveAcceso
				+ "</claveAccesoComprobante></ec:autorizacionComprobante></soapenv:Body></soapenv:Envelope>";
		return parsearAutorizacion(enviar(host(ambiente) + RUTA_AUTORIZACION, cuerpo));
	}

	private static String host(int ambiente) {
		return ambiente == 2 ? HOST_PRODUCCION : HOST_PRUEBAS;
	}

	private byte[] enviar(String url, String cuerpo) {
		try {
			HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(tiempoEspera)
					.header("Content-Type", "text/xml; charset=utf-8").header("SOAPAction", "")
					.POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8)).build();
			// Se leen los bytes: el SRI no siempre responde en UTF-8 y el parser XML usa la codificacion que declara
			HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
			// SOAP devuelve 500 con un Fault cuando el SRI rechaza la peticion: se informa tal cual
			if (resp.statusCode() >= 500
					&& !new String(resp.body(), StandardCharsets.ISO_8859_1).contains("Envelope"))
				throw new SriNoDisponibleException("El SRI respondió con error HTTP " + resp.statusCode());
			return resp.body();
		} catch (SriNoDisponibleException e) {
			throw e;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new SriNoDisponibleException("Se interrumpió la comunicación con el SRI", e);
		} catch (Exception e) {
			throw new SriNoDisponibleException("No se pudo comunicar con el SRI: " + e.getMessage(), e);
		}
	}

	// ───────────── Lectura de las respuestas (ignora los prefijos de espacio de nombres) ─────────────

	static RespuestaRecepcion parsearRecepcion(String soap) {
		return parsearRecepcion(soap.getBytes(StandardCharsets.UTF_8));
	}

	static RespuestaRecepcion parsearRecepcion(byte[] soap) {
		Document doc = leer(soap);
		fallo(doc);
		Element resp = primero(doc.getDocumentElement(), "RespuestaRecepcionComprobante");
		if (resp == null)
			throw new SriNoDisponibleException("Respuesta inesperada del SRI (recepción)");
		return new RespuestaRecepcion(texto(resp, "estado"), mensajes(resp));
	}

	static RespuestaAutorizacion parsearAutorizacion(String soap) {
		return parsearAutorizacion(soap.getBytes(StandardCharsets.UTF_8));
	}

	static RespuestaAutorizacion parsearAutorizacion(byte[] soap) {
		Document doc = leer(soap);
		fallo(doc);
		Element resp = primero(doc.getDocumentElement(), "RespuestaAutorizacionComprobante");
		if (resp == null)
			throw new SriNoDisponibleException("Respuesta inesperada del SRI (autorización)");
		Element aut = primero(resp, "autorizacion");
		if (aut == null) // el SRI aun no tiene el comprobante
			return new RespuestaAutorizacion(null, null, null, List.of());
		LocalDateTime fecha = null;
		String f = texto(aut, "fechaAutorizacion");
		if (f != null && !f.isBlank()) {
			try {
				fecha = OffsetDateTime.parse(f).toLocalDateTime();
			} catch (Exception e) {
				try {
					fecha = LocalDateTime.parse(f);
				} catch (Exception ignorada) {
					// la fecha es informativa
				}
			}
		}
		return new RespuestaAutorizacion(texto(aut, "estado"), texto(aut, "numeroAutorizacion"), fecha, mensajes(aut));
	}

	private static void fallo(Document doc) {
		Element f = primero(doc.getDocumentElement(), "Fault");
		if (f != null) {
			String detalle = texto(f, "faultstring");
			throw new SriNoDisponibleException("El SRI devolvió un error: " + (detalle == null ? "desconocido" : detalle));
		}
	}

	private static List<MensajeSri> mensajes(Element padre) {
		List<MensajeSri> lista = new ArrayList<>();
		NodeList todos = padre.getElementsByTagName("*");
		for (int i = 0; i < todos.getLength(); i++) {
			Element e = (Element) todos.item(i);
			// un <mensaje> que contiene <identificador> (el otro <mensaje> es solo el texto)
			if ("mensaje".equals(nombreLocal(e)) && primero(e, "identificador") != null) {
				lista.add(new MensajeSri(texto(e, "identificador"), texto(e, "mensaje"),
						texto(e, "informacionAdicional"), texto(e, "tipo")));
			}
		}
		return lista;
	}

	private static String nombreLocal(Node n) {
		return n.getLocalName() != null ? n.getLocalName() : n.getNodeName().replaceAll("^.*:", "");
	}

	private static Element primero(Element padre, String nombre) {
		NodeList todos = padre.getElementsByTagName("*");
		for (int i = 0; i < todos.getLength(); i++)
			if (nombre.equals(nombreLocal(todos.item(i)))) return (Element) todos.item(i);
		return null;
	}

	/** Texto del primer hijo DIRECTO con ese nombre (evita confundir el <mensaje> interno con el externo). */
	private static String texto(Element padre, String nombre) {
		for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling())
			if (n.getNodeType() == Node.ELEMENT_NODE && nombre.equals(nombreLocal(n))) return n.getTextContent();
		return null;
	}

	private static Document leer(byte[] soap) {
		try {
			DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
			dbf.setNamespaceAware(true);
			dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			return dbf.newDocumentBuilder().parse(new ByteArrayInputStream(soap));
		} catch (Exception e) {
			throw new SriNoDisponibleException("No se pudo leer la respuesta del SRI", e);
		}
	}
}
