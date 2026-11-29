package com.lachozag4.pisip.infraestructura.correo;

import java.util.List;

import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.dominio.servicios.ICifrador;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;

/**
 * Envia correo con el servidor que el administrador configuro en el sistema (clave cifrada en la base de datos);
 * si no hay, usa las variables de entorno MAIL_* como respaldo.
 */
public class CorreoConfigurable implements IEnviadorCorreo {

	private final IConfiguracionCorreoRepositorio repositorio;
	private final ICifrador cifrador;
	private final CorreoSmtp deEntorno;

	public CorreoConfigurable(IConfiguracionCorreoRepositorio repositorio, ICifrador cifrador, CorreoSmtp deEntorno) {
		this.repositorio = repositorio;
		this.cifrador = cifrador;
		this.deEntorno = deEntorno;
	}

	@Override
	public boolean configurado() {
		try {
			return actual().configurado();
		} catch (CorreoException e) {
			return false;
		}
	}

	@Override
	public void enviar(String nombreRemitente, String para, String asunto, String cuerpo, List<Adjunto> adjuntos) {
		actual().enviar(nombreRemitente, para, asunto, cuerpo, adjuntos);
	}

	private CorreoSmtp actual() {
		var config = repositorio.obtener();
		if (config.isEmpty()) return deEntorno;
		var c = config.get();
		String clave = "";
		if (c.claveCifrada() != null && !c.claveCifrada().isBlank()) {
			try {
				clave = cifrador.descifrar(c.claveCifrada());
			} catch (IllegalStateException e) {
				throw new CorreoException("No se pudo leer la clave del correo guardada: vuelve a configurarla en Configuración", e);
			}
		}
		return CorreoSmtp.desde(c.host(), c.puerto(), c.usuario(), clave, c.remitente());
	}
}
