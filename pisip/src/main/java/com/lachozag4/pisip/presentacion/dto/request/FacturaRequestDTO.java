package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** Datos del cliente para facturar. Sin identificacion se factura a consumidor final. */
@Data
public class FacturaRequestDTO {

	@Size(max = 20, message = "La identificación no puede pasar de 20 caracteres")
	private String identificacion;

	@Size(max = 300, message = "El nombre o razón social no puede pasar de 300 caracteres")
	private String razonSocial;

	@Size(max = 150, message = "El correo no puede pasar de 150 caracteres")
	private String email;

	@Size(max = 300, message = "La dirección no puede pasar de 300 caracteres")
	private String direccion;

	@Size(max = 20, message = "El teléfono no puede pasar de 20 caracteres")
	private String telefono;
}
