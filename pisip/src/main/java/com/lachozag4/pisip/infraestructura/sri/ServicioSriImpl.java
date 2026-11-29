package com.lachozag4.pisip.infraestructura.sri;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.dominio.servicios.ICifrador;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;

/**
 * Implementacion real del puerto del SRI. La firma electronica se toma de la que el administrador cargo en el
 * sistema (guardada cifrada en la base de datos); si no hay, se usan las variables de entorno SRI_FIRMA_RUTA y
 * SRI_FIRMA_CLAVE como respaldo.
 */
public class ServicioSriImpl implements IServicioSri {

	private final IFirmaRepositorio firmaRepositorio;
	private final ICifrador cifrador;
	private final String rutaFirmaEntorno;
	private final char[] claveFirmaEntorno;
	private final SriSoapCliente cliente;
	private volatile XadesBesFirmador firmadorEntorno;

	public ServicioSriImpl(IFirmaRepositorio firmaRepositorio, ICifrador cifrador, String rutaFirmaEntorno,
			String claveFirmaEntorno, Duration tiempoEspera) {
		this.firmaRepositorio = firmaRepositorio;
		this.cifrador = cifrador;
		this.rutaFirmaEntorno = rutaFirmaEntorno == null ? "" : rutaFirmaEntorno.trim();
		this.claveFirmaEntorno = claveFirmaEntorno == null ? new char[0] : claveFirmaEntorno.toCharArray();
		this.cliente = new SriSoapCliente(tiempoEspera);
	}

	@Override
	public boolean firmaConfigurada() {
		return firmaRepositorio.obtener().isPresent() || firmaDeEntornoDisponible();
	}

	@Override
	public String firmar(String xmlFactura) {
		var guardada = firmaRepositorio.obtener();
		if (guardada.isPresent()) {
			FirmaElectronica f = guardada.get();
			char[] clave = cifrador.descifrar(f.claveCifrada()).toCharArray();
			return new XadesBesFirmador(f.archivo(), clave).firmar(xmlFactura);
		}
		return firmadorDeEntorno().firmar(xmlFactura);
	}

	@Override
	public RespuestaRecepcion enviar(String xmlFirmado, int ambiente) {
		return cliente.recibir(xmlFirmado, ambiente);
	}

	@Override
	public RespuestaAutorizacion consultarAutorizacion(String claveAcceso, int ambiente) {
		return cliente.autorizar(claveAcceso, ambiente);
	}

	private boolean firmaDeEntornoDisponible() {
		return !rutaFirmaEntorno.isEmpty() && claveFirmaEntorno.length > 0 && Files.isRegularFile(Path.of(rutaFirmaEntorno));
	}

	private XadesBesFirmador firmadorDeEntorno() {
		XadesBesFirmador f = firmadorEntorno;
		if (f == null) {
			if (!firmaDeEntornoDisponible())
				throw new IllegalStateException("No hay una firma electrónica configurada");
			synchronized (this) {
				if (firmadorEntorno == null)
					firmadorEntorno = new XadesBesFirmador(rutaFirmaEntorno, claveFirmaEntorno);
				f = firmadorEntorno;
			}
		}
		return f;
	}
}
