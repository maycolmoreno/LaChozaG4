package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.entidades.ConfiguracionCorreo;
import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.dominio.servicios.ICifrador;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.infraestructura.sri.XadesBesFirmador;

public class AjustesFacturacionUseCaseImpl implements IAjustesFacturacionUseCase {

	private static final int MAXIMO_ARCHIVO_BYTES = 1_000_000;
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final IFirmaRepositorio firmaRepositorio;
	private final IConfiguracionCorreoRepositorio correoRepositorio;
	private final ICifrador cifrador;
	private final IServicioSri sri;
	private final IEnviadorCorreo correo;
	private final INegocioRepositorio negocioRepositorio;

	public AjustesFacturacionUseCaseImpl(IFirmaRepositorio firmaRepositorio, IConfiguracionCorreoRepositorio correoRepositorio,
			ICifrador cifrador, IServicioSri sri, IEnviadorCorreo correo, INegocioRepositorio negocioRepositorio) {
		this.firmaRepositorio = firmaRepositorio;
		this.correoRepositorio = correoRepositorio;
		this.cifrador = cifrador;
		this.sri = sri;
		this.correo = correo;
		this.negocioRepositorio = negocioRepositorio;
	}

	// ───────────── Firma electronica ─────────────

	@Override
	public EstadoFirma estadoFirma() {
		var guardada = firmaRepositorio.obtener();
		if (guardada.isPresent()) {
			FirmaElectronica f = guardada.get();
			LocalDate hoy = LocalDate.now();
			return new EstadoFirma(true, "BASE_DE_DATOS", f.titular(), f.validoDesde(), f.validoHasta(),
					ChronoUnit.DAYS.between(hoy, f.validoHasta()), f.validoHasta().isBefore(hoy), f.subidaPor(), f.fecha());
		}
		boolean entorno = sri.firmaConfigurada();
		return new EstadoFirma(entorno, entorno ? "ENTORNO" : "NINGUNA", null, null, null, 0, false, null, null);
	}

	@Override
	public EstadoFirma guardarFirma(byte[] archivo, String clave, String usuario) {
		if (archivo == null || archivo.length == 0)
			throw new BusinessException("Elige el archivo .p12 de tu firma electrónica");
		if (archivo.length > MAXIMO_ARCHIVO_BYTES)
			throw new BusinessException("El archivo es demasiado grande para ser una firma electrónica");
		if (clave == null || clave.isBlank())
			throw new BusinessException("Escribe la clave de la firma electrónica");

		XadesBesFirmador.InfoFirma info;
		try {
			info = XadesBesFirmador.inspeccionar(archivo, clave.toCharArray());
		} catch (IllegalStateException e) {
			throw new BusinessException(e.getMessage());
		}
		LocalDate hoy = LocalDate.now();
		if (info.validoHasta().isBefore(hoy))
			throw new BusinessException("La firma electrónica está vencida desde el " + info.validoHasta().format(FECHA));
		if (info.validoDesde().isAfter(hoy))
			throw new BusinessException("La firma electrónica todavía no está vigente: empieza el " + info.validoDesde().format(FECHA));

		firmaRepositorio.guardar(new FirmaElectronica(archivo, cifrador.cifrar(clave), info.titular(), info.validoDesde(),
				info.validoHasta(), usuario, LocalDateTime.now()));
		return estadoFirma();
	}

	@Override
	public void eliminarFirma() {
		firmaRepositorio.eliminar();
	}

	// ───────────── Correo ─────────────

	@Override
	public EstadoCorreo estadoCorreo() {
		var guardada = correoRepositorio.obtener();
		if (guardada.isPresent()) {
			ConfiguracionCorreo c = guardada.get();
			return new EstadoCorreo(correo.configurado(), "BASE_DE_DATOS", c.host(), c.puerto(), c.usuario(),
					c.claveCifrada() != null && !c.claveCifrada().isBlank(), c.remitente());
		}
		boolean entorno = correo.configurado();
		return new EstadoCorreo(entorno, entorno ? "ENTORNO" : "NINGUNA", null, 587, null, false, null);
	}

	@Override
	public EstadoCorreo guardarCorreo(DatosCorreo d, String usuario) {
		if (d == null || d.host() == null || d.host().isBlank())
			throw new BusinessException("Escribe el servidor de correo (por ejemplo smtp.gmail.com)");
		if (d.puerto() < 1 || d.puerto() > 65535)
			throw new BusinessException("El puerto debe estar entre 1 y 65535 (normalmente 587 o 465)");
		String remitente = d.remitente() == null ? "" : d.remitente().trim();
		if (!remitente.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			throw new BusinessException("Escribe un correo remitente válido");

		String user = d.usuario() == null ? "" : d.usuario().trim();
		String claveCifrada;
		if (d.clave() != null && !d.clave().isBlank()) {
			claveCifrada = cifrador.cifrar(d.clave());
		} else {
			// clave vacia = conservar la ya guardada
			claveCifrada = correoRepositorio.obtener().map(ConfiguracionCorreo::claveCifrada).orElse(null);
			if (!user.isEmpty() && (claveCifrada == null || claveCifrada.isBlank()))
				throw new BusinessException("Escribe la clave del correo");
		}
		if (user.isEmpty()) claveCifrada = null;

		correoRepositorio.guardar(new ConfiguracionCorreo(d.host().trim(), d.puerto(), user.isEmpty() ? null : user,
				claveCifrada, remitente, usuario, LocalDateTime.now()));
		return estadoCorreo();
	}

	@Override
	public void eliminarCorreo() {
		correoRepositorio.eliminar();
	}

	@Override
	public void probarCorreo(String destino) {
		String para = destino == null ? "" : destino.trim();
		if (!para.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			throw new BusinessException("Escribe el correo al que quieres enviar la prueba");
		if (!correo.configurado())
			throw new BusinessException("Primero configura el servidor de correo");
		String negocio = negocioRepositorio.obtener().getNombre();
		try {
			correo.enviar(negocio, para, "Prueba de correo - " + negocio,
					"Este es un correo de prueba de " + negocio + ".\n\nSi lo recibiste, el envío de facturas por correo funciona.\n",
					List.of());
		} catch (CorreoException e) {
			throw new BusinessException(e.getMessage());
		}
	}
}
