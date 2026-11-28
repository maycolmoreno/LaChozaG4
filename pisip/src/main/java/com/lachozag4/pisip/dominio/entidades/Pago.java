package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Pago implements Serializable {

	private static final long serialVersionUID = 1L;

	public static final String METODO_EFECTIVO = "EFECTIVO";
	public static final String METODO_TARJETA = "TARJETA";
	public static final String METODO_TRANSFERENCIA = "TRANSFERENCIA";
	public static final String METODO_OTRO = "OTRO";

	private final int idpago;
	private final LocalDateTime fecha;
	private final double monto;
	private final String metodo;
	private final String referencia;
	private final String usuario;
	private final int idcuenta;
	private final int idcaja;
	/** Un pago anulado se conserva como registro, pero ya no cuenta en cuenta, caja ni reportes. */
	private final boolean anulado;
	private final LocalDateTime fechaAnulacion;
	private final String usuarioAnulacion;
	private final String motivoAnulacion;

	/** Pago vigente (no anulado). */
	public Pago(int idpago, LocalDateTime fecha, double monto, String metodo, String referencia, String usuario,
			int idcuenta, int idcaja) {
		this(idpago, fecha, monto, metodo, referencia, usuario, idcuenta, idcaja, false, null, null, null);
	}

	public Pago(int idpago, LocalDateTime fecha, double monto, String metodo, String referencia, String usuario,
			int idcuenta, int idcaja, boolean anulado, LocalDateTime fechaAnulacion, String usuarioAnulacion,
			String motivoAnulacion) {
		this.idpago = idpago;
		this.fecha = fecha;
		this.monto = monto;
		this.metodo = metodo;
		this.referencia = referencia;
		this.usuario = usuario;
		this.idcuenta = idcuenta;
		this.idcaja = idcaja;
		this.anulado = anulado;
		this.fechaAnulacion = fechaAnulacion;
		this.usuarioAnulacion = usuarioAnulacion;
		this.motivoAnulacion = motivoAnulacion;
	}

	/** Copia de este pago marcada como anulada. */
	public Pago anular(String usuarioQueAnula, String motivo, LocalDateTime cuando) {
		return new Pago(idpago, fecha, monto, metodo, referencia, usuario, idcuenta, idcaja, true, cuando,
				usuarioQueAnula, motivo);
	}

	public int getIdpago() {
		return idpago;
	}

	public LocalDateTime getFecha() {
		return fecha;
	}

	public double getMonto() {
		return monto;
	}

	public String getMetodo() {
		return metodo;
	}

	public String getReferencia() {
		return referencia;
	}

	public String getUsuario() {
		return usuario;
	}

	public int getIdcuenta() {
		return idcuenta;
	}

	public int getIdcaja() {
		return idcaja;
	}

	public boolean isAnulado() {
		return anulado;
	}

	public LocalDateTime getFechaAnulacion() {
		return fechaAnulacion;
	}

	public String getUsuarioAnulacion() {
		return usuarioAnulacion;
	}

	public String getMotivoAnulacion() {
		return motivoAnulacion;
	}
}
