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
		return repositorio.guardar(new Negocio(
				negocio.getNombre().trim(),
				vacioAValor(negocio.getTipo(), "Restaurante"),
				vacioANulo(negocio.getLogoUrl()),
				negocio.getSimboloMoneda().trim(),
				vacioANulo(negocio.getPieComprobante())));
	}

	private static String vacioANulo(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static String vacioAValor(String s, String valor) {
		return s == null || s.isBlank() ? valor : s.trim();
	}
}
