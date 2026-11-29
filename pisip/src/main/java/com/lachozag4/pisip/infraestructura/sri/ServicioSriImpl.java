package com.lachozag4.pisip.infraestructura.sri;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import com.lachozag4.pisip.dominio.servicios.IServicioSri;

/**
 * Implementacion real del puerto del SRI. La firma electronica (.p12) y su clave se configuran en el servidor
 * (SRI_FIRMA_RUTA y SRI_FIRMA_CLAVE); nunca se guardan en la base de datos ni en el repositorio.
 */
public class ServicioSriImpl implements IServicioSri {

	private final String rutaFirma;
	private final char[] claveFirma;
	private final SriSoapCliente cliente;
	private volatile XadesBesFirmador firmador;

	public ServicioSriImpl(String rutaFirma, String claveFirma, Duration tiempoEspera) {
		this.rutaFirma = rutaFirma == null ? "" : rutaFirma.trim();
		this.claveFirma = claveFirma == null ? new char[0] : claveFirma.toCharArray();
		this.cliente = new SriSoapCliente(tiempoEspera);
	}

	@Override
	public boolean firmaConfigurada() {
		return !rutaFirma.isEmpty() && claveFirma.length > 0 && Files.isRegularFile(Path.of(rutaFirma));
	}

	@Override
	public String firmar(String xmlFactura) {
		return firmador().firmar(xmlFactura);
	}

	@Override
	public RespuestaRecepcion enviar(String xmlFirmado, int ambiente) {
		return cliente.recibir(xmlFirmado, ambiente);
	}

	@Override
	public RespuestaAutorizacion consultarAutorizacion(String claveAcceso, int ambiente) {
		return cliente.autorizar(claveAcceso, ambiente);
	}

	private XadesBesFirmador firmador() {
		XadesBesFirmador f = firmador;
		if (f == null) {
			synchronized (this) {
				if (firmador == null)
					firmador = new XadesBesFirmador(rutaFirma, claveFirma);
				f = firmador;
			}
		}
		return f;
	}
}
