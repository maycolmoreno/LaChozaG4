package com.lachozag4.pisip.dominio.repositorios;

import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;

public interface IFirmaRepositorio {

	Optional<FirmaElectronica> obtener();

	/** Guarda la firma (reemplaza la anterior). */
	void guardar(FirmaElectronica firma);

	void eliminar();
}
