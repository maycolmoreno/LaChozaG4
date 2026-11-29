package com.lachozag4.pisip.dominio.repositorios;

import java.time.LocalDate;
import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Pago;

public interface IPagoRepositorio {

	Pago guardar(Pago pago);

	java.util.Optional<Pago> buscarPorId(int idpago);

	List<Pago> listarPorCuenta(int idcuenta);

	List<Pago> listarPorCaja(int idcaja);

	List<Pago> listarPorFecha(LocalDate fecha);

	double totalPagadoCuenta(int idcuenta);

	double totalPagadoCaja(int idcaja);

	/** Propinas del turno (sin pagos anulados). */
	double totalPropinasCaja(int idcaja);
}
