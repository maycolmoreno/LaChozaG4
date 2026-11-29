package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.FirmaElectronicaJpa;
import com.lachozag4.pisip.infraestructura.repositorios.IFirmaElectronicaJpaRepositorio;

public class FirmaRepositorioImpl implements IFirmaRepositorio {

	private static final int ID = 1;

	private final IFirmaElectronicaJpaRepositorio jpa;

	public FirmaRepositorioImpl(IFirmaElectronicaJpaRepositorio jpa) {
		this.jpa = jpa;
	}

	@Override
	public Optional<FirmaElectronica> obtener() {
		return jpa.findById(ID).map(e -> new FirmaElectronica(e.getArchivo(), e.getClaveCifrada(), e.getTitular(),
				e.getValidoDesde(), e.getValidoHasta(), e.getSubidaPor(), e.getFecha()));
	}

	@Override
	public void guardar(FirmaElectronica f) {
		FirmaElectronicaJpa e = jpa.findById(ID).orElseGet(FirmaElectronicaJpa::new);
		e.setId(ID);
		e.setArchivo(f.archivo());
		e.setClaveCifrada(f.claveCifrada());
		e.setTitular(f.titular());
		e.setValidoDesde(f.validoDesde());
		e.setValidoHasta(f.validoHasta());
		e.setSubidaPor(f.subidaPor());
		e.setFecha(f.fecha());
		jpa.save(e);
	}

	@Override
	public void eliminar() {
		jpa.deleteById(ID);
	}
}
