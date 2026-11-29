package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import com.lachozag4.pisip.dominio.entidades.Negocio;

public interface INegocioUseCase {

	Negocio obtener();

	Negocio actualizar(Negocio negocio);
}
