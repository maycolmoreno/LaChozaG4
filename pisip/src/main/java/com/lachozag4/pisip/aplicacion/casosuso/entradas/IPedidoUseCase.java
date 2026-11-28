package com.lachozag4.pisip.aplicacion.casosuso.entradas;

import java.time.LocalDateTime;
import java.util.List;

import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.ResultadoPaginado;

public interface IPedidoUseCase {

	Pedido crear(Pedido pedido);

	Pedido crearConCuenta(Pedido pedido, String estadoDestino);

	Pedido obtenerPorId(int idpedido);

	Pedido obtenerRecientePorCuenta(int idcuenta);

	List<Pedido> listar();

	Pedido actualizar(int idpedido, Pedido pedido);

	Pedido cambiarEstado(int idpedido, String estado);

	/**
	 * Cancela un pedido registrando el motivo (obligatorio). El ADMIN puede cancelar cualquier pedido activo;
	 * los demas roles solo sus propios pedidos y mientras sigan PENDIENTES (antes de enviarse a cocina o barra).
	 */
	Pedido cancelar(int idpedido, String motivo, String solicitante, boolean esAdmin);

	/**
	 * Marca como terminada la parte de un pedido en produccion. Con destino COCINA o BAR termina solo esa
	 * parte (el pedido pasa a LISTO_PARA_ENTREGA cuando todas estan listas); con destino null termina todas.
	 */
	Pedido marcarListo(int idpedido, String destino);

	/**
	 * Cocina o barra devuelven al camarero un pedido que no pueden preparar (motivo obligatorio): vuelve a
	 * PENDIENTE para corregirse. Con destino COCINA o BAR solo si ese area tiene trabajo pendiente; con
	 * destino null (ADMIN), cualquier pedido en produccion.
	 */
	Pedido devolver(int idpedido, String motivo, String destino);

	/** Pedidos en produccion con trabajo pendiente para el destino indicado (COCINA o BAR). */
	List<Pedido> listarPendientesDe(String destino);

	void eliminar(int idpedido);

	/**
	 * Listado paginado con filtros opcionales (estado, texto libre, rango de fechas).
	 */
	ResultadoPaginado<Pedido> listarPaginado(String estado, String q,
			LocalDateTime fechaDesde, LocalDateTime fechaHasta,
			int page, int size);
}