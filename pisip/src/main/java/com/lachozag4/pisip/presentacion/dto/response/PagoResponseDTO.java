package com.lachozag4.pisip.presentacion.dto.response;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class PagoResponseDTO {

	private int idpago;
	private LocalDateTime fecha;
	private double monto;
	/** Propina voluntaria entregada con este pago (no reduce el saldo de la cuenta). */
	private double propina;
	private String metodo;
	private String referencia;
	private String usuario;
	private int idcuenta;
	private int idcaja;
	/** true = pago anulado: se conserva como registro pero ya no cuenta. */
	private boolean anulado;
	private LocalDateTime fechaAnulacion;
	private String usuarioAnulacion;
	private String motivoAnulacion;
	private double totalPagadoCuenta;
	private double saldoPendienteCuenta;
}
