package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;

/** Ajustes del negocio de esta instalacion (nombre, logo, moneda y textos del comprobante). */
public class Negocio implements Serializable {

	private static final long serialVersionUID = 1L;

	private final String nombre;
	private final String tipo;
	private final String logoUrl;
	private final String simboloMoneda;
	private final String pieComprobante;

	public Negocio(String nombre, String tipo, String logoUrl, String simboloMoneda, String pieComprobante) {
		this.nombre = nombre;
		this.tipo = tipo;
		this.logoUrl = logoUrl;
		this.simboloMoneda = simboloMoneda;
		this.pieComprobante = pieComprobante;
	}

	public String getNombre() { return nombre; }
	public String getTipo() { return tipo; }
	public String getLogoUrl() { return logoUrl; }
	public String getSimboloMoneda() { return simboloMoneda; }
	public String getPieComprobante() { return pieComprobante; }
}
