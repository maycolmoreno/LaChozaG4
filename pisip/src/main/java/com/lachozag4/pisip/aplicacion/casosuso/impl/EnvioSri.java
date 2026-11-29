package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import com.lachozag4.pisip.aplicacion.excepciones.SriNoDisponibleException;
import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.dominio.servicios.IServicioSri.MensajeSri;

/**
 * Envia un comprobante firmado al SRI y consulta su autorizacion. Lo usan las facturas y las notas de credito:
 * devuelve el estado en que queda (AUTORIZADA, RECHAZADA, ENVIADA o ERROR) sin tocar la base de datos.
 */
final class EnvioSri {

	private static final int INTENTOS_AUTORIZACION = 3;

	record Resultado(String estado, String numeroAutorizacion, LocalDateTime fecha, String mensajes) {
		boolean autorizada() {
			return Factura.AUTORIZADA.equals(estado);
		}
	}

	private final IServicioSri sri;
	private final Duration pausaEntreConsultas;

	EnvioSri(IServicioSri sri, Duration pausaEntreConsultas) {
		this.sri = sri;
		this.pausaEntreConsultas = pausaEntreConsultas;
	}

	/**
	 * @param comprobante texto para los mensajes ("la factura", "la nota de crédito")
	 * @param alRecibir se ejecuta cuando el SRI ya recibio el comprobante (para guardar ese avance)
	 */
	Resultado enviar(String xmlFirmado, String claveAcceso, int ambiente, String comprobante, Runnable alRecibir) {
		try {
			var recepcion = sri.enviar(xmlFirmado, ambiente);
			boolean yaRegistrado = recepcion.mensajes().stream().anyMatch(m -> "43".equals(m.identificador()));
			if (!recepcion.recibida() && !yaRegistrado)
				return new Resultado(Factura.RECHAZADA, null, null,
						textoMensajes(recepcion.mensajes(), "El SRI devolvió el comprobante"));
			if (alRecibir != null) alRecibir.run();
			return consultar(claveAcceso, ambiente, comprobante);
		} catch (SriNoDisponibleException e) {
			return new Resultado(Factura.ERROR, null, null, e.getMessage());
		}
	}

	Resultado consultar(String claveAcceso, int ambiente, String comprobante) {
		try {
			for (int intento = 1; intento <= INTENTOS_AUTORIZACION; intento++) {
				var aut = sri.consultarAutorizacion(claveAcceso, ambiente);
				if (aut.autorizado())
					return new Resultado(Factura.AUTORIZADA, aut.numeroAutorizacion(), aut.fechaAutorizacion(), null);
				if (aut.estado() != null && aut.estado().toUpperCase().contains("NO AUTORIZADO"))
					return new Resultado(Factura.RECHAZADA, null, null,
							textoMensajes(aut.mensajes(), "El SRI no autorizó " + comprobante));
				if (intento < INTENTOS_AUTORIZACION) pausar();
			}
			// el SRI aun lo esta procesando: queda ENVIADA y se consulta luego
			return new Resultado(Factura.ENVIADA, null, null,
					"El SRI aún está procesando " + comprobante + ". Consulta de nuevo en unos minutos.");
		} catch (SriNoDisponibleException e) {
			return new Resultado(Factura.ENVIADA, null, null, "No se pudo consultar la autorización: " + e.getMessage());
		}
	}

	private void pausar() {
		try {
			Thread.sleep(pausaEntreConsultas.toMillis());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static String textoMensajes(List<MensajeSri> mensajes, String porDefecto) {
		if (mensajes == null || mensajes.isEmpty()) return porDefecto;
		return mensajes.stream().map(MensajeSri::comoTexto).collect(Collectors.joining(" | "));
	}
}
