package com.lachozag4.pisip.presentacion.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NegocioResponseDTO {
	private String nombre;
	private String tipo;
	private String logoUrl;
	private String simboloMoneda;
	private String pieComprobante;
}
