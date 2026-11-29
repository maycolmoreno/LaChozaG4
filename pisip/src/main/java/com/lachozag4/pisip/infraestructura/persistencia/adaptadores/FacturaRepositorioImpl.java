package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.Factura;
import com.lachozag4.pisip.dominio.repositorios.IFacturaRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.FacturaJpa;
import com.lachozag4.pisip.infraestructura.repositorios.IFacturaJpaRepositorio;

public class FacturaRepositorioImpl implements IFacturaRepositorio {

	private final IFacturaJpaRepositorio jpa;

	public FacturaRepositorioImpl(IFacturaJpaRepositorio jpa) {
		this.jpa = jpa;
	}

	@Override
	public Factura guardar(Factura f) {
		FacturaJpa e = f.idfactura() > 0 ? jpa.findById(f.idfactura()).orElseGet(FacturaJpa::new) : new FacturaJpa();
		e.setIdcuenta(f.idcuenta());
		e.setEstablecimiento(f.establecimiento());
		e.setPuntoEmision(f.puntoEmision());
		e.setSecuencial(f.secuencial());
		e.setClaveAcceso(f.claveAcceso());
		e.setAmbiente((short) f.ambiente());
		e.setEstado(f.estado());
		e.setFechaEmision(f.fechaEmision());
		e.setTipoIdentificacion(f.tipoIdentificacion());
		e.setIdentificacion(f.identificacion());
		e.setRazonSocial(f.razonSocial());
		e.setEmail(f.email());
		e.setDireccion(f.direccion());
		e.setSubtotal(f.subtotal());
		e.setIva(f.iva());
		e.setTotal(f.total());
		e.setXml(f.xml());
		e.setNumeroAutorizacion(f.numeroAutorizacion());
		e.setFechaAutorizacion(f.fechaAutorizacion());
		e.setMensajes(f.mensajes());
		e.setUsuario(f.usuario());
		e.setCorreoEnviado(f.correoEnviado());
		e.setCorreoError(f.correoError());
		return aDominio(jpa.save(e));
	}

	@Override
	public Optional<Factura> buscarPorId(int idfactura) {
		return jpa.findById(idfactura).map(this::aDominio);
	}

	@Override
	public List<Factura> listarPorCuenta(int idcuenta) {
		return jpa.findByIdcuentaOrderByIdfacturaDesc(idcuenta).stream().map(this::aDominio).toList();
	}

	@Override
	public List<Factura> listarPorFecha(LocalDate fecha) {
		return jpa.findByFechaEmisionBetweenOrderByIdfacturaDesc(fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay())
				.stream().map(this::aDominio).toList();
	}

	@Override
	public int siguienteSecuencial(String tipoComprobante, int ambiente, String establecimiento, String puntoEmision) {
		return jpa.siguienteSecuencial(tipoComprobante, ambiente, establecimiento, puntoEmision);
	}

	private Factura aDominio(FacturaJpa e) {
		return new Factura(e.getIdfactura(), e.getIdcuenta(), e.getEstablecimiento(), e.getPuntoEmision(),
				e.getSecuencial(), e.getClaveAcceso(), e.getAmbiente(), e.getEstado(), e.getFechaEmision(),
				e.getTipoIdentificacion(), e.getIdentificacion(), e.getRazonSocial(), e.getEmail(), e.getDireccion(),
				e.getSubtotal(), e.getIva(), e.getTotal(), e.getXml(), e.getNumeroAutorizacion(),
				e.getFechaAutorizacion(), e.getMensajes(), e.getUsuario(), e.getCorreoEnviado(), e.getCorreoError());
	}
}
