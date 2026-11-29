package com.lachozag4.pisip.dominio.repositorios;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.Factura;

public interface IFacturaRepositorio {

	Factura guardar(Factura factura);

	Optional<Factura> buscarPorId(int idfactura);

	List<Factura> listarPorCuenta(int idcuenta);

	List<Factura> listarPorFecha(LocalDate fecha);

	/** Siguiente numero de factura del punto de emision; se entrega una sola vez (atomico). */
	int siguienteSecuencial(int ambiente, String establecimiento, String puntoEmision);
}
