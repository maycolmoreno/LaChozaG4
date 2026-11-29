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

	/** Siguiente numero del punto de emision para ese tipo de comprobante (01 factura, 04 nota de credito); atomico. */
	int siguienteSecuencial(String tipoComprobante, int ambiente, String establecimiento, String puntoEmision);
}
