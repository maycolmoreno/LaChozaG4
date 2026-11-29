package com.lachozag4.pisip.presentacion.dto.response;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class FacturaResponseDTO {

	private int idfactura;
	private int idcuenta;
	/** 001-001-000000123 */
	private String numero;
	private String claveAcceso;
	/** PENDIENTE, ENVIADA, AUTORIZADA, RECHAZADA o ERROR */
	private String estado;
	/** 1 = pruebas, 2 = produccion */
	private int ambiente;
	private LocalDateTime fechaEmision;
	private String identificacion;
	private String razonSocial;
	private String email;
	private double subtotal;
	private double iva;
	private double total;
	private String numeroAutorizacion;
	private LocalDateTime fechaAutorizacion;
	private String mensajes;
	private String usuario;
	/** Cuando se envio la factura por correo al cliente (null si no). */
	private LocalDateTime correoEnviado;
	/** Motivo del ultimo envio fallido. */
	private String correoError;
}
