package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class NegocioRequestDTO {

	@NotBlank(message = "El nombre es obligatorio")
	@Size(max = 100, message = "El nombre debe tener como máximo 100 caracteres")
	private String nombre;

	@Size(max = 60, message = "El tipo debe tener como máximo 60 caracteres")
	private String tipo;

	@Size(max = 300, message = "El logo debe tener como máximo 300 caracteres")
	private String logoUrl;

	@NotBlank(message = "El símbolo de la moneda es obligatorio")
	@Size(max = 5, message = "El símbolo de la moneda debe tener como máximo 5 caracteres")
	private String simboloMoneda;

	@Size(max = 200, message = "El pie del comprobante debe tener como máximo 200 caracteres")
	private String pieComprobante;

	@Size(max = 13, message = "El RUC debe tener 13 dígitos")
	private String ruc;

	@Size(max = 200, message = "La razón social debe tener como máximo 200 caracteres")
	private String razonSocial;

	@Size(max = 300, message = "La dirección debe tener como máximo 300 caracteres")
	private String direccionMatriz;

	@Size(max = 3, message = "El establecimiento debe tener 3 dígitos")
	private String establecimiento;

	@Size(max = 3, message = "El punto de emisión debe tener 3 dígitos")
	private String puntoEmision;

	@Size(max = 100, message = "La leyenda debe tener como máximo 100 caracteres")
	private String leyendaRegimen;

	/** 1 = pruebas, 2 = producción. */
	private int ambiente = 1;
}
