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
				.orElseGet(() -> new Negocio("Mi negocio", "Restaurante", null, "$", null, null, null, null, "001", "001",
						"Contribuyente Régimen RIMPE", 1));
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
		jpa.setRuc(negocio.getRuc());
		jpa.setRazonSocial(negocio.getRazonSocial());
		jpa.setDireccionMatriz(negocio.getDireccionMatriz());
		jpa.setEstablecimiento(negocio.getEstablecimiento());
		jpa.setPuntoEmision(negocio.getPuntoEmision());
		jpa.setLeyendaRegimen(negocio.getLeyendaRegimen());
		jpa.setAmbiente((short) negocio.getAmbiente());
		return aDominio(jpaRepository.save(jpa));
	}

	private Negocio aDominio(NegocioJpa j) {
		return new Negocio(j.getNombre(), j.getTipo(), j.getLogoUrl(), j.getSimboloMoneda(), j.getPieComprobante(),
				j.getRuc(), j.getRazonSocial(), j.getDireccionMatriz(), j.getEstablecimiento(), j.getPuntoEmision(),
				j.getLeyendaRegimen(), j.getAmbiente());
	}
}
