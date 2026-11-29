package com.lachozag4.pisip.presentacion.dto.response;

import lombok.Data;

/** Linea de una cuenta con sus unidades pendientes de pago. */
@Data
public class ItemPendienteResponseDTO {

	private int iddetalle;
	private int idpedido;
	private String producto;
	private int cantidad;
	private int pagado;
	private int pendiente;
	private double precioUnitario;
}
