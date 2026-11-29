package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPagoUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.aplicacion.servicios.ComprobanteService;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class PagoUseCaseImpl implements IPagoUseCase {

	private static final Set<String> METODOS_VALIDOS = Set.of(Pago.METODO_EFECTIVO, Pago.METODO_TARJETA,
			Pago.METODO_TRANSFERENCIA, Pago.METODO_OTRO);
	private static final double EPSILON = 0.0001;

	private final IPagoRepositorio pagoRepositorio;
	private final ICuentaRepositorio cuentaRepositorio;
	private final ICajaTurnoRepositorio cajaRepositorio;
	private final IMesaRepositorio mesaRepositorio;
	private final ComprobanteService comprobanteService;
	private final IPedidoRepositorio pedidoRepositorio;
	private final PedidoHistorialService historialService;

	@Override
	@Transactional
	public Pago registrarPago(int idcuenta, double monto, String metodo, String referencia, String usuario) {
		return registrarPago(idcuenta, monto, 0.0, metodo, referencia, usuario);
	}

	@Override
	@Transactional
	public Pago registrarPago(int idcuenta, double monto, double propina, String metodo, String referencia,
			String usuario) {
		if (monto <= 0) {
			throw new BusinessException("El monto del pago debe ser mayor a 0");
		}
		if (propina < 0 || Double.isNaN(propina) || Double.isInfinite(propina)) {
			throw new BusinessException("La propina no puede ser negativa");
		}
		if (metodo == null || metodo.isBlank()) {
			throw new BusinessException("El método de pago es obligatorio");
		}
		String metodoNormalizado = metodo.trim().toUpperCase();
		if (!METODOS_VALIDOS.contains(metodoNormalizado)) {
			throw new BusinessException("Método de pago no válido: " + metodo);
		}
		if (usuario == null || usuario.isBlank()) {
			throw new BusinessException("El usuario que registra el pago es obligatorio");
		}

		Cuenta cuenta = cuentaRepositorio.buscarPorIdParaActualizar(idcuenta)
				.orElseThrow(() -> new NotFoundException("Cuenta no encontrada con ID: " + idcuenta));
		if (!cuenta.estaAbierta()) {
			throw new BusinessException("Solo se pueden registrar pagos en cuentas abiertas");
		}
		if (cuenta.getTotal() <= EPSILON) {
			throw new BusinessException("La cuenta no tiene consumo que cobrar. Cierrala sin cobro.");
		}

		CajaTurno cajaAbierta = cajaRepositorio.buscarCajaAbierta()
				.orElseThrow(() -> new BusinessException("No hay una caja abierta. Abra caja antes de registrar pagos."));

		double totalPagado = pagoRepositorio.totalPagadoCuenta(idcuenta);
		double saldoPendiente = cuenta.getTotal() - totalPagado;
		if (saldoPendiente <= EPSILON) {
			throw new BusinessException("La cuenta ya se encuentra completamente pagada");
		}
		if (monto - saldoPendiente > EPSILON) {
			throw new BusinessException("El pago excede el saldo pendiente de la cuenta");
		}

		Pago pago = new Pago(0, LocalDateTime.now(), monto, metodoNormalizado, referencia, usuario.trim(), idcuenta,
				cajaAbierta.getIdcaja(), propina);
		Pago guardado = pagoRepositorio.guardar(pago);

		double nuevoTotalPagado = totalPagado + monto;
		if (nuevoTotalPagado + EPSILON >= cuenta.getTotal()) {
			Cuenta pagada = cuenta.conEstado(Cuenta.ESTADO_PAGADA, LocalDateTime.now());
			cuentaRepositorio.actualizar(pagada);
			pedidoRepositorio.listarPorCuenta(idcuenta).forEach(pedido -> {
				historialService.registrarEvento(
						pedido.getIdpedido(),
						PedidoHistorialService.ACCION_COBRAR_CUENTA,
						pedido.getEstado(),
						pedido.getEstado(),
						"Cuenta #" + idcuenta + " cobrada completamente");
			});
			// Politica: se puede cobrar en cualquier momento (antes, durante o despues de consumir).
			// Cobrar por adelantado NO libera la mesa mientras haya pedidos sin entregar: el cliente
			// sigue en la mesa. La mesa se libera al completarse el ultimo pedido (PedidoUseCaseImpl).
			Mesa mesa = cuenta.getFkMesa();
			boolean hayPedidosPendientes = mesa != null
					&& pedidoRepositorio.existePedidoActivoPorMesa(mesa.getIdmesa(), 0);
			if (mesa != null && !hayPedidosPendientes) {
				mesaRepositorio.actualizar(mesa.conEstado(true));
				pedidoRepositorio.listarPorCuenta(idcuenta).forEach(pedido -> {
					historialService.registrarEvento(
							pedido.getIdpedido(),
							PedidoHistorialService.ACCION_CERRAR_MESA,
							pedido.getEstado(),
							pedido.getEstado(),
							"Mesa #" + mesa.getNumero() + " liberada por cobro completo");
				});
			}
		}

		return guardado;
	}

	@Override
	@Transactional
	public Pago anularPago(int idcuenta, int idpago, String motivo, String usuario) {
		if (motivo == null || motivo.isBlank()) {
			throw new BusinessException("Indica el motivo de la anulación del pago");
		}
		if (usuario == null || usuario.isBlank()) {
			throw new BusinessException("El usuario que anula el pago es obligatorio");
		}
		Pago pago = pagoRepositorio.buscarPorId(idpago)
				.orElseThrow(() -> new NotFoundException("Pago no encontrado con ID: " + idpago));
		if (pago.getIdcuenta() != idcuenta) {
			throw new BusinessException("El pago no pertenece a la cuenta indicada");
		}
		if (pago.isAnulado()) {
			throw new BusinessException("El pago ya está anulado");
		}
		// Un turno de caja cerrado es definitivo: solo se corrigen pagos del turno abierto.
		CajaTurno cajaAbierta = cajaRepositorio.buscarCajaAbierta()
				.orElseThrow(() -> new BusinessException("No hay una caja abierta. Abra caja antes de anular pagos."));
		if (pago.getIdcaja() != cajaAbierta.getIdcaja()) {
			throw new BusinessException("El pago pertenece a un turno de caja ya cerrado; no se puede anular.");
		}

		Cuenta cuenta = cuentaRepositorio.buscarPorIdParaActualizar(idcuenta)
				.orElseThrow(() -> new NotFoundException("Cuenta no encontrada con ID: " + idcuenta));
		boolean reabrir = Cuenta.ESTADO_PAGADA.equals(cuenta.getEstado());
		Mesa mesa = cuenta.getFkMesa();
		if (reabrir && mesa != null) {
			// Una mesa solo puede tener una cuenta abierta: si ya abrieron otra, no se puede reabrir esta.
			var otra = cuentaRepositorio.buscarAbiertaPorMesa(mesa.getIdmesa());
			if (otra.isPresent() && otra.get().getIdcuenta() != idcuenta) {
				throw new BusinessException(
						"La mesa ya tiene otra cuenta abierta; no se puede reabrir esta cuenta para anular su pago.");
			}
		}

		Pago anulado = pagoRepositorio.guardar(pago.anular(usuario.trim(), motivo.trim(), LocalDateTime.now()));

		if (reabrir) {
			cuentaRepositorio.actualizar(cuenta.comoAbierta());
			if (mesa != null) {
				mesaRepositorio.actualizar(mesa.conEstado(false));
			}
		}

		String detalle = "Pago #" + idpago + " de $" + String.format(java.util.Locale.US, "%.2f", pago.getMonto())
				+ " anulado: " + motivo.trim();
		pedidoRepositorio.listarPorCuenta(idcuenta).forEach(pedido -> historialService.registrarEvento(
				pedido.getIdpedido(), PedidoHistorialService.ACCION_ANULAR_PAGO, pedido.getEstado(),
				pedido.getEstado(), detalle));
		return anulado;
	}

	@Override
	@Transactional
	public Pago registrarPagoConComprobante(int idcuenta, double monto, String metodo, String referencia,
			String usuario, MultipartFile archivo) {
		Pago pago = registrarPago(idcuenta, monto, metodo, referencia, usuario);
		comprobanteService.subirComprobante(pago.getIdpago(), archivo, usuario);
		return pago;
	}

	@Override
	@Transactional(readOnly = true)
	public List<Pago> listarPorCuenta(int idcuenta) {
		return pagoRepositorio.listarPorCuenta(idcuenta);
	}

	@Override
	@Transactional(readOnly = true)
	public double totalPagadoCuenta(int idcuenta) {
		return pagoRepositorio.totalPagadoCuenta(idcuenta);
	}

	@Override
	@Transactional(readOnly = true)
	public double saldoPendienteCuenta(int idcuenta) {
		Cuenta cuenta = cuentaRepositorio.buscarPorId(idcuenta)
				.orElseThrow(() -> new NotFoundException("Cuenta no encontrada con ID: " + idcuenta));
		double saldo = cuenta.getTotal() - pagoRepositorio.totalPagadoCuenta(idcuenta);
		return saldo > 0 ? saldo : 0.0;
	}
}
