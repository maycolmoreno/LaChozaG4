package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.util.List;
import java.time.LocalDateTime;

import org.springframework.transaction.annotation.Transactional;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPedidoUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.ResultadoPaginado;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class PedidoUseCaseImpl implements IPedidoUseCase {

	private final IPedidoRepositorio repositorio;
	private final IGestionStockServicio stockServicio;
    private final ICuentaRepositorio cuentaRepositorio;
    private final IMesaRepositorio mesaRepositorio;
    private final PedidoHistorialService historialService;

	@Override
	@Transactional
	public Pedido crear(Pedido pedido) {
		// Ya no restringimos por pedidos activos en la misma mesa.
		// La mesa puede tener varios pedidos abiertos simultÃ¡neamente.
		if (pedido.getFkMesa() != null && !pedido.getFkMesa().isActiva()) {
			throw new BusinessException(
					"La mesa " + pedido.getFkMesa().getNumero() + " está dada de baja y no admite pedidos.");
		}
		stockServicio.validarProductosActivos(pedido.getDetalles());
		// Un pedido PENDIENTE no retiene stock: solo se comprueba que alcance. Se descuenta al enviarlo a
		// produccion (cambiarEstado), para que un pedido olvidado no deje el inventario bloqueado.
		stockServicio.validarDisponibilidad(pedido.getDetalles());
		Pedido inicial = pedido.comoPendiente();
		if (esSoloServicios(pedido.getDetalles())) {
			// Servicios (ej. ingreso a piscina): no pasan por cocina, se entregan al momento.
			inicial = inicial.conEstadoForzado(Pedido.ESTADO_COMPLETADO);
		}
		Pedido creado = repositorio.guardar(inicial);
		historialService.registrarCreacion(creado);
		// Marcar la mesa como OCUPADA (estado = false) automáticamente
		if (creado.getFkMesa() != null) {
			mesaRepositorio.buscarPorId(creado.getFkMesa().getIdmesa()).ifPresent(mesa ->
				mesaRepositorio.guardar(mesa.conEstado(false))
			);
		}
		return creado;
	}

	@Override
	@Transactional
	public Pedido crearConCuenta(Pedido pedido, String estadoDestino) {
		Pedido creado = crear(pedido);
		Cuenta cuenta = resolverCuentaParaPedido(creado);
		Pedido asociado = repositorio.actualizar(creado.conCuenta(cuenta));
		recalcularTotalCuentaSiAplica(asociado);

		if (asociado.esEstadoFinal()) {
			return asociado;
		}
		String estadoNormalizado = normalizarEstadoDestino(estadoDestino);
		if (Pedido.ESTADO_PENDIENTE.equals(estadoNormalizado)) {
			return asociado;
		}

		return cambiarEstado(asociado.getIdpedido(), estadoNormalizado);
	}

	@Override
	public Pedido obtenerPorId(int id) {
		return repositorio.buscarPorId(id)
				.orElseThrow(() -> new NotFoundException("Pedido no encontrado con ID: " + id));
	}

	@Override
	public Pedido obtenerRecientePorCuenta(int idcuenta) {
		return repositorio.listarPorCuenta(idcuenta).stream()
				.sorted((a, b) -> {
					int activos = Boolean.compare(b.getEstado() != null && !b.esEstadoFinal(), a.getEstado() != null && !a.esEstadoFinal());
					if (activos != 0) {
						return activos;
					}
					return b.getFecha().compareTo(a.getFecha());
				})
				.findFirst()
				.orElseThrow(() -> new NotFoundException("No se encontraron pedidos para la cuenta con ID: " + idcuenta));
	}

	@Override
	public List<Pedido> listar() {
		return repositorio.listarTodos();
	}

	@Override
	@Transactional
	public Pedido actualizar(int id, Pedido pedido) {
		Pedido existente = obtenerPorId(id);
		validarEditable(existente);
		validarCuentaNoCerrada(existente);

		// Orden seguro bajo @Transactional: si algo falla, se revierte todo
		// Solo se edita un pedido PENDIENTE (sin stock descontado): basta con validar que alcance.
		stockServicio.validarDisponibilidad(pedido.getDetalles());

		Pedido actualizado = existente.conDatosActualizados(id, pedido.getFecha(), pedido.getObservaciones(),
				pedido.getFkUsuario(), pedido.getFkMesa(), pedido.getFkCliente(), pedido.getDetalles());
		Pedido guardado = repositorio.guardar(actualizado);
		historialService.registrarGuardado(guardado);

		// Si el pedido pertenece a una cuenta, recalcular el total de esa cuenta
		recalcularTotalCuentaSiAplica(guardado);
		return guardado;
	}

	@Override
	@Transactional
	public Pedido cambiarEstado(int id, String nuevoEstado) {
		return aplicarCambioEstado(id, nuevoEstado, null);
	}

	@Override
	@Transactional
	public Pedido cancelar(int id, String motivo, String solicitante, boolean esAdmin) {
		if (motivo == null || motivo.isBlank()) {
			throw new BusinessException("Indica el motivo de la cancelación.");
		}
		Pedido existente = obtenerPorId(id);
		if (!esAdmin) {
			String responsable = existente.getFkUsuario() != null ? existente.getFkUsuario().getUsername() : null;
			if (responsable == null || !responsable.equals(solicitante)) {
				throw new BusinessException("Solo puedes cancelar los pedidos que tomaste tú.");
			}
			if (!existente.esPendiente()) {
				throw new BusinessException(
						"El pedido ya se envió a cocina o barra; solo el administrador puede cancelarlo.");
			}
		}
		return aplicarCambioEstado(id, Pedido.ESTADO_CANCELADO, motivo.trim());
	}

	private Pedido aplicarCambioEstado(int id, String nuevoEstado, String motivo) {
		Pedido existente = obtenerPorId(id);
		// A produccion se envia segun el contenido: solo barra -> EN_BAR; con items de cocina -> EN_COCINA.
		// Asi los clientes que piden EN_COCINA siguen funcionando con pedidos de bebidas.
		if (Pedido.ESTADO_EN_COCINA.equals(nuevoEstado) || Pedido.ESTADO_EN_BAR.equals(nuevoEstado)) {
			nuevoEstado = existente.estadoDeProduccion();
		}

		validarCuentaPermiteCambioEstado(existente, nuevoEstado);

		if (!existente.puedeTransicionarA(nuevoEstado)) {
			throw new BusinessException("TransiciÃ³n de estado no permitida para pedido #" + id + ": "
					+ existente.getEstado() + " â†’ " + nuevoEstado);
		}

		if (Pedido.ESTADO_EN_COCINA.equals(nuevoEstado) || Pedido.ESTADO_EN_BAR.equals(nuevoEstado)) {
			stockServicio.validarProductosActivos(existente.getDetalles());
			// Valida y descuenta el stock al pasar de PENDIENTE a produccion. Si ya no alcanza, falla y el
			// pedido sigue PENDIENTE para que el camarero lo corrija.
			stockServicio.validarYDescontar(existente.getDetalles());
		}

		// Solo se devuelve el stock de un pedido que ya lo habia descontado (no PENDIENTE).
		if (Pedido.ESTADO_CANCELADO.equals(nuevoEstado) && !existente.esPendiente()) {
			stockServicio.restaurar(existente.getDetalles());
		}

		Pedido guardado = repositorio.guardar(existente.conEstado(nuevoEstado));
		if (motivo == null) {
			historialService.registrarCambioEstado(existente, guardado);
		} else {
			historialService.registrarCambioEstado(existente, guardado, "Motivo: " + motivo);
		}

		// ENTREGADO/COMPLETADO no libera la mesa mientras la cuenta siga abierta: queda pendiente de cobro.
		// La mesa se libera aqui en dos casos, siempre que no queden otros pedidos activos ni cuenta abierta:
		//  - una cancelacion;
		//  - la entrega del ultimo pedido de una cuenta que ya se pago por adelantado.
		// El cierre/cobro de una cuenta con todo entregado libera la mesa en PagoUseCaseImpl/CuentaUseCaseImpl.
		boolean entregadoConCuentaPagada = Pedido.ESTADO_COMPLETADO.equals(nuevoEstado)
				&& guardado.getFkCuenta() != null
				&& Cuenta.ESTADO_PAGADA.equals(guardado.getFkCuenta().getEstado());
		if ((Pedido.ESTADO_CANCELADO.equals(nuevoEstado) || entregadoConCuentaPagada)
				&& guardado.getFkMesa() != null) {
			liberarMesaSiNoQuedaNada(guardado);
		}

		return guardado;
	}

	/** Libera la mesa si ya no tiene otros pedidos activos ni una cuenta abierta. */
	private void liberarMesaSiNoQuedaNada(Pedido pedido) {
		if (pedido.getFkMesa() == null) {
			return;
		}
		int idMesa = pedido.getFkMesa().getIdmesa();
		boolean tieneOtrosPedidosActivos = repositorio.existePedidoActivoPorMesa(idMesa, pedido.getIdpedido());
		boolean tieneCuentaAbierta = cuentaRepositorio.buscarAbiertaPorMesa(idMesa).isPresent();
		if (!tieneOtrosPedidosActivos && !tieneCuentaAbierta) {
			mesaRepositorio.buscarPorId(idMesa).ifPresent(mesa ->
				mesaRepositorio.guardar(mesa.conEstado(true))
			);
		}
	}

	@Override
	@Transactional
	public Pedido marcarListo(int id, String destino) {
		Pedido existente = obtenerPorId(id);
		validarCuentaPermiteCambioEstado(existente, Pedido.ESTADO_LISTO_PARA_ENTREGA);
		Pedido actualizado;
		try {
			actualizado = destino == null ? existente.conTodoLista() : existente.conParteLista(destino);
		} catch (IllegalStateException | IllegalArgumentException ex) {
			throw new BusinessException(ex.getMessage());
		}
		Pedido guardado = repositorio.guardar(actualizado);
		if (guardado.getEstado().equals(existente.getEstado())) {
			// Termino una parte, pero falta la otra: el pedido sigue en produccion.
			boolean cocina = Pedido.DESTINO_COCINA.equals(destino);
			historialService.registrarEvento(id,
					cocina ? PedidoHistorialService.ACCION_COCINA_LISTA : PedidoHistorialService.ACCION_BAR_LISTA,
					existente.getEstado(), guardado.getEstado(),
					cocina ? "Falta la parte de la barra" : "Falta la parte de cocina");
		} else {
			historialService.registrarCambioEstado(existente, guardado);
		}
		return guardado;
	}

	@Override
	@Transactional
	public Pedido devolver(int id, String motivo, String destino) {
		if (motivo == null || motivo.isBlank()) {
			throw new BusinessException("Indica el motivo por el que se devuelve el pedido.");
		}
		Pedido existente = obtenerPorId(id);
		if (!existente.estaEnCocina() && !existente.estaEnBar()) {
			throw new BusinessException("Solo se puede devolver un pedido que está en cocina o barra.");
		}
		// Cada area solo devuelve lo que aun tiene pendiente: si ya termino su parte, no hay nada que devolver.
		if (Pedido.DESTINO_COCINA.equals(destino) && !existente.pendienteEnCocina()) {
			throw new BusinessException("Cocina no tiene trabajo pendiente en este pedido.");
		}
		if (Pedido.DESTINO_BAR.equals(destino) && !existente.pendienteEnBar()) {
			throw new BusinessException("La barra no tiene trabajo pendiente en este pedido.");
		}
		// Un pedido de una cuenta ya cerrada no se puede corregir: lo resuelve el administrador.
		validarCuentaNoCerrada(existente);

		// Vuelve a PENDIENTE: deja de retener stock (se descontara de nuevo al reenviarlo).
		stockServicio.restaurar(existente.getDetalles());
		Pedido devuelto = repositorio.guardar(existente.devolverAPendiente());
		historialService.registrarEvento(id, PedidoHistorialService.ACCION_DEVOLVER, existente.getEstado(),
				devuelto.getEstado(), "Motivo: " + motivo.trim());
		return devuelto;
	}

	@Override
	public List<Pedido> listarPendientesDe(String destino) {
		if (Pedido.DESTINO_COCINA.equals(destino)) {
			return repositorio.listarEnProduccion().stream().filter(Pedido::pendienteEnCocina).toList();
		}
		if (Pedido.DESTINO_BAR.equals(destino)) {
			return repositorio.listarEnProduccion().stream().filter(Pedido::pendienteEnBar).toList();
		}
		throw new BusinessException("Destino no valido: " + destino + ". Use COCINA o BAR.");
	}

	@Override
	@Transactional
	public void eliminar(int id) {
		Pedido pedido = obtenerPorId(id);
		validarCuentaNoCerrada(pedido);

		if (pedido.esEstadoFinal()) {
			throw new BusinessException("No se puede eliminar un pedido en estado " + pedido.getEstado());
			// O hacerlo idempotente: return;
		}

		if (!pedido.esPendiente()) {
			stockServicio.restaurar(pedido.getDetalles());
		}
		Pedido cancelado = repositorio.guardar(pedido.conEstado(Pedido.ESTADO_CANCELADO));
		historialService.registrarCambioEstado(pedido, cancelado);
		recalcularTotalCuentaSiAplica(cancelado);
		// Si era el ultimo pedido de la mesa, la cuenta queda anulada y la mesa libre (igual que al cancelar).
		liberarMesaSiNoQuedaNada(cancelado);
	}

	// â”€â”€ Validaciones privadas â”€â”€

	@Override
	public ResultadoPaginado<Pedido> listarPaginado(String estado, String q,
			LocalDateTime fechaDesde, LocalDateTime fechaHasta,
			int page, int size) {
		return repositorio.listarPaginado(estado, q, fechaDesde, fechaHasta, page, size);
	}

	private boolean esSoloServicios(List<PedidoDetalle> detalles) {
		return detalles != null && !detalles.isEmpty()
				&& detalles.stream().allMatch(d -> d.getProducto() != null && !d.getProducto().isControlaStock());
	}

	private void recalcularTotalCuentaSiAplica(Pedido pedido) {
		if (pedido.getFkCuenta() == null) {
			return;
		}

		int idCuenta = pedido.getFkCuenta().getIdcuenta();
		List<Pedido> pedidosCuenta = repositorio.listarPorCuenta(idCuenta);
		// Solo cuentan para el total los pedidos que no estÃ¡n cancelados
		double total = pedidosCuenta.stream()
				.filter(p -> !Pedido.ESTADO_CANCELADO.equals(p.getEstado()))
				.flatMap(p -> p.getDetalles().stream())
				.mapToDouble(d -> d.getCantidad() * d.getPrecioUnitario())
				.sum();

		boolean todosCancelados = !pedidosCuenta.isEmpty()
				&& pedidosCuenta.stream().allMatch(p -> Pedido.ESTADO_CANCELADO.equals(p.getEstado()));

		var cuenta = pedido.getFkCuenta();
		if (todosCancelados) {
			// Si todos los pedidos de la cuenta fueron cancelados, anulamos la cuenta
			var cuentaCerrada = cuenta.conEstado(Cuenta.ESTADO_ANULADA, LocalDateTime.now()).conTotal(0.0);
			cuentaRepositorio.actualizar(cuentaCerrada);
		} else {
			var cuentaActualizada = cuenta.conTotal(total);
			cuentaRepositorio.actualizar(cuentaActualizada);
		}
	}

	private void validarEditable(Pedido pedido) {
		if (!pedido.esEditable()) {
			throw new BusinessException(
					"Este pedido no se puede modificar porque estÃ¡ en estado " + pedido.getEstado());
		}
	}

	/**
	 * Evita modificar pedidos ligados a una cuenta ya pagada/anulada.
	 */
	/** Una cuenta pagada se desbloquea anulando el pago (que la reabre). */
	private String sugerenciaPago(Cuenta cuenta) {
		return cuenta != null && Cuenta.ESTADO_PAGADA.equals(cuenta.getEstado())
				? ". Anula el pago desde Caja para poder modificarlo." : "";
	}

	private void validarCuentaNoCerrada(Pedido pedido) {
		if (pedido.getFkCuenta() != null && pedido.getFkCuenta().estaCerrada()) {
			throw new BusinessException("No se puede modificar este pedido porque su cuenta ya estÃ¡ "
					+ pedido.getFkCuenta().getEstado() + sugerenciaPago(pedido.getFkCuenta()));
		}
	}
	private void validarCuentaPermiteCambioEstado(Pedido pedido, String nuevoEstado) {
		if (pedido.getFkCuenta() == null) {
			return;
		}
		String estadoCuenta = pedido.getFkCuenta().getEstado();
		if (Cuenta.ESTADO_ANULADA.equals(estadoCuenta)) {
			throw new BusinessException("No se puede modificar este pedido porque su cuenta ya esta " + estadoCuenta);
		}
		if (Cuenta.ESTADO_PAGADA.equals(estadoCuenta) && Pedido.ESTADO_CANCELADO.equals(nuevoEstado)) {
			throw new BusinessException("No se puede cancelar el pedido porque su cuenta ya esta " + estadoCuenta
					+ sugerenciaPago(pedido.getFkCuenta()));
		}
	}

	private Cuenta resolverCuentaParaPedido(Pedido pedido) {
		if (pedido.getFkMesa() == null || pedido.getFkCliente() == null) {
			throw new BusinessException("El pedido debe tener mesa y cliente para vincularse a una cuenta.");
		}

		return cuentaRepositorio.buscarAbiertaPorMesa(pedido.getFkMesa().getIdmesa())
				.orElseGet(() -> cuentaRepositorio.guardar(new Cuenta(
						0,
						LocalDateTime.now(),
						null,
						Cuenta.ESTADO_ABIERTA,
						0.0,
						pedido.getFkMesa(),
						pedido.getFkCliente())));
	}

	private String normalizarEstadoDestino(String estadoDestino) {
		if (estadoDestino == null || estadoDestino.isBlank()) {
			return Pedido.ESTADO_PENDIENTE;
		}

		return estadoDestino.trim().toUpperCase();
	}
}


