package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;

public class Categoria implements Serializable {

	private static final long serialVersionUID = 1L;

	/** Nombre de la categoria cuyos productos se preparan en la barra y no en cocina. */
	public static final String NOMBRE_BAR = "BAR";

	private final int idcategoria;
	private final String nombre;
	private final String descripcion;
	private final boolean estado;

	public Categoria(int idcategoria, String nombre, String descripcion, boolean estado) {

		this.idcategoria = idcategoria;
		this.nombre = nombre;
		this.descripcion = descripcion;
		this.estado = estado;
	}

	public int getIdcategoria() {
		return idcategoria;
	}

	/** Convencion: los productos de la categoria BAR se preparan en la barra. */
	public boolean esBar() {
		return nombre != null && NOMBRE_BAR.equalsIgnoreCase(nombre.trim());
	}

	public String getNombre() {
		return nombre;
	}

	public String getDescripcion() {
		return descripcion;
	}

	public boolean getEstado() {
		return estado;
	}

	@Override
	public String toString() {
		return "Categoria{" +
				"idcategoria=" + idcategoria +
				", nombre='" + nombre + '\'' +
				", descripcion='" + descripcion + '\'' +
				", estado=" + estado +
				'}';
	}

}
