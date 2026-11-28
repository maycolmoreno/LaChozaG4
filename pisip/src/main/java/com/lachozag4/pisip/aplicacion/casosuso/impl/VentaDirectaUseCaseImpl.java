package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPagoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPedidoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IVentaDirectaUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.Cliente;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Usuario;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class VentaDirectaUseCaseImpl implements IVentaDirectaUseCase {

	private final IPedidoUseCase pedidoUseCase;
	private final ICuentaRepositorio cuentaRepositorio;
	private final IPedidoRepositorio pedidoRepositorio;
	private final IPagoUseCase pagoUseCase;
	private final ICajaTurnoRepositorio cajaRepositorio;

	@Override
	@Transactional
	public Pedido registrar(Usuario usuario, Cliente cliente, List<PedidoDetalle> detalles, String metodo,
			String referencia) {
		if (usuario == null) {
			throw new BusinessException("El usuario que registra la venta es obligatorio");
		}
		if (detalles == null || detalles.isEmpty()) {
			throw new BusinessException("La venta debe contener al menos un item");
		}
		// Solo servicios: la comida debe ir por el flujo normal (mesa -> cocina).
		detalles.forEach(d -> {
			if (d.getProducto().isControlaStock()) {
				throw new BusinessException("La venta directa solo admite servicios sin cocina. '"
						+ d.getProducto().getNombre() + "' debe registrarse en un pedido de mesa.");
			}
		});
		// Falla rapido, antes de crear nada
		cajaRepositorio.buscarCajaAbierta()
				.orElseThrow(() -> new BusinessException("No hay una caja abierta. Abra caja antes de registrar ventas."));

		double total = detalles.stream().mapToDouble(d -> d.getCantidad() * d.getPrecioUnitario()).sum();
		if (total <= 0) {
			throw new BusinessException("El total de la venta debe ser mayor a 0");
		}

		LocalDateTime ahora = LocalDateTime.now();
		Pedido nuevo = new Pedido(0, ahora, null, null, null, Pedido.ESTADO_PENDIENTE, "Venta directa", usuario,
				null, cliente, null, detalles);
		detalles.forEach(d -> d.setFkPedido(nuevo));

		// crear() deja el pedido COMPLETADO al ser solo servicios
		Pedido creado = pedidoUseCase.crear(nuevo);

		Cuenta cuenta = cuentaRepositorio
				.guardar(new Cuenta(0, ahora, null, Cuenta.ESTADO_ABIERTA, 0.0, null, cliente));
		Pedido asociado = pedidoRepositorio.actualizar(creado.conCuenta(cuenta));
		cuentaRepositorio.actualizar(cuenta.conTotal(total));

		// Cobra el total completo: la cuenta pasa a PAGADA y queda en el cuadre de caja
		pagoUseCase.registrarPago(cuenta.getIdcuenta(), total, metodo, referencia, usuario.getUsername());

		return pedidoRepositorio.buscarPorId(asociado.getIdpedido()).orElse(asociado);
	}
}
