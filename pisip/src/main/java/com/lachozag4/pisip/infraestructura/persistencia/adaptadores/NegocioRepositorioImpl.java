package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.NegocioJpa;
import com.lachozag4.pisip.infraestructura.repositorios.INegocioJpaRepositorio;

public class NegocioRepositorioImpl implements INegocioRepositorio {

	private static final int ID = 1;

	private final INegocioJpaRepositorio jpaRepository;

	public NegocioRepositorioImpl(INegocioJpaRepositorio jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public Negocio obtener() {
		return jpaRepository.findById(ID).map(this::aDominio)
				.orElseGet(() -> new Negocio("Mi negocio", "Restaurante", null, "$", null));
	}

	@Override
	public Negocio guardar(Negocio negocio) {
		var jpa = jpaRepository.findById(ID).orElseGet(NegocioJpa::new);
		jpa.setIdnegocio(ID);
		jpa.setNombre(negocio.getNombre());
		jpa.setTipo(negocio.getTipo());
		jpa.setLogoUrl(negocio.getLogoUrl());
		jpa.setSimboloMoneda(negocio.getSimboloMoneda());
		jpa.setPieComprobante(negocio.getPieComprobante());
		return aDominio(jpaRepository.save(jpa));
	}

	private Negocio aDominio(NegocioJpa j) {
		return new Negocio(j.getNombre(), j.getTipo(), j.getLogoUrl(), j.getSimboloMoneda(), j.getPieComprobante());
	}
}
