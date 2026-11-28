package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Cuenta;

public interface ICuentaUseCase {

	Cuenta crear(Cuenta cuenta);

	Cuenta obtenerPorId(int idcuenta);

	Cuenta obtenerAbiertaPorMesa(int idMesa);

	List<Cuenta> listar();

	List<Cuenta> listarAbiertas();

	Cuenta cambiarEstado(int idcuenta, String nuevoEstado);

	void eliminar(int idcuenta);

	/**
	 * Cierra una cuenta abierta que no tiene nada que cobrar (total 0), liberando la mesa.
	 */
	Cuenta cerrarSinCobro(int idcuenta);

	/**
	 * Agrega un pedido existente a una cuenta y recalcula el total.
	 */
	Cuenta agregarPedido(int idcuenta, int idpedido);

	/**
	 * Asigna o reemplaza el cliente de una cuenta abierta.
	 */
	Cuenta asignarCliente(int idcuenta, int idCliente);
}
