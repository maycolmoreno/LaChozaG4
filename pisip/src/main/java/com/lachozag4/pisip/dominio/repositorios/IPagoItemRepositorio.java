package com.lachozag4.pisip.dominio.repositorios;

import java.util.List;

import com.lachozag4.pisip.dominio.entidades.PagoItem;

public interface IPagoItemRepositorio {

	void guardarTodos(int idpago, List<PagoItem> items);

	/** Unidades de la linea ya cubiertas por pagos vigentes (los anulados no cuentan). */
	int cantidadPagadaDetalle(int iddetalle);

	List<PagoItem> listarPorPago(int idpago);
}
