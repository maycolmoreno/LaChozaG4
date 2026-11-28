package com.lachozag4.pisip.presentacion.dto.response;

import lombok.Data;

@Data
public class MesaResponseDTO {

	private int idmesa;
	private int numero;
	private int capacidad;
	private boolean estado;
	/** false = mesa dada de baja (eliminada). No confundir con estado (libre/ocupada). */
	private boolean activa;
	private Integer idcomedor;
	private String nombreComedor;

}
