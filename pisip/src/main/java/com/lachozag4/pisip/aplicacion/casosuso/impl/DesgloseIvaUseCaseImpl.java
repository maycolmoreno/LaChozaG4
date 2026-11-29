package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IDesgloseIvaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.resultado.DesgloseIvaResultado;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.CalculoIva;

public class DesgloseIvaUseCaseImpl implements IDesgloseIvaUseCase {

	private final ICuentaRepositorio cuentaRepositorio;
	private final IPedidoRepositorio pedidoRepositorio;

	public DesgloseIvaUseCaseImpl(ICuentaRepositorio cuentaRepositorio, IPedidoRepositorio pedidoRepositorio) {
		this.cuentaRepositorio = cuentaRepositorio;
		this.pedidoRepositorio = pedidoRepositorio;
	}

	@Override
	public DesgloseIvaResultado obtener(int idcuenta) {
		cuentaRepositorio.buscarPorId(idcuenta)
				.orElseThrow(() -> new NotFoundException("Cuenta no encontrada con ID: " + idcuenta));

		// Importe (con IVA incluido) acumulado por tarifa
		Map<Double, Double> porTarifa = new TreeMap<>();
		for (Pedido pedido : pedidoRepositorio.listarPorCuenta(idcuenta)) {
			if (Pedido.ESTADO_CANCELADO.equals(pedido.getEstado()) || pedido.getDetalles() == null) {
				continue;
			}
			for (var d : pedido.getDetalles()) {
				double tarifa = d.getProducto() != null ? d.getProducto().getTarifaIva() : CalculoIva.TARIFA_GENERAL;
				porTarifa.merge(tarifa, d.calcularSubtotal(), Double::sum);
			}
		}

		var lineas = new ArrayList<DesgloseIvaResultado.Linea>();
		double subtotal = 0;
		double iva = 0;
		double total = 0;
		for (var e : porTarifa.entrySet()) {
			double importe = CalculoIva.redondear(e.getValue());
			double base = CalculoIva.base(importe, e.getKey());
			double impuesto = CalculoIva.iva(importe, e.getKey());
			lineas.add(new DesgloseIvaResultado.Linea(e.getKey(), base, impuesto, importe));
			subtotal += base;
			iva += impuesto;
			total += importe;
		}
		return new DesgloseIvaResultado(lineas, CalculoIva.redondear(subtotal), CalculoIva.redondear(iva),
				CalculoIva.redondear(total));
	}
}
