package com.lachozag4.pisip.dominio.repositorios;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.NotaCredito;

public interface INotaCreditoRepositorio {

	NotaCredito guardar(NotaCredito nota);

	Optional<NotaCredito> buscarPorId(int idnota);

	List<NotaCredito> listarPorFactura(int idfactura);

	List<NotaCredito> listarPorFecha(LocalDate fecha);
}
