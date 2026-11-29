package com.lachozag4.pisip.presentacion.dto.response;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class NotaCreditoResponseDTO {

	private int idnota;
	private int idfactura;
	/** Factura que se acredita (001-001-000000007). */
	private String numeroFactura;
	/** 001-001-000000003 */
	private String numero;
	private String claveAcceso;
	/** PENDIENTE, ENVIADA, AUTORIZADA, RECHAZADA o ERROR */
	private String estado;
	/** 1 = pruebas, 2 = produccion */
	private int ambiente;
	private LocalDateTime fechaEmision;
	private String motivo;
	private double subtotal;
	private double iva;
	private double total;
	private String numeroAutorizacion;
	private LocalDateTime fechaAutorizacion;
	private String mensajes;
	private String usuario;
	private LocalDateTime correoEnviado;
	private String correoError;
}
