package com.lachozag4.pisip.dominio.repositorios;

import com.lachozag4.pisip.dominio.entidades.Negocio;

public interface INegocioRepositorio {

	Negocio obtener();

	Negocio guardar(Negocio negocio);
}
