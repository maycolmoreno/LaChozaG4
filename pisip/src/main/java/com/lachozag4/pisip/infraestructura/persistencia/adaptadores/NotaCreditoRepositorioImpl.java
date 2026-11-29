package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.NotaCredito;
import com.lachozag4.pisip.dominio.repositorios.INotaCreditoRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.NotaCreditoJpa;
import com.lachozag4.pisip.infraestructura.repositorios.INotaCreditoJpaRepositorio;

public class NotaCreditoRepositorioImpl implements INotaCreditoRepositorio {

	private final INotaCreditoJpaRepositorio jpa;

	public NotaCreditoRepositorioImpl(INotaCreditoJpaRepositorio jpa) {
		this.jpa = jpa;
	}

	@Override
	public NotaCredito guardar(NotaCredito n) {
		NotaCreditoJpa e = n.idnota() > 0 ? jpa.findById(n.idnota()).orElseGet(NotaCreditoJpa::new) : new NotaCreditoJpa();
		e.setIdfactura(n.idfactura());
		e.setNumeroFactura(n.numeroFactura());
		e.setEstablecimiento(n.establecimiento());
		e.setPuntoEmision(n.puntoEmision());
		e.setSecuencial(n.secuencial());
		e.setClaveAcceso(n.claveAcceso());
		e.setAmbiente((short) n.ambiente());
		e.setEstado(n.estado());
		e.setFechaEmision(n.fechaEmision());
		e.setMotivo(n.motivo());
		e.setSubtotal(n.subtotal());
		e.setIva(n.iva());
		e.setTotal(n.total());
		e.setXml(n.xml());
		e.setNumeroAutorizacion(n.numeroAutorizacion());
		e.setFechaAutorizacion(n.fechaAutorizacion());
		e.setMensajes(n.mensajes());
		e.setUsuario(n.usuario());
		e.setCorreoEnviado(n.correoEnviado());
		e.setCorreoError(n.correoError());
		return aDominio(jpa.save(e));
	}

	@Override
	public Optional<NotaCredito> buscarPorId(int idnota) {
		return jpa.findById(idnota).map(this::aDominio);
	}

	@Override
	public List<NotaCredito> listarPorFactura(int idfactura) {
		return jpa.findByIdfacturaOrderByIdnotaDesc(idfactura).stream().map(this::aDominio).toList();
	}

	@Override
	public List<NotaCredito> listarPorFecha(LocalDate fecha) {
		return jpa.findByFechaEmisionBetweenOrderByIdnotaDesc(fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay())
				.stream().map(this::aDominio).toList();
	}

	private NotaCredito aDominio(NotaCreditoJpa e) {
		return new NotaCredito(e.getIdnota(), e.getIdfactura(), e.getNumeroFactura(), e.getEstablecimiento(),
				e.getPuntoEmision(), e.getSecuencial(), e.getClaveAcceso(), e.getAmbiente(), e.getEstado(),
				e.getFechaEmision(), e.getMotivo(), e.getSubtotal(), e.getIva(), e.getTotal(), e.getXml(),
				e.getNumeroAutorizacion(), e.getFechaAutorizacion(), e.getMensajes(), e.getUsuario(),
				e.getCorreoEnviado(), e.getCorreoError());
	}
}
