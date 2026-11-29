package com.lachozag4.pisip.aplicacion.casosuso.impl;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.INegocioUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;

public class NegocioUseCaseImpl implements INegocioUseCase {

	private final INegocioRepositorio repositorio;

	public NegocioUseCaseImpl(INegocioRepositorio repositorio) {
		this.repositorio = repositorio;
	}

	@Override
	public Negocio obtener() {
		return repositorio.obtener();
	}

	@Override
	public Negocio actualizar(Negocio negocio) {
		if (negocio.getNombre() == null || negocio.getNombre().isBlank())
			throw new BusinessException("El nombre del negocio es obligatorio");
		if (negocio.getSimboloMoneda() == null || negocio.getSimboloMoneda().isBlank())
			throw new BusinessException("El simbolo de la moneda es obligatorio");
		String ruc = vacioANulo(negocio.getRuc());
		if (ruc != null && !com.lachozag4.pisip.dominio.servicios.IdentificacionEcuador.rucValido(ruc))
			throw new BusinessException("El RUC no es válido: debe tener 13 dígitos y un número correcto");
		String establecimiento = vacioAValor(negocio.getEstablecimiento(), "001");
		String puntoEmision = vacioAValor(negocio.getPuntoEmision(), "001");
		if (!establecimiento.matches("\\d{3}") || !puntoEmision.matches("\\d{3}"))
			throw new BusinessException("El establecimiento y el punto de emisión deben tener 3 dígitos (ej. 001)");
		if (negocio.getAmbiente() != 1 && negocio.getAmbiente() != 2)
			throw new BusinessException("El ambiente debe ser 1 (pruebas) o 2 (producción)");
		return repositorio.guardar(new Negocio(
				negocio.getNombre().trim(),
				vacioAValor(negocio.getTipo(), "Restaurante"),
				vacioANulo(negocio.getLogoUrl()),
				negocio.getSimboloMoneda().trim(),
				vacioANulo(negocio.getPieComprobante()),
				ruc,
				vacioANulo(negocio.getRazonSocial()),
				vacioANulo(negocio.getDireccionMatriz()),
				establecimiento,
				puntoEmision,
				vacioAValor(negocio.getLeyendaRegimen(), "Contribuyente Régimen RIMPE"),
				negocio.getAmbiente()));
	}

	private static String vacioANulo(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static String vacioAValor(String s, String valor) {
		return s == null || s.isBlank() ? valor : s.trim();
	}
}
