package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** Correo al que enviar la factura; si no viene se usa el de la factura. */
@Data
public class CorreoRequestDTO {

	@Size(max = 150, message = "El correo no puede pasar de 150 caracteres")
	private String correo;
}
