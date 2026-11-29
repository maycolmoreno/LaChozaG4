package com.lachozag4.pisip.infraestructura.persistencia.adaptadores;

import java.util.Optional;

import com.lachozag4.pisip.dominio.entidades.ConfiguracionCorreo;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.jpa.ConfiguracionCorreoJpa;
import com.lachozag4.pisip.infraestructura.repositorios.IConfiguracionCorreoJpaRepositorio;

public class ConfiguracionCorreoRepositorioImpl implements IConfiguracionCorreoRepositorio {

	private static final int ID = 1;

	private final IConfiguracionCorreoJpaRepositorio jpa;

	public ConfiguracionCorreoRepositorioImpl(IConfiguracionCorreoJpaRepositorio jpa) {
		this.jpa = jpa;
	}

	@Override
	public Optional<ConfiguracionCorreo> obtener() {
		return jpa.findById(ID).map(e -> new ConfiguracionCorreo(e.getHost(), e.getPuerto(), e.getUsuario(),
				e.getClaveCifrada(), e.getRemitente(), e.getActualizadoPor(), e.getFecha()));
	}

	@Override
	public void guardar(ConfiguracionCorreo c) {
		ConfiguracionCorreoJpa e = jpa.findById(ID).orElseGet(ConfiguracionCorreoJpa::new);
		e.setId(ID);
		e.setHost(c.host());
		e.setPuerto(c.puerto());
		e.setUsuario(c.usuario());
		e.setClaveCifrada(c.claveCifrada());
		e.setRemitente(c.remitente());
		e.setActualizadoPor(c.actualizadoPor());
		e.setFecha(c.fecha());
		jpa.save(e);
	}

	@Override
	public void eliminar() {
		jpa.deleteById(ID);
	}
}
