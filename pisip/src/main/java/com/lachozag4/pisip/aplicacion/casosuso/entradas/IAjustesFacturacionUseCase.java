package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Firma electronica y correo de la facturacion, administrables desde el sistema (solo ADMIN). */
public interface IAjustesFacturacionUseCase {

	/**
	 * origen: BASE_DE_DATOS (cargada en el sistema), ENTORNO (variables del servidor) o NINGUNA.
	 * Nunca incluye el archivo ni la clave.
	 */
	record EstadoFirma(boolean configurada, String origen, String titular, LocalDate validoDesde, LocalDate validoHasta,
			long diasParaVencer, boolean vencida, String subidaPor, LocalDateTime fecha) {
	}

	record EstadoCorreo(boolean configurado, String origen, String host, int puerto, String usuario,
			boolean claveGuardada, String remitente) {
	}

	/** clave vacia = conservar la ya guardada. */
	record DatosCorreo(String host, int puerto, String usuario, String clave, String remitente) {
	}

	EstadoFirma estadoFirma();

	/** Valida el archivo con su clave, lo guarda (clave cifrada) y reemplaza la firma anterior. */
	EstadoFirma guardarFirma(byte[] archivo, String clave, String usuario);

	void eliminarFirma();

	EstadoCorreo estadoCorreo();

	EstadoCorreo guardarCorreo(DatosCorreo datos, String usuario);

	void eliminarCorreo();

	/** Envia un correo de prueba para comprobar el servidor SMTP. */
	void probarCorreo(String destino);
}
