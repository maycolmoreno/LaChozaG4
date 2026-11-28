package com.lachozag4.pisip.aplicacion.casosuso.impl;

import java.util.List;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IMesaUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

/**
 * Gestion de mesas. Dos conceptos distintos:
 * <ul>
 *   <li><b>estado</b>: true = libre, false = ocupada (hay consumo en curso).</li>
 *   <li><b>activa</b>: false = mesa dada de baja (eliminacion logica); no se lista ni se puede usar.</li>
 * </ul>
 */
public class MesaUseCaseImpl implements IMesaUseCase {

	private final IMesaRepositorio repositorio;
	private final ICuentaRepositorio cuentaRepositorio;
	private final IPedidoRepositorio pedidoRepositorio;

	public MesaUseCaseImpl(IMesaRepositorio repositorio, ICuentaRepositorio cuentaRepositorio,
			IPedidoRepositorio pedidoRepositorio) {
		this.repositorio = repositorio;
		this.cuentaRepositorio = cuentaRepositorio;
		this.pedidoRepositorio = pedidoRepositorio;
	}

	@Override
	public Mesa crear(Mesa mesa) {
		var existente = repositorio.buscarPorNumero(mesa.getNumero());
		if (existente.isPresent()) {
			Mesa previa = existente.get();
			if (previa.isActiva()) {
				throw new BusinessException("Ya existe una mesa con el número: " + mesa.getNumero());
			}
			// El número está reservado por una mesa dada de baja: se reactiva en lugar de fallar.
			return repositorio.guardar(new Mesa(previa.getIdmesa(), mesa.getNumero(), mesa.getCapacidad(), true,
					mesa.getIdcomedor(), true));
		}
		return repositorio.guardar(mesa.conActiva(true));
	}

	@Override
	public Mesa obtenerPorId(int idmesa) {
		return repositorio.buscarPorId(idmesa)
				.orElseThrow(() -> new NotFoundException("Mesa no encontrada con ID: " + idmesa));
	}

	@Override
	public List<Mesa> listar() {
		// Solo mesas activas (las dadas de baja no se listan)
		return repositorio.listarTodas();
	}

	@Override
	public void eliminar(int idmesa) {
		Mesa mesa = obtenerPorId(idmesa);
		if (!mesa.isActiva()) {
			return; // ya estaba dada de baja
		}
		// No se da de baja una mesa con consumo en curso. Se mira el consumo real
		// (cuenta abierta o pedidos activos), no la marca de estado, que puede haber quedado desfasada.
		if (cuentaRepositorio.buscarAbiertaPorMesa(idmesa).isPresent()
				|| pedidoRepositorio.existePedidoActivoPorMesa(idmesa, 0)) {
			throw new BusinessException(
					"No se puede eliminar una mesa con consumo en curso. Cobra o anula su cuenta primero.");
		}
		// Eliminación lógica: se marca como no activa; el estado libre/ocupada no se toca.
		repositorio.guardar(mesa.conActiva(false));
	}

	@Override
	public Mesa actualizar(int idmesa, Mesa mesa) {
		Mesa existente = obtenerPorId(idmesa);

		// Validar número único (excluir la propia mesa)
		repositorio.buscarPorNumero(mesa.getNumero()).ifPresent(otra -> {
			if (otra.getIdmesa() != idmesa) {
				throw new BusinessException("Ya existe una mesa con el número: " + mesa.getNumero());
			}
		});

		// La baja/alta de una mesa no se cambia desde aquí: se conserva la marca existente.
		var mesaActualizada = new Mesa(idmesa, mesa.getNumero(), mesa.getCapacidad(), mesa.getEstado(),
				mesa.getIdcomedor(), existente.isActiva());
		return repositorio.guardar(mesaActualizada);
	}

	@Override
	public List<Mesa> listarDisponibles() {
		// Mesas activas y libres
		return repositorio.listarDisponibles();
	}

	@Override
	public List<Mesa> listarOcupadas() {
		return repositorio.listarMesasOcupadas();
	}
}
