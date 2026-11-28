package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;

public class Mesa implements Serializable {

	private static final long serialVersionUID = 1L;

	private final int idmesa;
	private final int numero;
	private final int capacidad;
	private final boolean estado;
	private final Integer idcomedor;
	private final boolean activa;

	/** Constructor de compatibilidad: la mesa nace activa. */
	public Mesa(int idmesa, int numero, int capacidad, boolean estado, Integer idcomedor) {
		this(idmesa, numero, capacidad, estado, idcomedor, true);
	}

	@Default
	public Mesa(int idmesa, int numero, int capacidad, boolean estado, Integer idcomedor, boolean activa) {
		this.idmesa = idmesa;
		this.numero = numero;
		this.capacidad = capacidad;
		this.estado = estado;
		this.idcomedor = idcomedor;
		this.activa = activa;
	}

	public int getIdmesa() {
		return idmesa;
	}

	public int getNumero() {
		return numero;
	}

	public int getCapacidad() {
		return capacidad;
	}

	/** true = libre, false = ocupada. */
	public boolean getEstado() {
		return estado;
	}

	public Integer getIdcomedor() {
		return idcomedor;
	}

	/** false = mesa dada de baja (eliminacion logica). No confundir con estado (libre/ocupada). */
	public boolean isActiva() {
		return activa;
	}

	/** Crea una copia de esta mesa con el estado indicado. */
	public Mesa conEstado(boolean nuevoEstado) {
		return new Mesa(this.idmesa, this.numero, this.capacidad, nuevoEstado, this.idcomedor, this.activa);
	}

	/** Crea una copia de esta mesa dada de alta o de baja. */
	public Mesa conActiva(boolean nuevaActiva) {
		return new Mesa(this.idmesa, this.numero, this.capacidad, this.estado, this.idcomedor, nuevaActiva);
	}

	@Override
	public String toString() {
		return "Mesa{" +
				"idmesa=" + idmesa +
				", numero=" + numero +
				", capacidad=" + capacidad +
				", estado=" + estado +
				", idcomedor=" + idcomedor +
				", activa=" + activa +
				'}';
	}

}
