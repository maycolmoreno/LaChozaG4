package com.lachozag4.pisip.dominio.repositorios;

import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.ConfiguracionCorreo;

public interface IConfiguracionCorreoRepositorio {

	Optional<ConfiguracionCorreo> obtener();

	/** Guarda la configuracion (reemplaza la anterior). */
	void guardar(ConfiguracionCorreo configuracion);

	void eliminar();
}
