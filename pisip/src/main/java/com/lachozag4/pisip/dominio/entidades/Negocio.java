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
	private final String ruc;
	private final String razonSocial;
	private final String direccionMatriz;
	private final String establecimiento;
	private final String puntoEmision;
	private final String leyendaRegimen;
	private final int ambiente;

	public Negocio(String nombre, String tipo, String logoUrl, String simboloMoneda, String pieComprobante,
			String ruc, String razonSocial, String direccionMatriz, String establecimiento, String puntoEmision,
			String leyendaRegimen, int ambiente) {
		this.ruc = ruc;
		this.razonSocial = razonSocial;
		this.direccionMatriz = direccionMatriz;
		this.establecimiento = establecimiento;
		this.puntoEmision = puntoEmision;
		this.leyendaRegimen = leyendaRegimen;
		this.ambiente = ambiente;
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
	public String getRuc() { return ruc; }
	public String getRazonSocial() { return razonSocial; }
	public String getDireccionMatriz() { return direccionMatriz; }
	public String getEstablecimiento() { return establecimiento; }
	public String getPuntoEmision() { return puntoEmision; }
	public String getLeyendaRegimen() { return leyendaRegimen; }
	/** 1 = pruebas, 2 = produccion (codigos del SRI). */
	public int getAmbiente() { return ambiente; }
}
