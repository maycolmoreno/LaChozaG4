package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import java.util.List;

import com.lachozag4.pisip.dominio.entidades.PagoItem;
import com.lachozag4.pisip.dominio.repositorios.IPagoItemRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.PagoItemJpa;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.PagoJpa;
import com.lachozag4.pisip.infraestructura.repositorios.IPagoItemJpaRepositorio;

public class PagoItemRepositorioImpl implements IPagoItemRepositorio {

	private final IPagoItemJpaRepositorio jpaRepositorio;

	public PagoItemRepositorioImpl(IPagoItemJpaRepositorio jpaRepositorio) {
		this.jpaRepositorio = jpaRepositorio;
	}

	@Override
	public void guardarTodos(int idpago, List<PagoItem> items) {
		PagoJpa pago = new PagoJpa();
		pago.setIdpago(idpago);
		for (PagoItem item : items) {
			PagoItemJpa entity = new PagoItemJpa();
			entity.setFkPago(pago);
			entity.setFkDetalle(item.getIddetalle());
			entity.setProducto(item.getProducto());
			entity.setCantidad(item.getCantidad());
			entity.setPrecioUnitario(item.getPrecioUnitario());
			jpaRepositorio.save(entity);
		}
	}

	@Override
	public int cantidadPagadaDetalle(int iddetalle) {
		Long total = jpaRepositorio.cantidadPagadaDetalle(iddetalle);
		return total != null ? total.intValue() : 0;
	}

	@Override
	public List<PagoItem> listarPorPago(int idpago) {
		return jpaRepositorio.findByFkPago_Idpago(idpago).stream()
				.map(e -> new PagoItem(e.getFkDetalle() != null ? e.getFkDetalle() : 0, e.getProducto(),
						e.getCantidad(), e.getPrecioUnitario()))
				.toList();
	}
}
